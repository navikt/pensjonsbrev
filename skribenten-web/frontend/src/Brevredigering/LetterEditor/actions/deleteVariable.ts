import { type EditedDocument } from "~/types/brevbakerTypes";

import { type Action, withPatches } from "../lib/actions";
import { type Focus, type LetterEditorState, type LiteralIndex } from "../model/state";
import { isLiteral, isVariable } from "../model/utils";
import {
  addElements,
  mergeLiteralsIfPossible,
  newLiteral,
  positionInText,
  removeElements,
  text,
  textParentAt,
  withPositionInText,
} from "./common";

/**
 * The variable Backspace or Delete removes at the caret: the one right before or after the caret, or the variable the
 * focus is on.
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

/** Removes the variable at the index, joining the text around it and leaving the caret where it was. */
export const deleteVariable: Action<LetterEditorState, [variableIndex: LiteralIndex]> = withPatches(
  (draft, variableIndex) => {
    const parent = textParentAt(draft.redigertBrev, variableIndex);
    const position = positionInText(variableIndex);
    if (!parent || !isVariable(parent.content[position])) return;

    removeElements(position, 1, parent);

    const before = parent.content[position - 1];
    const after = parent.content[position];
    let focusPosition = position;
    let cursorPosition = 0;
    if (isLiteral(before)) {
      focusPosition = position - 1;
      cursorPosition = text(before).length;
      if (isLiteral(after)) {
        const merged = mergeLiteralsIfPossible(before, after);
        if (merged.length === 1) parent.content.splice(position - 1, 2, merged[0]);
      }
    } else if (!isLiteral(after)) {
      // Keep a literal for the caret, e.g. when the variable was all the text in a table cell.
      addElements([newLiteral()], position, parent.content, parent.deletedContent);
    }

    draft.focus = { ...withPositionInText(variableIndex, focusPosition), cursorPosition };
    draft.saveStatus = "DIRTY";
  },
);
