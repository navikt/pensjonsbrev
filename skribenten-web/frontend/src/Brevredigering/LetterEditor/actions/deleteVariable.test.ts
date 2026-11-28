import { applyPatches } from "immer";
import { describe, expect, it } from "vitest";

import Actions from "~/Brevredigering/LetterEditor/actions";
import { newLiteral } from "~/Brevredigering/LetterEditor/actions/common";
import { variableNextToCaret } from "~/Brevredigering/LetterEditor/actions/deleteVariable";
import { MergeTarget } from "~/Brevredigering/LetterEditor/actions/merge";
import { type Focus, type LetterEditorState } from "~/Brevredigering/LetterEditor/model/state";
import { cell, letter, literal, paragraph, row, table, variable } from "~test/support/letterEditorTestUtils";
import { projectLetter } from "~test/support/pasteTestUtils";

const cellIndex = { blockIndex: 0, contentIndex: 0, rowIndex: 0, cellIndex: 0 };
const inCell = (cellContentIndex: number, cursorPosition?: number): Focus => ({
  ...cellIndex,
  cellContentIndex,
  cursorPosition,
});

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

describe("deleteVariable", () => {
  it("joins new text around the variable and records the template variable as deleted, as one undo step", () => {
    const amount = variable("500 kr");
    const state = letter(
      paragraph([newLiteral({ editedText: "Beløp " }), amount, newLiteral({ editedText: " per mnd" })]),
    );

    const result = Actions.deleteVariable(state, { blockIndex: 0, contentIndex: 1 });

    expect(projectLetter(result)).toEqual(["P: Beløp  per mnd"]);
    expect(result.redigertBrev.blocks[0].content).toHaveLength(1);
    expect(result.redigertBrev.blocks[0].deletedContent).toEqual([amount.id]);
    expect(result.focus).toEqual({ blockIndex: 0, contentIndex: 0, cursorPosition: 6 });
    expect(result.history.entries).toHaveLength(1);
    const entry = result.history.entries[0];
    if (entry.type === "PATCH")
      expect(applyPatches(result, entry.inversePatches).redigertBrev).toEqual(state.redigertBrev);
  });

  it("puts the caret at the end of the text before a variable that ended a table cell", () => {
    const state = letter(paragraph([table([cell(literal("Beløp"))], [row(cell(literal("Kr "), variable("100")))])]));

    const result = Actions.deleteVariable(state, inCell(1));

    expect(projectLetter(result)).toEqual(["TABLE", "  th: Beløp", "  tr: Kr "]);
    expect(result.focus).toEqual(inCell(0, 3));
  });

  it("leaves an empty literal for the caret when the variable was all the text in a cell", () => {
    const state = letter(paragraph([table([cell(literal("Beløp"))], [row(cell(variable("100")))])]));

    const result = Actions.deleteVariable(state, inCell(0));

    const content = (result.redigertBrev.blocks[0].content[0] as { rows: { cells: { text: unknown[] }[] }[] }).rows[0]
      .cells[0].text;
    expect(content).toMatchObject([{ type: "LITERAL", editedText: null, text: "" }]);
    expect(result.focus).toEqual(inCell(0, 0));
  });
});

describe("merge in a table cell", () => {
  it("leaves the letter unchanged instead of merging the blocks around the table", () => {
    const state: LetterEditorState = letter(
      paragraph([literal("Før tabellen")]),
      paragraph([table([cell(literal("Beløp"))], [row(cell(literal("Kr "), variable("100"), literal(" i alt")))])]),
    );

    const result = Actions.merge(state, { ...inCell(2), blockIndex: 1 }, MergeTarget.PREVIOUS);

    expect(result.redigertBrev).toBe(state.redigertBrev);
  });
});
