import { describe, expect, it } from "vitest";

import { variableNextToCaret } from "~/Brevredigering/LetterEditor/actions/variableNextToCaret";
import { type Focus } from "~/Brevredigering/LetterEditor/model/state";
import { letter, literal, paragraph, variable } from "~test/support/letterEditorTestUtils";

describe("variableNextToCaret", () => {
  const state = letter(paragraph([literal("Beløp "), variable("500 kr"), literal(" per mnd")]));
  const at = (contentIndex: number, cursorPosition?: number): Focus => ({
    blockIndex: 0,
    contentIndex,
    cursorPosition,
  });

  it.each([
    ["Backspace at the start of the text after it", at(2, 0), "backward", at(1)],
    ["Delete at the end of the text before it", at(0, 6), "forward", at(1)],
    ["Backspace with the focus after it", at(1, 1), "backward", at(1)],
    ["Delete with the focus before it", at(1, 0), "forward", at(1)],
    ["Backspace with the focus on it, as after a click", at(1), "backward", at(1)],
  ] as const)("finds the variable for %s", (_, focus, direction, expected) => {
    expect(variableNextToCaret(state.redigertBrev, focus, direction)).toEqual(expected);
  });

  it.each([
    ["Backspace inside the text after it", at(2, 1), "backward"],
    ["Delete at the start of the text after it", at(2, 0), "forward"],
    ["Backspace with the focus before it", at(1, 0), "backward"],
  ] as const)("finds nothing for %s", (_, focus, direction) => {
    expect(variableNextToCaret(state.redigertBrev, focus, direction)).toBeUndefined();
  });
});
