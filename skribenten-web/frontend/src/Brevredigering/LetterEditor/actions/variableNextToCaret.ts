import { type EditedDocument } from "~/types/brevbakerTypes";

import { type Focus, type LiteralIndex } from "../model/state";
import { isLiteral, isVariable } from "../model/utils";
import { positionInText, text, textParentAt, withPositionInText } from "./common";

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
