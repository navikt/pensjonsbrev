import { applyPatches } from "immer";
import { describe, expect, it } from "vitest";

import Actions from "~/Brevredigering/LetterEditor/actions";
import { create, text, textContentAtIndex } from "~/Brevredigering/LetterEditor/actions/common";
import { type LetterEditorState } from "~/Brevredigering/LetterEditor/model/state";
import { FontType, type LiteralValue, TITLE_INDEX } from "~/types/brevbakerTypes";
import { brevResponse, editedLetter } from "~test/support/brevFixtures";
import {
  cell,
  item,
  itemList,
  letter,
  literal,
  paragraph,
  row,
  table,
  title1,
  variable,
} from "~test/support/letterEditorTestUtils";
import { projectLetter } from "~test/support/pasteTestUtils";

const bold = (value: string): LiteralValue => ({ ...literal(value), fontType: FontType.BOLD });
const historyLength = (state: LetterEditorState) => state.history?.entries.length ?? 0;

describe("typing over a selection", () => {
  const state = letter(paragraph([literal("Før "), bold("fet"), literal(" etter")]));
  const acrossLiterals = {
    start: { blockIndex: 0, contentIndex: 1, cursorPosition: 1 },
    end: { blockIndex: 0, contentIndex: 2, cursorPosition: 3 },
  };

  it("replaces text across literals and keeps the formatting where the selection starts", () => {
    const result = Actions.replaceSelectionWithText(state, acrossLiterals, "X");

    expect(projectLetter(result)).toEqual(["P: Før **fX**ter"]);
    expect(result.focus).toMatchObject({ blockIndex: 0, contentIndex: 1, cursorPosition: 2 });
  });

  it.each([
    ["at the start of bold text and ending in plain text", 1, 0, 2, 3, ["P: Før **X**ter"]],
    ["at the end of plain text, right before bold text", 0, 4, 2, 3, ["P: Før **X**ter"]],
    ["in plain text and ending in bold text", 0, 1, 1, 2, ["P: FX**t** etter"]],
  ])("takes the format of the first selected character, for a selection starting %s", (_, sc, sp, ec, ep, expected) => {
    const selection = {
      start: { blockIndex: 0, contentIndex: sc, cursorPosition: sp },
      end: { blockIndex: 0, contentIndex: ec, cursorPosition: ep },
    };

    expect(projectLetter(Actions.replaceSelectionWithText(state, selection, "X"))).toEqual(expected);
  });

  it("replaces text across literals in the letter title", () => {
    const withTitle = create(
      brevResponse({
        redigertBrev: editedLetter({
          title: { text: [literal("Vedtak om "), variable("alderspensjon"), literal(" fra mai")], deletedContent: [] },
          blocks: [paragraph([literal("Tekst")])],
        }),
      }),
    );

    const result = Actions.replaceSelectionWithText(
      withTitle,
      {
        start: { blockIndex: TITLE_INDEX, contentIndex: 0, cursorPosition: 7 },
        end: { blockIndex: TITLE_INDEX, contentIndex: 2, cursorPosition: 4 },
      },
      "endring",
    );

    expect(result.redigertBrev.title.text.map((content) => text(content as LiteralValue)).join("")).toBe(
      "Vedtak endring mai",
    );
  });

  describe("across the title/body boundary", () => {
    const body = letter(paragraph([literal("Første setning")]));
    const state = {
      ...body,
      redigertBrev: { ...body.redigertBrev, title: { text: [bold("Vedtak")], deletedContent: [] } },
    };
    const selection = {
      start: { blockIndex: TITLE_INDEX, contentIndex: 0, cursorPosition: 3 },
      end: { blockIndex: 0, contentIndex: 0, cursorPosition: 7 },
    };

    it("types into the title, leaving unselected body text in its paragraph", () => {
      const result = Actions.replaceSelectionWithText(state, selection, "legg");
      expect(result.redigertBrev.title.text).toMatchObject([{ editedText: "Vedlegg", fontType: "BOLD" }]);
      expect(projectLetter(result)).toEqual(["P: setning"]);
      expect(result.focus).toEqual({ ...selection.start, cursorPosition: 7 });
      expect(historyLength(result)).toBe(1);
    });

    it("Enter starts a body paragraph, and Shift+Enter keeps the selection since the title takes no line break", () => {
      const enter = Actions.replaceSelectionWithBreak(state, selection, "paragraph");
      expect(enter.redigertBrev.title.text.map(text)).toEqual(["Ved"]);
      expect(enter.redigertBrev.blocks).toHaveLength(2);
      expect(enter.redigertBrev.blocks[0]).toMatchObject({ type: "PARAGRAPH", content: [{ type: "LITERAL" }] });
      expect(enter.focus).toEqual({ blockIndex: 0, contentIndex: 0, cursorPosition: 0 });
      expect(historyLength(enter)).toBe(1);

      expect(Actions.replaceSelectionWithBreak(state, selection, "lineBreak")).toBe(state);
    });

    it("Enter at a collapsed title caret moves the suffix and tracks moved template content", () => {
      const suffix = variable("navn");
      const title = { text: [literal("Hei "), suffix], deletedContent: [] };
      const result = Actions.split(
        { ...body, redigertBrev: { ...body.redigertBrev, title } },
        { blockIndex: TITLE_INDEX, contentIndex: 0 },
        4,
      );
      expect(result.redigertBrev.title).toEqual({ text: [title.text[0]], deletedContent: [suffix.id] });
      expect(result.redigertBrev.blocks[0]).toMatchObject({
        type: "PARAGRAPH",
        content: [{ type: "LITERAL" }, suffix, { type: "LITERAL" }],
      });
      expect(result.focus).toEqual({ blockIndex: 0, contentIndex: 0, cursorPosition: 0 });
    });

    it("Enter right after a title variable leaves both halves ending in a literal to type in", () => {
      const name = variable("navn");
      const title = { text: [literal("Hei "), name, literal(" og "), variable("etternavn")], deletedContent: [] };
      const result = Actions.split(
        { ...body, redigertBrev: { ...body.redigertBrev, title } },
        { blockIndex: TITLE_INDEX, contentIndex: 1 },
        name.text.length,
      );
      expect(result.redigertBrev.title.text).toMatchObject([title.text[0], name, { type: "LITERAL", id: null }]);
      expect(result.redigertBrev.blocks[0].content).toMatchObject([
        title.text[2],
        title.text[3],
        { type: "LITERAL", id: null },
      ]);
    });
  });

  it.each([
    ["header", -1, "  th: Periode", "  tr: Celle"],
    ["body", 0, "  th: Kolonne", "  tr: Periode"],
  ])("replaces the whole text of a table %s cell", (_, rowIndex, header, body) => {
    const withTable = letter(paragraph([table([cell(literal("Kolonne"))], [row(cell(literal("Celle")))])]));
    const index = { blockIndex: 0, contentIndex: 0, rowIndex, cellIndex: 0, cellContentIndex: 0 };
    const length = rowIndex === -1 ? "Kolonne".length : "Celle".length;

    const result = Actions.replaceSelectionWithText(
      withTable,
      { start: { ...index, cursorPosition: 0 }, end: { ...index, cursorPosition: length } },
      "Periode",
    );

    expect(projectLetter(result)).toEqual(["TABLE", header, body]);
  });

  it("does nothing for a selection that ends before it starts", () => {
    const result = Actions.replaceSelectionWithText(
      state,
      { start: acrossLiterals.end, end: acrossLiterals.start },
      "X",
    );

    expect(result).toBe(state);
  });

  it("Enter over a selection deletes it and splits the paragraph as one undo step", () => {
    const result = Actions.replaceSelectionWithBreak(state, acrossLiterals, "paragraph");

    expect(projectLetter(result)).toEqual(["P: Før **f**", "P: ter"]);
    expect(historyLength(result)).toBe(historyLength(state) + 1);
  });

  it("Shift+Enter over a selection deletes it and adds a line break", () => {
    const result = Actions.replaceSelectionWithBreak(state, acrossLiterals, "lineBreak");

    expect(result.redigertBrev.blocks).toHaveLength(1);
    expect(result.redigertBrev.blocks[0].content.map((content) => content.type)).toContain("NEW_LINE");
  });

  it.each([
    [
      "Enter in a table cell",
      paragraph([table([cell(literal("Topp"))], [row(cell(literal("Celle med tekst")))])]),
      {
        start: { blockIndex: 0, contentIndex: 0, rowIndex: 0, cellIndex: 0, cellContentIndex: 0, cursorPosition: 6 },
        end: { blockIndex: 0, contentIndex: 0, rowIndex: 0, cellIndex: 0, cellContentIndex: 0, cursorPosition: 10 },
      },
      "paragraph",
    ],
    [
      "Shift+Enter in a table cell",
      paragraph([table([cell(literal("Topp"))], [row(cell(literal("Celle med tekst")))])]),
      {
        start: { blockIndex: 0, contentIndex: 0, rowIndex: 0, cellIndex: 0, cellContentIndex: 0, cursorPosition: 6 },
        end: { blockIndex: 0, contentIndex: 0, rowIndex: 0, cellIndex: 0, cellContentIndex: 0, cursorPosition: 10 },
      },
      "lineBreak",
    ],
    [
      "Shift+Enter in a heading",
      title1(literal("En overskrift")),
      {
        start: { blockIndex: 0, contentIndex: 0, cursorPosition: 3 },
        end: { blockIndex: 0, contentIndex: 0, cursorPosition: 7 },
      },
      "lineBreak",
    ],
  ] as const)(
    "%s over a selection keeps the selection when no break can be inserted there",
    (_, block, selection, breakType) => {
      const initial: LetterEditorState = { ...letter(block), focus: { ...selection.start }, selection };

      const result = Actions.replaceSelectionWithBreak(initial, selection, breakType);

      expect(result).toBe(initial);
    },
  );
});

describe("typing with the focus on a variable", () => {
  it("inserts the text in a new literal after the variable", () => {
    const state = {
      ...letter(paragraph([literal("Dato: "), variable("1. mai")])),
      focus: { blockIndex: 0, contentIndex: 1 },
    };

    const result = Actions.insertText(state, "!");

    expect(projectLetter(result)).toEqual(["P: Dato: 1. mai!"]);
    expect(result.redigertBrev.blocks[0].content.map((content) => content.type)).toEqual([
      "LITERAL",
      "VARIABLE",
      "LITERAL",
    ]);
    expect(result.focus).toMatchObject({ blockIndex: 0, contentIndex: 2, cursorPosition: 1 });
  });

  it.each([
    ["after a clicked title variable", undefined, ["Hei ", "navn", "!"]],
    ["before a title variable with the caret at its start", 0, ["Hei !", "navn"]],
  ])("inserts the text %s", (_, cursorPosition, expected) => {
    const state = letter(paragraph([literal("Brødtekst")]));
    const withTitle: LetterEditorState = {
      ...state,
      redigertBrev: { ...state.redigertBrev, title: { text: [literal("Hei "), variable("navn")], deletedContent: [] } },
      focus: { blockIndex: TITLE_INDEX, contentIndex: 1, cursorPosition },
    };

    const result = Actions.insertText(withTitle, "!");

    expect(result.redigertBrev.title.text.map(text)).toEqual(expected);
  });

  it("inserts the text before a body variable with the caret at its start", () => {
    const state = {
      ...letter(paragraph([variable("1. mai")])),
      focus: { blockIndex: 0, contentIndex: 0, cursorPosition: 0 },
    };

    expect(projectLetter(Actions.insertText(state, "Dato: "))).toEqual(["P: Dato: 1. mai"]);
  });

  it.each([
    [
      "Enter",
      (state: LetterEditorState) => Actions.split(state, { blockIndex: 0, contentIndex: 1 }, 1),
      [["LITERAL", "VARIABLE", "LITERAL"], ["LITERAL"]],
    ],
    [
      "Shift+Enter",
      (state: LetterEditorState) => Actions.addNewLine(state, { blockIndex: 0, contentIndex: 1, cursorPosition: 1 }),
      [["LITERAL", "VARIABLE", "NEW_LINE", "LITERAL"]],
    ],
  ])("%s after a variable that ends a paragraph breaks the line after it", (_, act, expected) => {
    const result = act(letter(paragraph([literal("Dato: "), variable("1. mai")])));

    expect(result.redigertBrev.blocks.map((block) => block.content.map((content) => content.type))).toEqual(expected);
    expect(textContentAtIndex(result.redigertBrev, result.focus)).toMatchObject({ type: "LITERAL", id: null });
    expect(result.focus.cursorPosition).toBe(0);
  });

  it("Enter before a variable that starts a list item splits the item before it", () => {
    const index = { blockIndex: 0, contentIndex: 0, itemIndex: 0, itemContentIndex: 0 };
    const state = letter(
      paragraph([itemList({ items: [item({ content: [variable("100 kr"), literal(" i alt")] })] })]),
    );

    const result = Actions.split(state, index, 0);

    expect(projectLetter(result)).toEqual(["• ", "• 100 kr i alt"]);
  });

  it("inserts the text after a variable in a table cell", () => {
    const index = { blockIndex: 0, contentIndex: 0, rowIndex: 0, cellIndex: 0 };
    const state = {
      ...letter(paragraph([table([cell(literal("Beløp"))], [row(cell(literal("Kr "), variable("100")))])])),
      focus: { ...index, cellContentIndex: 1, cursorPosition: 1 },
    };

    const result = Actions.insertText(state, "!");

    expect(projectLetter(result)).toEqual(["TABLE", "  th: Beløp", "  tr: Kr 100!"]);
    expect(result.focus).toEqual({ ...index, cellContentIndex: 2, cursorPosition: 1 });
  });
});

describe("selection after an action", () => {
  it("is cleared when the action changes the letter but not the selection", () => {
    const state: LetterEditorState = {
      ...letter(paragraph([literal("Tekst")])),
      selection: {
        start: { blockIndex: 0, contentIndex: 0, cursorPosition: 0 },
        end: { blockIndex: 0, contentIndex: 0, cursorPosition: 2 },
      },
    };

    const result = Actions.updateContentText(state, { blockIndex: 0, contentIndex: 0 }, "Tekst!", 6);

    expect(result.selection).toBeUndefined();
  });

  it.each([
    ["typing over it", (state: LetterEditorState) => Actions.replaceSelectionWithText(state, state.selection!, "X")],
    ["deleting it", (state: LetterEditorState) => Actions.deleteSelection(state, state.selection!)],
    [
      "Enter over it",
      (state: LetterEditorState) => Actions.replaceSelectionWithBreak(state, state.selection!, "paragraph"),
    ],
  ])("is restored by undo after %s, and cleared again by redo", (_, act) => {
    const selection = {
      start: { blockIndex: 0, contentIndex: 0, cursorPosition: 5 },
      end: { blockIndex: 0, contentIndex: 0, cursorPosition: 11 },
    };
    const state: LetterEditorState = { ...letter(paragraph([literal("Noen stoler knirker")])), selection };

    const result = act(state);
    const entry = result.history.entries.at(-1)!;
    if (entry.type !== "PATCH") throw new Error("Expected a patch entry");
    const undone = applyPatches(result, entry.inversePatches);

    expect(result.selection).toBeUndefined();
    expect(undone.redigertBrev).toEqual(state.redigertBrev);
    expect(undone.selection).toEqual(selection);
    expect(applyPatches(undone, entry.patches).selection).toBeUndefined();
  });
});
