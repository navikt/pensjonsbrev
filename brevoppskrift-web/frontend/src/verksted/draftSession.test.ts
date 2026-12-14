import { act, cleanup, renderHook } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { draft, record } from "~test/fixtures/workshop";

import { ApiProblem, workshopApi } from "./api";
import { createSession, isDirty, mergeServerStamps, sessionReducer, useDraftSession } from "./draftSession";
import { type DraftRecord } from "./types";

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe("draft session", () => {
  it("preserves local work and revision on conflict until an explicit adoption", () => {
    let session = createSession(record());
    const local = draft({ title: { NB: "Lokalt" } });
    session = sessionReducer(session, { type: "edit", next: local });
    session = sessionReducer(session, {
      type: "saveFailed",
      problem: new ApiProblem({ message: "Konflikt", status: 409, currentRevision: 7 }),
    });
    expect(session.save).toEqual({ state: "conflict", currentRevision: 7 });
    expect(session.history.present).toBe(local);
    expect(session.revision).toBe(1);
    expect(isDirty(session)).toBe(true);
    expect(isDirty(sessionReducer(session, { type: "undo" }))).toBe(false);
    session = sessionReducer(session, { type: "adoptRecord", record: record(draft(), 7) });
    expect(session.revision).toBe(7);
    expect(isDirty(session)).toBe(false);
  });

  it("keeps edits during saving dirty and can undo them back to the server-stamped saved value", () => {
    const sent = draft({
      comments: [{ id: "c", anchor: { type: "DOCUMENT" }, text: "Hei", replies: [], states: [] }],
    });
    let session = createSession(record());
    session = sessionReducer(session, { type: "edit", next: sent, key: "title" });
    session = sessionReducer(session, { type: "saveStarted" });
    session = sessionReducer(session, { type: "edit", next: { ...sent, title: { NB: "Senere" } }, key: "title" });
    const stamped = { ...sent, comments: [{ ...sent.comments[0], author: "Test", at: "2026-01-01T00:00:00Z" }] };
    session = sessionReducer(session, { type: "saveSucceeded", record: record(stamped, 2), sent });
    expect(session.history.present.title).toEqual({ NB: "Senere" });
    expect(session.history.present.comments[0].author).toBe("Test");
    expect(isDirty(session)).toBe(true);
    session = sessionReducer(session, { type: "undo" });
    expect(isDirty(session)).toBe(false);
    session = sessionReducer(session, { type: "undo" });
    expect(session.history.present.comments).toEqual(stamped.comments);
    expect(sessionReducer(session, { type: "redo" }).history.present.comments).toEqual(stamped.comments);
  });

  it("preserves redo when edits during saving are undone back to the sent draft", () => {
    const sent = draft({
      comments: [{ id: "c", anchor: { type: "DOCUMENT" }, text: "Hei", replies: [], states: [] }],
    });
    let session = createSession(record());
    session = sessionReducer(session, { type: "edit", next: sent, key: "title" });
    session = sessionReducer(session, { type: "saveStarted" });
    session = sessionReducer(session, { type: "edit", next: { ...sent, title: { NB: "Senere" } }, key: "title" });
    session = sessionReducer(session, { type: "undo" });
    const stamped = { ...sent, comments: [{ ...sent.comments[0], author: "Test", at: "2026-01-01T00:00:00Z" }] };
    session = sessionReducer(session, { type: "saveSucceeded", record: record(stamped, 2), sent });
    expect(session.history.future).toHaveLength(1);
    expect(session.history.past).toHaveLength(1);
    expect(session.history.present).toBe(stamped);
    expect(session.revision).toBe(2);
    expect(isDirty(session)).toBe(false);
    session = sessionReducer(session, { type: "redo" });
    expect(session.history.present.title).toEqual({ NB: "Senere" });
    expect(session.history.present.comments).toEqual(stamped.comments);
    expect(isDirty(session)).toBe(true);
    session = sessionReducer(session, { type: "undo" });
    expect(isDirty(session)).toBe(false);
  });

  it.each(["past", "future"] as const)("adopts server defaults for the sent snapshot in %s", (position) => {
    const sent = draft({
      fields: [{ id: "navn", name: "navn", kind: "STRING", nullable: false, children: [], enumValues: [] }],
    });
    let session = createSession(record());
    session = sessionReducer(session, { type: "edit", next: sent });
    session = sessionReducer(session, { type: "saveStarted" });
    session =
      position === "past"
        ? sessionReducer(session, { type: "edit", next: { ...sent, title: { NB: "Senere" } } })
        : sessionReducer(session, { type: "undo" });
    const stamped = { ...sent, fields: [{ ...sent.fields[0], typeReference: null }] };
    session = sessionReducer(session, { type: "saveSucceeded", record: record(stamped, 2), sent });
    expect(isDirty(session)).toBe(true);
    expect(session.history.present.fields).toStrictEqual(position === "past" ? sent.fields : []);
    session = sessionReducer(session, { type: position === "past" ? "undo" : "redo" });
    expect(isDirty(session)).toBe(false);
    expect(session.history.present).toBe(stamped);
  });

  it("merges immutable history in attachments while preserving new local comments and text", () => {
    const comment = { id: "c", anchor: { type: "DOCUMENT" }, text: "Hei", replies: [], states: [] };
    const server = draft({
      comments: [{ ...comment, author: "Test", replies: [{ id: "r", text: "Svar", author: "Test" }] }],
      baseline: { kind: "APPROVED", draft: draft() },
    });
    const local = draft({
      title: { NN: "Ulagret" },
      comments: [{ ...comment, id: "new" }],
    });
    const merged = mergeServerStamps(
      draft({ attachments: [{ id: "a", revision: 1, draft: local }] }),
      draft({ attachments: [{ id: "a", revision: 1, draft: server }] }),
    ).attachments[0].draft;
    expect(merged.title).toEqual(local.title);
    expect(merged.comments.map((value) => value.id)).toEqual(["c", "new"]);
    expect(merged.comments[0].replies).toEqual(server.comments[0].replies);
    expect(merged.baseline).toEqual(server.baseline);
    expect(local.comments).toEqual([{ ...comment, id: "new" }]);
  });

  it("serializes saves immediately and includes all rapid edits without autosaving", async () => {
    const pending = Promise.withResolvers<DraftRecord>();
    const save = vi.spyOn(workshopApi, "save").mockReturnValueOnce(pending.promise);
    const initial = record();
    const { result } = renderHook(() => useDraftSession(initial, initial.id));
    let outcome!: Promise<boolean>;
    await act(async () => {
      result.current.edit((value) => ({ ...value, title: { NB: "En" } }));
      result.current.edit((value) => ({ ...value, title: { NB: `${value.title.NB} til` } }));
      expect(save).not.toHaveBeenCalled();
      outcome = result.current.save();
      expect(await result.current.save()).toBe(false);
    });
    expect(save).toHaveBeenCalledExactlyOnceWith(initial.id, 1, expect.objectContaining({ title: { NB: "En til" } }));
    act(() => result.current.edit((value) => ({ ...value, title: { NB: "Senere" } })));
    await act(async () => {
      pending.resolve(record(save.mock.calls[0][2], 2));
      expect(await outcome).toBe(true);
    });
    expect(result.current.draft.title).toEqual({ NB: "Senere" });
    expect(result.current.dirty).toBe(true);
    expect(result.current.session.revision).toBe(2);
  });

  it("keeps 401 and unsaved content, then allows explicit retry after login", async () => {
    const save = vi
      .spyOn(workshopApi, "save")
      .mockRejectedValueOnce(new ApiProblem({ message: "Logg inn", status: 401 }));
    const initial = record();
    const { result } = renderHook(() => useDraftSession(initial, initial.id));
    act(() => result.current.edit((value) => ({ ...value, title: { NB: "Ulagret" } })));
    await act(async () => {
      expect(await result.current.save()).toBe(false);
    });
    expect(result.current.session.save).toMatchObject({ state: "error", status: 401 });
    expect(result.current.draft.title).toEqual({ NB: "Ulagret" });
    expect(result.current.dirty).toBe(true);
    expect(save).toHaveBeenCalledTimes(1);
    save.mockResolvedValueOnce(record(result.current.draft, 2));
    await act(async () => {
      expect(await result.current.save()).toBe(true);
    });
    expect(result.current.dirty).toBe(false);
  });

  it("does not retry a conflict even when save is called again", async () => {
    const save = vi.spyOn(workshopApi, "save").mockRejectedValue(new ApiProblem({ message: "Konflikt", status: 409 }));
    const initial = record();
    const { result } = renderHook(() => useDraftSession(initial, initial.id));
    await act(async () => {
      await result.current.save();
    });
    await act(async () => {
      expect(await result.current.save()).toBe(false);
    });
    expect(save).toHaveBeenCalledTimes(1);
  });

  it.each(["adopt", "navigate"])("ignores a pending save after %s", async (action) => {
    const pending = Promise.withResolvers<DraftRecord>();
    vi.spyOn(workshopApi, "save").mockReturnValue(pending.promise);
    const initial = record();
    const { result, rerender } = renderHook((value) => useDraftSession(value, value.id), { initialProps: initial });
    let outcome!: Promise<boolean>;
    act(() => {
      outcome = result.current.save();
    });
    const next = {
      ...record(draft({ title: { NB: "Valgt serverversjon" } }), 8),
      id: action === "navigate" ? "00000000-0000-0000-0000-000000000002" : initial.id,
    };
    if (action === "navigate") rerender(next);
    else act(() => result.current.adoptRecord(next));
    await act(async () => {
      pending.resolve(record(draft({ title: { NB: "Gammelt svar" } }), 2));
      expect(await outcome).toBe(false);
    });
    expect(result.current.session.revision).toBe(8);
    expect(result.current.draft.title.NB).toBe("Valgt serverversjon");
  });

  it("does not replace unsaved work when the same draft is refetched", () => {
    const initial = record();
    const { result, rerender } = renderHook((value) => useDraftSession(value, value.id), { initialProps: initial });
    act(() => result.current.edit((value) => ({ ...value, title: { NB: "Ulagret" } })));
    rerender(record(draft({ title: { NB: "Ny serverversjon" } }), 4));
    expect(result.current.draft.title.NB).toBe("Ulagret");
    expect(result.current.session.revision).toBe(1);
    expect(result.current.dirty).toBe(true);
  });

  it.each(["adopt", "navigate", "save"] as const)("ignores pending approval after %s", async (action) => {
    const pending = Promise.withResolvers<DraftRecord>();
    vi.spyOn(workshopApi, "approveBaseline").mockReturnValue(pending.promise);
    const initial = record();
    const { result, rerender } = renderHook((value) => useDraftSession(value, value.id), { initialProps: initial });
    let outcome!: Promise<boolean>;
    act(() => {
      outcome = result.current.approveBaseline();
    });
    const next = {
      ...record(draft({ title: { NB: "Nyere versjon" } }), 8),
      id: action === "navigate" ? "00000000-0000-0000-0000-000000000002" : initial.id,
    };
    if (action === "navigate") rerender(next);
    else if (action === "adopt") act(() => result.current.adoptRecord(next));
    else {
      vi.spyOn(workshopApi, "save").mockResolvedValue(next);
      act(() => result.current.edit(() => next.draft));
      await act(async () => {
        expect(await result.current.save()).toBe(true);
      });
    }
    await act(async () => {
      pending.resolve(record({ ...initial.draft, baseline: { kind: "APPROVED", draft: initial.draft } }, 2));
      expect(await outcome).toBe(false);
    });
    expect(result.current.draft).toEqual(next.draft);
    expect(result.current.session.revision).toBe(8);
  });
});
