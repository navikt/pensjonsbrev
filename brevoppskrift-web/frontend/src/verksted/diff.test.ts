import { describe, expect, it } from "vitest";

import { draft } from "~test/fixtures/workshop";

import { diffDrafts, wordDiff } from "./diff";
import { type Block } from "./types";

const paragraph = (id: string, nb: string): Block => ({
  type: "PARAGRAPH",
  id,
  text: [{ type: "TEXT", text: { NB: nb, NN: "nn", EN: "en" }, fontType: "PLAIN" }],
});

describe("diffDrafts", () => {
  it("reports additions, removals, changes with language-specific word diffs and moves", () => {
    const before = draft({ outline: [paragraph("a", "Hei verden"), paragraph("b", "To"), paragraph("c", "Tre")] });
    const after = draft({ outline: [paragraph("c", "Tre"), paragraph("a", "Hei kjære verden"), paragraph("n", "Ny")] });
    const diff = diffDrafts(before, after);
    expect(diff.blocks.get("n")).toBe("added");
    expect(diff.blocks.get("a")).toBe("changed");
    expect(diff.items.some((item) => item.change === "removed" && item.label.includes("To"))).toBe(true);
    expect(
      diff.items.find((item) => item.blockId === "a")?.words?.find((words) => words.language === "NB")?.parts,
    ).toEqual(
      expect.arrayContaining([expect.objectContaining({ type: "added", text: expect.stringContaining("kjære") })]),
    );
    expect(diff.blocks.get("c")).toBe("moved");
  });

  it("does not mistake inserting siblings for moving existing blocks", () => {
    const first = paragraph("a", "A");
    const second = paragraph("b", "B");
    const diff = diffDrafts(
      draft({ outline: [first, second] }),
      draft({ outline: [paragraph("new", "Ny"), first, second] }),
    );
    expect([...diff.blocks.entries()]).toEqual([["new", "added"]]);
  });

  it("ignores scenarios, comments, baselines and source hashes", () => {
    const before = draft();
    const after = draft({
      scenarios: [{ id: "s", name: "Scenario", values: { x: 1 }, choices: {} }],
      comments: [{ id: "c", anchor: { type: "DOCUMENT" }, text: "Hei", replies: [], states: [] }],
      baseline: { kind: "APPROVED", draft: before },
      source: { id: "source", commit: "a".repeat(40), files: {} },
    });
    expect(diffDrafts(before, after).items).toEqual([]);
  });

  it("reports field, choice, metadata and attachment changes", () => {
    const before = draft();
    const after = draft({
      metadata: { ...before.metadata, name: "Nytt navn" },
      fields: [{ id: "f", name: "name", kind: "STRING", nullable: false, children: [], enumValues: [] }],
      choices: [{ id: "c", name: "choice", prompt: { NB: "Ja" } }],
      attachments: [{ id: "attachment", revision: 1, draft: draft() }],
    });
    expect(diffDrafts(before, after).items.map((item) => item.area)).toEqual(
      expect.arrayContaining(["Datafelt", "Valg", "Metadata", "Vedlegg"]),
    );
  });
});

describe("wordDiff", () => {
  it("preserves whitespace and reconstructs both texts from insertions and deletions", () => {
    const parts = wordDiff("a  b\nc", "a x\nc");
    expect(
      parts
        .filter((part) => part.type !== "added")
        .map((part) => part.text)
        .join(""),
    ).toBe("a  b\nc");
    expect(
      parts
        .filter((part) => part.type !== "removed")
        .map((part) => part.text)
        .join(""),
    ).toBe("a x\nc");
    expect(parts.some((part) => part.type === "added")).toBe(true);
    expect(parts.some((part) => part.type === "removed")).toBe(true);
    expect(wordDiff("", "")).toEqual([]);
  });

  it("uses a lossless coarse diff when the word matrix would be too large", () => {
    const before = Array.from({ length: 300 }, (_, index) => `old${index}`).join(" ");
    const after = Array.from({ length: 300 }, (_, index) => `new${index}`).join(" ");
    expect(wordDiff(before, after)).toEqual([
      { type: "removed", text: before },
      { type: "added", text: after },
    ]);
  });
});
