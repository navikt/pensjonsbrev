import { type Draft } from "immer";

import { type Content, type EditedDocument, TITLE_INDEX } from "~/types/brevbakerTypes";

import { type Focus, type LiteralIndex } from "../model/state";
import { isItemList, isLiteral, isTableCellIndex, isVariable } from "../model/utils";
import { isItemContentIndex, isTable, positionInText, text, withPositionInText } from "./common";

type TextParent = { content: Draft<Content[]>; deletedContent: Draft<number[]>; id: number | null };

/**
 * The variable Backspace or Delete would reach at the caret: the one right before or after the caret, or the variable
 * the focus is on. Variables hold case data, so these keys leave them alone; selecting and deleting removes them.
 */
export function variableNextToCaret(
  document: EditedDocument,
  focus: Focus,
  direction: "backward" | "forward",
): LiteralIndex | undefined {
  const parent = textParentAt(document, focus);
  if (!parent) return undefined;
  const { cursorPosition, selectAll: _selectAll, ...index } = focus;
  const position = positionInText(index);
  const content = parent.content[position];

  if (isVariable(content)) {
    // A focus without a position is on the variable itself, as after clicking it.
    const isAfter = cursorPosition === undefined || cursorPosition > 0;
    const isBefore = cursorPosition === undefined || cursorPosition === 0;
    return (direction === "backward" ? isAfter : isBefore) ? index : undefined;
  }
  if (!isLiteral(content) || cursorPosition === undefined) return undefined;

  const neighbour = direction === "backward" ? position - 1 : position + 1;
  const isAtEdge = direction === "backward" ? cursorPosition === 0 : cursorPosition >= text(content).length;
  return isAtEdge && isVariable(parent.content[neighbour]) ? withPositionInText(index, neighbour) : undefined;
}

/** The paragraph, heading, list item, table cell or letter title an index points into. */
function textParentAt(document: Draft<EditedDocument>, index: LiteralIndex): TextParent | undefined {
  if (index.blockIndex === TITLE_INDEX) {
    const { title } = document;
    return { content: title.text, deletedContent: title.deletedContent, id: null };
  }
  const block = document.blocks[index.blockIndex];
  if (!block) return undefined;
  const content = block.content[index.contentIndex];
  if (isTableCellIndex(index)) {
    if (!isTable(content)) return undefined;
    const cell =
      index.rowIndex === -1
        ? content.header.colSpec[index.cellIndex]?.headerContent
        : content.rows[index.rowIndex]?.cells[index.cellIndex];
    return cell && { content: cell.text, deletedContent: cell.deletedContent, id: cell.id ?? null };
  }
  if (isItemContentIndex(index)) {
    const item = isItemList(content) ? content.items[index.itemIndex] : undefined;
    return item && { content: item.content, deletedContent: item.deletedContent, id: item.id ?? null };
  }
  return { content: block.content, deletedContent: block.deletedContent, id: block.id ?? null };
}
