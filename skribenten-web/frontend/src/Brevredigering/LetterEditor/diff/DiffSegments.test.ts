import { describe, expect, it } from "vitest";

import {
  diffSegmentSignature,
  getEditableCharacterOffset,
  renderDiffSegments,
  renderPlainText,
} from "~/Brevredigering/LetterEditor/diff/DiffSegments";
import { type DiffSegment } from "~/Brevredigering/LetterEditor/diff/diffModel";

const segments: DiffSegment[] = [
  { type: "unchanged", text: "Før " },
  { type: "deleted", text: "gammel " },
  { type: "inserted", text: "ny " },
  { type: "unchanged", text: "tekst" },
];

describe("DiffSegments DOM behavior", () => {
  it("renders class-based markers and restores plain editable text", () => {
    const element = document.createElement("span");
    element.contentEditable = "true";

    renderDiffSegments(element, segments, `hash:key:${diffSegmentSignature(segments)}`);

    expect(element.querySelector("[data-diff-insertion]")?.className).toBe("attestant-diff-inserted");
    expect(element.querySelector("[data-diff-deletion]")?.className).toBe("attestant-diff-deleted");
    expect((element.querySelector("[data-diff-deletion]") as HTMLElement).contentEditable).toBe("false");

    renderPlainText(element, "Før ny tekst");
    expect(element.textContent).toBe("Før ny tekst");
    expect(element.querySelector("[data-diff-deletion],[data-diff-insertion]")).toBeNull();
    expect(element.dataset.diffVersion).toBeUndefined();
    expect(element.childNodes).toHaveLength(1);
    expect(element.firstChild?.nodeType).toBe(Node.TEXT_NODE);
  });

  it("updates plain text in place without rewriting unchanged text", () => {
    const element = document.createElement("span");
    renderPlainText(element, "Original text");
    const textNode = element.firstChild!;
    const observer = new MutationObserver(() => {});
    observer.observe(element, { childList: true, characterData: true, subtree: true });

    renderPlainText(element, "Edited text");

    expect(element.firstChild).toBe(textNode);
    expect(textNode.nodeValue).toBe("Edited text");
    expect(observer.takeRecords().map((record) => record.type)).toEqual(["characterData"]);

    renderPlainText(element, "Edited text");
    expect(observer.takeRecords()).toEqual([]);
    observer.disconnect();
  });

  it("normalizes split text and diff wrappers even when their text is unchanged", () => {
    const element = document.createElement("span");
    element.append(document.createTextNode("Plain "), document.createTextNode("text"));

    renderPlainText(element, "Plain text");
    expect(element.childNodes).toHaveLength(1);
    expect(element.firstChild?.nodeValue).toBe("Plain text");

    renderDiffSegments(element, [{ type: "unchanged", text: "Plain text" }], "diff");
    renderPlainText(element, "Plain text");
    expect(element.childNodes).toHaveLength(1);
    expect(element.firstChild?.nodeType).toBe(Node.TEXT_NODE);
    expect(element.firstChild?.nodeValue).toBe("Plain text");
    expect(element.dataset.diffVersion).toBeUndefined();
  });

  it("calculates the editable caret offset without deleted text", () => {
    const element = document.createElement("span");
    element.contentEditable = "true";
    document.body.appendChild(element);
    renderDiffSegments(element, segments, `hash:key:${diffSegmentSignature(segments)}`);

    const finalTextNode = element.lastChild?.firstChild;
    if (!finalTextNode) throw new Error("Expected final text node");
    const range = document.createRange();
    range.setStart(finalTextNode, 2);
    range.collapse(true);
    const selection = globalThis.getSelection();
    selection?.removeAllRanges();
    selection?.addRange(range);

    expect(getEditableCharacterOffset(element)).toBe("Før ny ".length + 2);

    selection?.removeAllRanges();
    element.remove();
  });

  it("changes the render signature when segment content changes", () => {
    expect(diffSegmentSignature(segments)).not.toBe(
      diffSegmentSignature(
        segments.map((segment) => (segment.type === "inserted" ? { ...segment, text: "annen " } : segment)),
      ),
    );
  });

  it("returns a compact signature without embedding segment text", () => {
    const signature = diffSegmentSignature(segments);

    expect(signature).toMatch(/^[\da-f]{8}$/);
    expect(signature).not.toContain("gammel");
  });
});
