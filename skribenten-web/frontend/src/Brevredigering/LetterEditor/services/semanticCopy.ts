import type React from "react";

// Numbered like the editor's "Overskrift 1–3", which is also how pasting maps h1–h3 back to title blocks.
const CLIPBOARD_HEADING_TAGS = { TITLE1: "h1", TITLE2: "h2", TITLE3: "h3" } as const;
const FONT_TAGS: Partial<Record<string, "b" | "i">> = { BOLD: "b", ITALIC: "i" };
const INLINE_TAGS = new Set(["SPAN", "B", "I", "BR"]);
const CELL_OR_ITEM_TAGS = new Set(["TD", "TH", "LI"]);
const TABLE_AND_LIST_TAGS = new Set(["TABLE", "THEAD", "TBODY", "TR", "UL", "OL"]);
const KEPT_ATTRIBUTES = new Set(["rowspan", "colspan"]);
// Editor-only markup: action buttons, word joiners and attestant diff decorations. Variables stay, as plain text.
const NOT_LETTER_CONTENT = '[contenteditable="false"]:not([data-variable]), [data-diff-deletion], button';
// Zero-width space (empty literals) and word joiner (between adjacent literals) are editor-only characters.
const EDITOR_ONLY_CHARACTERS = /[\u200B\u2060]/g;

/**
 * The editor only carries block types and bold/italic as classes and attributes, so the browser's own copy loses
 * them. Writes semantic html instead, so pasting into Skribenten or other applications keeps headings, paragraphs,
 * lists, tables and formatting. Part of a heading copies as plain text, like in Word.
 *
 * Returns false, leaving the browser's own copy, when the selection isn't inside `root`.
 */
export function writeSemanticClipboard(event: React.ClipboardEvent<HTMLElement>, root: HTMLElement): boolean {
  const selection = globalThis.getSelection();
  if (!selection || selection.rangeCount === 0 || selection.isCollapsed) return false;

  const range = selection.getRangeAt(0);
  if (!root.contains(range.commonAncestorContainer)) return false;

  const clipboard = root.ownerDocument.createElement("div");
  clipboard.append(range.cloneContents());
  wrapInSelectedAncestors(clipboard, range, root);
  toSemanticHtml(clipboard);

  event.clipboardData.setData("text/html", clipboard.innerHTML);
  event.clipboardData.setData("text/plain", toPlainTextWithoutFinalBlockBreak(clipboard));
  return true;
}

/**
 * The browser clones a selection without the elements around it, so add back those that matter: formatting, a whole
 * heading, and the table or list around several selected cells or items. Text within one cell or item stays text.
 */
function wrapInSelectedAncestors(clipboard: HTMLElement, range: Range, root: HTMLElement) {
  let isWithinOneCellOrItem = false;
  for (let node: Node | null = range.commonAncestorContainer; node && node !== root; node = node.parentNode) {
    if (!(node instanceof HTMLElement)) continue;
    if (CELL_OR_ITEM_TAGS.has(node.tagName)) isWithinOneCellOrItem = true;

    const isFormattedText = node.dataset.fontType !== undefined;
    const isWholeHeading = node.parentNode === root && headingTagOf(node) !== undefined && isFullySelected(range, node);
    const isTableOrListAroundSelection = !isWithinOneCellOrItem && TABLE_AND_LIST_TAGS.has(node.tagName);
    // Text and a list or table in one paragraph block are split into a paragraph and the list or table.
    const isMixedParagraph =
      node.parentNode === root &&
      node.classList.contains("PARAGRAPH") &&
      clipboard.querySelector(":scope > :is(ul, ol, table)") !== null;
    if (isFormattedText || isWholeHeading || isTableOrListAroundSelection || isMixedParagraph) {
      const wrapper = node.cloneNode(false) as HTMLElement;
      wrapper.append(...clipboard.childNodes);
      clipboard.append(wrapper);
    }
  }
}

function toSemanticHtml(clipboard: HTMLElement) {
  const document = clipboard.ownerDocument;

  for (const element of clipboard.querySelectorAll(NOT_LETTER_CONTENT)) element.remove();

  for (const text of clipboard.querySelectorAll<HTMLElement>("[data-font-type]")) {
    const tag = FONT_TAGS[text.dataset.fontType ?? ""];
    if (tag) {
      const formatted = document.createElement(tag);
      formatted.append(...text.childNodes);
      text.append(formatted);
    }
  }

  for (const block of clipboard.querySelectorAll<HTMLElement>(":scope > div")) {
    const headingTag = headingTagOf(block);
    if (headingTag) {
      const heading = document.createElement(headingTag);
      // Heading blocks hold their text in an h2–h4, whose level follows the page's h1 title rather than the block type.
      heading.append(...(block.querySelector(":scope > :is(h2, h3, h4)") ?? block).childNodes);
      block.replaceWith(heading);
    } else if (block.classList.contains("PARAGRAPH")) {
      block.replaceWith(...splitIntoParagraphs(block));
    }
  }

  for (const element of clipboard.querySelectorAll("*")) {
    for (const { name } of [...element.attributes]) {
      if (!KEPT_ATTRIBUTES.has(name)) element.removeAttribute(name);
    }
  }
  for (const span of clipboard.querySelectorAll("span")) span.replaceWith(...span.childNodes);

  const textNodes = document.createTreeWalker(clipboard, NodeFilter.SHOW_TEXT);
  while (textNodes.nextNode()) {
    textNodes.currentNode.textContent = (textNodes.currentNode.textContent ?? "").replaceAll(
      EDITOR_ONLY_CHARACTERS,
      "",
    );
  }
}

/** A paragraph block can also hold lists and tables, which can't be nested in <p>. */
function splitIntoParagraphs(block: HTMLElement): Node[] {
  const pieces: Node[] = [];
  let paragraph: HTMLParagraphElement | undefined;
  for (const child of [...block.childNodes]) {
    if (child.nodeType === Node.TEXT_NODE || INLINE_TAGS.has((child as Element).tagName)) {
      if (!paragraph) {
        paragraph = block.ownerDocument.createElement("p");
        pieces.push(paragraph);
      }
      paragraph.append(child);
    } else {
      paragraph = undefined;
      pieces.push(child);
    }
  }
  return pieces;
}

/**
 * Plain text that keeps exactly the selected characters, including spaces and line breaks at either end. Only the line
 * break that ends the last block is left out, since it was not selected.
 */
function toPlainTextWithoutFinalBlockBreak(clipboard: HTMLElement): string {
  const output = { endsWithBlockBreak: false };
  const text = toPlainText(clipboard, output);
  return output.endsWithBlockBreak ? text.slice(0, -1) : text;
}

/** Plain text with a line per block, list item, table row and line break, and tabs between table cells. */
function toPlainText(node: Node, output: { endsWithBlockBreak: boolean }): string {
  if (node.nodeType === Node.TEXT_NODE) {
    const text = node.textContent ?? "";
    if (text) output.endsWithBlockBreak = false;
    return text;
  }
  if (!(node instanceof Element)) return "";
  if (node.tagName === "BR") {
    output.endsWithBlockBreak = false;
    return "\n";
  }

  const inner = Array.from(node.childNodes, (child) => toPlainText(child, output)).join("");
  switch (node.tagName) {
    case "TD":
    case "TH": {
      if (!node.nextElementSibling) return inner;
      output.endsWithBlockBreak = false;
      return `${inner}\t`;
    }
    case "P":
    case "H1":
    case "H2":
    case "H3":
    case "LI":
    case "TR":
    case "UL":
    case "OL":
    case "TABLE": {
      // A nested block already ended the line. A line break the user added is content, so the block still ends it.
      if (inner.endsWith("\n") && output.endsWithBlockBreak) return inner;
      output.endsWithBlockBreak = true;
      return `${inner}\n`;
    }
    default: {
      return inner;
    }
  }
}

function headingTagOf(block: HTMLElement) {
  if (block.tagName === "H1") return "h1";
  return Object.entries(CLIPBOARD_HEADING_TAGS).find(([type]) => block.classList.contains(type))?.[1];
}

function isFullySelected(range: Range, block: HTMLElement) {
  // Compare against the letter content only, since the block can also hold action controls (e.g. "Behold"/"Slett").
  const texts = Array.from(block.querySelectorAll("[data-literal], [data-variable]"), (text) => text.textContent ?? "");
  const selected = range.toString().replaceAll(EDITOR_ONLY_CHARACTERS, "").trim();
  return selected.length > 0 && selected === texts.join("").replaceAll(EDITOR_ONLY_CHARACTERS, "").trim();
}
