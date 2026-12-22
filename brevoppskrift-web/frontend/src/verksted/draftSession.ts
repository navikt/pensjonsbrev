import { isEqual } from "lodash";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";

import { type ApiProblem, toApiProblem, workshopApi } from "./api";
import { createHistory, type History, pushHistory, redo, undo } from "./history";
import { type ArchiveReason, type Draft, type DraftRecord, type DraftStatus } from "./types";

export type SaveState =
  | { state: "idle" }
  | { state: "saving" }
  | { state: "conflict"; currentRevision?: number }
  | { state: "error"; message: string; status?: number; unavailable: boolean };

/** Serverskriving som endrer revisjonen. Bare én kan pågå om gangen. */
export type WriteKind = "save" | "status" | "baseline" | "archive";

export type Session = {
  history: History<Draft>;
  saved: Draft;
  revision: number;
  status: DraftStatus;
  save: SaveState;
  pendingWrite?: WriteKind;
  archived: boolean;
};

export type SessionAction =
  | { type: "edit"; next: Draft; key?: string }
  | { type: "undo" }
  | { type: "redo" }
  | { type: "writeStarted"; kind: WriteKind }
  | { type: "writeFailed" }
  | { type: "saveStarted" }
  | { type: "saveSucceeded"; record: DraftRecord; sent: Draft }
  | { type: "saveFailed"; problem: ApiProblem }
  | { type: "archived" }
  | { type: "adoptRecord"; record: DraftRecord };

export function createSession(record: DraftRecord): Session {
  return {
    history: createHistory(record.draft),
    saved: record.draft,
    revision: record.revision,
    status: record.status,
    save: { state: "idle" },
    archived: Boolean(record.archivedAt),
  };
}

function persistedEvents<T extends { id: string }>(local: T[], server: T[]): T[] {
  const knownIds = new Set(server.map((event) => event.id));
  return [...server, ...local.filter((event) => !knownIds.has(event.id))];
}

export function mergeServerStamps(local: Draft, server: Draft): Draft {
  const localComments = new Map(local.comments.map((comment) => [comment.id, comment]));
  const serverAttachments = new Map(server.attachments.map((attachment) => [attachment.id, attachment]));
  // Lagret gjennomgangshistorikk er append-only, også når brukeren angrer mens lagringen pågår.
  const comments = persistedEvents(local.comments, server.comments).map((comment) => {
    const later = localComments.get(comment.id);
    return later
      ? {
          ...comment,
          replies: persistedEvents(later.replies, comment.replies),
          states: persistedEvents(later.states, comment.states),
        }
      : comment;
  });
  return {
    ...local,
    comments,
    baseline: server.baseline,
    attachments: local.attachments.map((attachment) => {
      const saved = serverAttachments.get(attachment.id);
      return saved ? { ...attachment, draft: mergeServerStamps(attachment.draft, saved.draft) } : attachment;
    }),
  };
}

export function sessionReducer(session: Session, action: SessionAction): Session {
  switch (action.type) {
    case "edit":
      // Arkivering låser utkastet; en sen redigering skal ikke kunne bli et ulagret, uløselig utkast.
      if (session.archived || session.pendingWrite === "archive") return session;
      return { ...session, history: pushHistory(session.history, action.next, action.key) };
    case "undo":
      return { ...session, history: undo(session.history) };
    case "redo":
      return { ...session, history: redo(session.history) };
    case "writeStarted":
      return { ...session, history: { ...session.history, lastKey: undefined }, pendingWrite: action.kind };
    case "writeFailed":
      return { ...session, pendingWrite: undefined };
    case "archived":
      return { ...session, pendingWrite: undefined, archived: true };
    case "saveStarted":
      return {
        ...session,
        history: { ...session.history, lastKey: undefined },
        save: { state: "saving" },
        pendingWrite: "save",
      };
    case "saveSucceeded": {
      const { record, sent } = action;
      const mergeSaved = (draft: Draft) =>
        Object.is(draft, sent) ? record.draft : mergeServerStamps(draft, record.draft);
      return {
        ...session,
        revision: record.revision,
        status: record.status,
        saved: record.draft,
        save: { state: "idle" },
        pendingWrite: undefined,
        history:
          Object.is(session.history.present, sent) && session.history.future.length === 0
            ? createHistory(record.draft)
            : {
                ...session.history,
                past: session.history.past.map(mergeSaved),
                present: mergeSaved(session.history.present),
                future: session.history.future.map(mergeSaved),
              },
      };
    }
    case "saveFailed":
      return {
        ...session,
        pendingWrite: undefined,
        save: action.problem.isConflict
          ? { state: "conflict", currentRevision: action.problem.currentRevision }
          : {
              state: "error",
              message: action.problem.message,
              status: action.problem.status,
              unavailable: action.problem.unavailable,
            },
      };
    case "adoptRecord":
      return createSession(action.record);
  }
}

export function isDirty(session: Session): boolean {
  return !isEqual(session.history.present, session.saved);
}

export function useDraftSession(initial: DraftRecord, draftId: string) {
  const [session, setSession] = useState(() => createSession(initial));
  const ref = useRef(session);
  const sequence = useRef(0);
  const identity = useRef(draftId);
  useEffect(
    () => () => {
      sequence.current++;
    },
    [],
  );

  const apply = useCallback((action: SessionAction) => {
    ref.current = sessionReducer(ref.current, action);
    setSession(ref.current);
  }, []);
  useEffect(() => {
    if (identity.current !== draftId) {
      identity.current = draftId;
      sequence.current++;
      apply({ type: "adoptRecord", record: initial });
    }
  }, [apply, draftId, initial]);

  const edit = useCallback(
    (updater: (draft: Draft) => Draft, key?: string) =>
      apply({ type: "edit", next: updater(ref.current.history.present), key }),
    [apply],
  );
  const save = useCallback(async (): Promise<boolean> => {
    const current = ref.current;
    if (identity.current !== draftId || current.pendingWrite || current.archived || current.save.state === "conflict")
      return false;
    const sent = current.history.present;
    const id = ++sequence.current;
    apply({ type: "saveStarted" });
    try {
      const record = await workshopApi.save(draftId, current.revision, sent);
      if (id !== sequence.current) return false;
      apply({ type: "saveSucceeded", record, sent });
      return true;
    } catch (error) {
      if (id === sequence.current) apply({ type: "saveFailed", problem: toApiProblem(error) });
      return false;
    }
  }, [apply, draftId]);
  const adoptRecord = useCallback(
    (record: DraftRecord) => {
      sequence.current++;
      apply({ type: "adoptRecord", record });
    },
    [apply],
  );

  /**
   * Skriver mot den lagrede revisjonen. Svaret kvitterer for skrivingen (ny revisjon, status og
   * serverstempler) uten å erstatte lokale endringer som er gjort mens forespørselen pågikk.
   * Returnerer false når svaret ikke lenger gjelder (annet utkast, adoptert versjon) eller når
   * skrivingen ikke kunne starte. Feil fra serveren kastes videre.
   */
  const writeSaved = useCallback(
    async (kind: Exclude<WriteKind, "save">, call: (revision: number) => Promise<DraftRecord | undefined>) => {
      const current = ref.current;
      if (
        identity.current !== draftId ||
        current.pendingWrite ||
        current.archived ||
        current.save.state === "conflict" ||
        isDirty(current)
      )
        return false;
      const sent = current.history.present;
      const id = ++sequence.current;
      apply({ type: "writeStarted", kind });
      let record: DraftRecord | undefined;
      try {
        record = await call(current.revision);
      } catch (error) {
        if (id === sequence.current) apply({ type: "writeFailed" });
        throw error;
      }
      if (id !== sequence.current || identity.current !== draftId || (record && record.id !== draftId)) return false;
      apply(record ? { type: "saveSucceeded", record, sent } : { type: "archived" });
      return true;
    },
    [apply, draftId],
  );
  const approveBaseline = useCallback(
    () => writeSaved("baseline", (revision) => workshopApi.approveBaseline(draftId, revision)),
    [writeSaved, draftId],
  );
  const setStatus = useCallback(
    (status: DraftStatus) => writeSaved("status", (revision) => workshopApi.setStatus(draftId, revision, status)),
    [writeSaved, draftId],
  );
  const archive = useCallback(
    (reason: ArchiveReason) =>
      writeSaved("archive", async (revision) => {
        await workshopApi.archive(draftId, revision, reason);
        return undefined;
      }),
    [writeSaved, draftId],
  );

  return {
    session,
    draft: session.history.present,
    dirty: useMemo(() => isDirty(session), [session]),
    edit,
    save,
    undo: useCallback(() => apply({ type: "undo" }), [apply]),
    redo: useCallback(() => apply({ type: "redo" }), [apply]),
    adoptRecord,
    approveBaseline,
    setStatus,
    archive,
  };
}
