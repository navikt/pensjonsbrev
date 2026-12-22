import { describe, expect, it } from "vitest";

import { addComment, addReply, isOrphaned, openCommentCount, setResolved } from "./comments";
import { newDraft } from "./draftOps";

describe("append-only review comments", () => {
  it("adds unstamped comments/replies/states while preserving recorded history", () => {
    const first = addComment([], { anchor: { type: "DOCUMENT" }, text: " Kommentar ", role: " jurist " });
    const saved = [{ ...first[0], author: "Test", at: "2026-01-01T12:00:00Z" }];
    const replied = addReply(saved, saved[0].id, " Svar ");
    const resolved = setResolved(replied, saved[0].id, true);
    const reopened = setResolved(resolved, saved[0].id, false);
    expect(saved[0].replies).toEqual([]);
    expect(reopened[0]).toMatchObject({
      text: "Kommentar",
      role: "jurist",
      author: "Test",
      replies: [{ text: "Svar" }],
    });
    expect(reopened[0].states.map((state) => state.resolved)).toEqual([true, false]);
    expect(reopened[0].replies[0].author).toBeUndefined();
    expect(reopened[0].states[0].at).toBeUndefined();
    expect(setResolved(reopened, saved[0].id, false)).toEqual(reopened);
    expect(addReply(reopened, saved[0].id, " ")).toEqual(reopened);
    expect(openCommentCount(reopened)).toBe(1);
  });
  it("keeps comments whose anchored elements were removed", () => {
    const draft = newDraft({ name: "Test", type: "AUTOBREV", targetModule: "PENSJON", languages: ["NB"] });
    const comments = addComment([], { anchor: { type: "BLOCK", blockId: "removed" }, text: "Behold meg" });
    expect(isOrphaned(comments[0], draft)).toBe(true);
    expect(openCommentCount(comments)).toBe(1);
    expect(comments[0].text).toBe("Behold meg");
  });
});
