import { fireEvent, render } from "@testing-library/react";
import { useState } from "react";
import { describe, expect, test } from "vitest";

import { blockKeys } from "~/Brevredigering/LetterEditor/actions/common";
import { LetterEditor } from "~/Brevredigering/LetterEditor/LetterEditor";
import { type LetterEditorState, type SelectionIndex } from "~/Brevredigering/LetterEditor/model/state";
import { RedigeringsflateProvider } from "~/Brevredigering/LetterEditor/RedigeringsflateContext";
import { TITLE_INDEX } from "~/types/brevbakerTypes";
import { letter, literal, paragraph } from "~test/support/letterEditorTestUtils";

function StatefulLetterEditor({
  initialSelection,
  stateRef,
}: {
  initialSelection?: SelectionIndex;
  stateRef: { current: LetterEditorState };
}) {
  const [editorState, setEditorState] = useState<LetterEditorState>(() => {
    const base = letter(
      paragraph([literal({ text: "Første avsnitt" })]),
      paragraph([literal({ text: "Siste avsnitt" })]),
    );
    return {
      ...base,
      focus: initialSelection
        ? { ...initialSelection.end }
        : { blockIndex: TITLE_INDEX, contentIndex: 0, cursorPosition: 0 },
      selection: initialSelection,
    };
  });
  stateRef.current = editorState;

  return (
    <RedigeringsflateProvider redigeringsflate="saksbehandler-redigering">
      <LetterEditor
        editorState={editorState}
        error={false}
        freeze={false}
        setEditorState={setEditorState}
        showDebug={false}
      />
    </RedigeringsflateProvider>
  );
}

describe("LetterEditor blank-space click vs cross-sibling drag", () => {
  test("preserves selection when pointerdown starts inside EditableSurface and click lands on .editor (e.g. releasing in signature or user info)", () => {
    const initialSelection: SelectionIndex = {
      start: { blockIndex: TITLE_INDEX, contentIndex: 0, cursorPosition: 0 },
      end: { blockIndex: 1, contentIndex: 0, cursorPosition: 13 },
    };
    const stateRef = { current: {} as LetterEditorState };
    const { container, getByText } = render(
      <StatefulLetterEditor initialSelection={initialSelection} stateRef={stateRef} />,
    );

    const editorBox = container.querySelector<HTMLElement>(".editor")!;
    const firstParagraph = getByText("Første avsnitt");

    fireEvent.pointerDown(firstParagraph, { button: 0 });
    fireEvent.click(editorBox);

    expect(stateRef.current.selection).toEqual(initialSelection);
  });

  test("moves caret to the end of the last literal when clicking directly on .editor blank space", () => {
    const initialSelection: SelectionIndex = {
      start: { blockIndex: 0, contentIndex: 0, cursorPosition: 0 },
      end: { blockIndex: 0, contentIndex: 0, cursorPosition: 6 },
    };
    const stateRef = { current: {} as LetterEditorState };
    const { container } = render(<StatefulLetterEditor initialSelection={initialSelection} stateRef={stateRef} />);

    const editorBox = container.querySelector<HTMLElement>(".editor")!;

    fireEvent.pointerDown(editorBox, { button: 0 });
    fireEvent.click(editorBox);

    expect(stateRef.current.selection).toBeUndefined();
    expect(stateRef.current.focus).toEqual({
      blockIndex: 1,
      contentIndex: 0,
      cursorPosition: "Siste avsnitt".length,
    });
  });
});

describe("blockKeys", () => {
  test("keeps a block's key when blocks are added or removed before it, and stays unique for repeated or missing ids", () => {
    const keys = blockKeys([{ id: 1 }, { id: 2 }, { id: 3 }]);
    const withNewBlocks = blockKeys([{ id: 1 }, { id: null }, { id: null }, { id: 2 }, { id: 3 }]);
    const withRepeatedIds = blockKeys([{ id: 1 }, { id: 2 }, { id: 2 }, { id: null }, { id: 2 }, { id: null }]);

    expect(withNewBlocks.filter((key) => keys.includes(key))).toEqual(keys);
    expect(blockKeys([{ id: 2 }, { id: 3 }])).toEqual(keys.slice(1));
    expect(new Set(withNewBlocks).size).toBe(withNewBlocks.length);
    expect(new Set(withRepeatedIds).size).toBe(withRepeatedIds.length);
  });
});
