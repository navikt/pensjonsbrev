import { act, render } from "@testing-library/react";
import { useState } from "react";
import { describe, expect, test, vi } from "vitest";

import { EditableText } from "~/Brevredigering/LetterEditor/components/ContentGroup";
import { EditableSurface } from "~/Brevredigering/LetterEditor/components/EditableSurface";
import { EditorStateContext } from "~/Brevredigering/LetterEditor/LetterEditor";
import { type CallbackReceiver } from "~/Brevredigering/LetterEditor/lib/actions";
import { type LetterEditorState } from "~/Brevredigering/LetterEditor/model/state";
import { type LiteralValue } from "~/types/brevbakerTypes";
import { letter, literal, paragraph } from "~test/support/letterEditorTestUtils";

const literalIndex = { blockIndex: 0, contentIndex: 0 };

function StatefulSurface({
  onUpdate,
  stateRef,
  freeze = false,
  setStateRef,
}: {
  onUpdate: CallbackReceiver<LetterEditorState>;
  stateRef: { current: LetterEditorState };
  freeze?: boolean;
  setStateRef?: { current: CallbackReceiver<LetterEditorState> | undefined };
}) {
  const [editorState, setEditorState] = useState<LetterEditorState>(() => ({
    ...letter(paragraph([literal({ text: "Test tekst" })])),
    focus: { ...literalIndex, cursorPosition: undefined },
  }));
  stateRef.current = editorState;
  const wrapped: CallbackReceiver<LetterEditorState> = (updater) => {
    onUpdate(updater);
    setEditorState((prev) => updater(prev));
  };
  if (setStateRef) setStateRef.current = wrapped;
  const content = editorState.redigertBrev.blocks[0].content[0] as LiteralValue;

  return (
    <EditorStateContext.Provider
      value={{
        freeze,
        error: false,
        editorState,
        setEditorState: wrapped,
        undo: vi.fn(),
        redo: vi.fn(),
      }}
    >
      <button type="button">Tekstvalg</button>
      <div data-letter-editor>
        <EditableSurface data-testid="surface">
          <EditableText content={content} literalIndex={literalIndex} />
        </EditableSurface>
      </div>
    </EditorStateContext.Provider>
  );
}

const selectText = (surface: HTMLElement, node: HTMLElement, start: number, end: number, collapsed = false) => {
  surface.focus();
  const textNode = node.firstChild as Text;
  const range = document.createRange();
  range.setStart(textNode, start);
  range.setEnd(textNode, end);

  const selection = globalThis.getSelection();
  selection?.removeAllRanges();
  selection?.addRange(range);

  if (collapsed) {
    selection?.collapseToStart();
  }
  document.dispatchEvent(new Event("selectionchange"));
};

describe("EditableSurface - selectionchange syncs DOM selection to model", () => {
  test("maps non-collapsed mouse selection into editorState.selection without collapsing DOM range", () => {
    const spy = vi.fn();
    const stateRef = { current: {} as LetterEditorState };
    const { getByText, getByTestId } = render(
      <StatefulSurface onUpdate={spy as unknown as CallbackReceiver<LetterEditorState>} stateRef={stateRef} />,
    );
    const surface = getByTestId("surface");
    const span = getByText("Test tekst");

    act(() => {
      selectText(surface, span, 0, 4);
    });

    const selection = globalThis.getSelection();
    expect(selection?.isCollapsed).toBe(false);
    expect(selection?.getRangeAt(0).startOffset).toBe(0);
    expect(selection?.getRangeAt(0).endOffset).toBe(4);
    expect(stateRef.current.selection).toEqual({
      start: { ...literalIndex, cursorPosition: 0 },
      end: { ...literalIndex, cursorPosition: 4 },
    });
  });

  test("maps collapsed caret into editorState.focus and clears editorState.selection", () => {
    const spy = vi.fn();
    const stateRef = { current: {} as LetterEditorState };
    const { getByText, getByTestId } = render(
      <StatefulSurface onUpdate={spy as unknown as CallbackReceiver<LetterEditorState>} stateRef={stateRef} />,
    );
    const surface = getByTestId("surface");
    const span = getByText("Test tekst");

    act(() => {
      selectText(surface, span, 4, 4, true);
    });

    const selection = globalThis.getSelection();
    expect(selection?.isCollapsed).toBe(true);
    expect(selection?.getRangeAt(0).startOffset).toBe(4);
    expect(stateRef.current.focus).toEqual({ ...literalIndex, cursorPosition: 4 });
    expect(stateRef.current.selection).toBeUndefined();
  });

  test("keeps the caret position in the model when focus leaves the letter", () => {
    const stateRef = { current: {} as LetterEditorState };
    const { getByText, getByTestId, getByRole } = render(<StatefulSurface onUpdate={vi.fn()} stateRef={stateRef} />);

    act(() => {
      selectText(getByTestId("surface"), getByText("Test tekst"), 4, 4, true);
    });
    act(() => {
      getByRole("button", { name: "Tekstvalg" }).focus();
      document.dispatchEvent(new Event("selectionchange"));
    });

    expect(stateRef.current.focus).toEqual({ ...literalIndex, cursorPosition: 4 });
  });
});

describe("EditableSurface - keeps focus on controls outside the letter", () => {
  test("does not take focus from a side-panel control when the caret changes or editing is enabled again", () => {
    const stateRef = { current: {} as LetterEditorState };
    const setStateRef: { current: CallbackReceiver<LetterEditorState> | undefined } = { current: undefined };
    const { getByRole, rerender } = render(
      <StatefulSurface onUpdate={vi.fn()} setStateRef={setStateRef} stateRef={stateRef} />,
    );
    const tekstvalg = getByRole("button", { name: "Tekstvalg" });
    act(() => tekstvalg.focus());

    rerender(<StatefulSurface freeze onUpdate={vi.fn()} setStateRef={setStateRef} stateRef={stateRef} />);
    act(() => setStateRef.current?.((state) => ({ ...state, focus: { ...literalIndex, cursorPosition: 2 } })));
    rerender(<StatefulSurface onUpdate={vi.fn()} setStateRef={setStateRef} stateRef={stateRef} />);

    expect(document.activeElement).toBe(tekstvalg);
  });
});
