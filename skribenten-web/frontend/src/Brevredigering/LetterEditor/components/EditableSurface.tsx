import type React from "react";
import { useEffect, useLayoutEffect, useRef } from "react";
import { flushSync } from "react-dom";

import Actions from "~/Brevredigering/LetterEditor/actions";
import {
  cleanseText,
  isBlockContentIndex,
  isItemContentIndex,
  isTable,
  isUneditedFritekst,
  textContentAtIndex,
  text as textOf,
} from "~/Brevredigering/LetterEditor/actions/common";
import { updateFocus, updateSelection } from "~/Brevredigering/LetterEditor/actions/cursorPosition";
import { variableNextToCaret } from "~/Brevredigering/LetterEditor/actions/deleteVariable";
import { MergeTarget } from "~/Brevredigering/LetterEditor/actions/merge";
import { logPastedClipboard } from "~/Brevredigering/LetterEditor/actions/paste";
import { useAttestantDiff } from "~/Brevredigering/LetterEditor/diff/AttestantDiffContext";
import { getEditableCharacterOffset, renderPlainText } from "~/Brevredigering/LetterEditor/diff/DiffSegments";
import { useEditor } from "~/Brevredigering/LetterEditor/LetterEditor";
import { applyAction } from "~/Brevredigering/LetterEditor/lib/actions";
import { tabEntryFocus as findTabEntryFocus } from "~/Brevredigering/LetterEditor/model/remapFocus";
import { type Focus, type LiteralIndex, type SelectionIndex } from "~/Brevredigering/LetterEditor/model/state";
import { isTableCellIndex, ZERO_WIDTH_SPACE } from "~/Brevredigering/LetterEditor/model/utils";
import {
  applyModelSelectionToDom,
  closestEditableLiteralEl,
  type DomSelectionSnapshot,
  ensureAdjacentLineVisible,
  findIndexElementInRoot,
  focusEditingHost,
  getCaretRect,
  getCleanOffsetInLiteral,
  getCleanTextLength,
  gotoCoordinates,
  isEditableLiteralEl,
  isProgrammaticFocus,
  matchesDomSelectionSnapshot,
  parseLiteralIndex,
  resolveDomSelectionToModel,
  revealCaretInScrollContainer,
  snapshotDomSelection,
  staticRangeToModelSelection,
} from "~/Brevredigering/LetterEditor/services/caretUtils";
import { writeSemanticClipboard } from "~/Brevredigering/LetterEditor/services/semanticCopy";
import {
  addRow,
  adjacentTableEntryFocus,
  determineTableCellDeleteAction,
  exitTable,
  getTableArrowNavigationFocus,
  isAtLastTableCell,
  nextTableFocus,
} from "~/Brevredigering/LetterEditor/services/tableCaretUtils";
import { isMac } from "~/Brevredigering/LetterEditor/utils";
import { type EditedDocument, FontType, type LiteralValue, TITLE_INDEX } from "~/types/brevbakerTypes";
import { trackEvent } from "~/utils/innblikk";
import { getPasteMetadata, hasPasteContent } from "~/utils/pasteTracking";

const isTextMutatingKey = (event: React.KeyboardEvent<HTMLElement>): boolean =>
  !event.ctrlKey &&
  !event.altKey &&
  !event.metaKey &&
  (event.key.length === 1 || event.key === "Backspace" || event.key === "Delete" || event.key === "Enter");

function getLiteralFromState(doc: EditedDocument, index: LiteralIndex): LiteralValue | undefined {
  if (index.blockIndex === TITLE_INDEX) {
    const node = doc.title.text[index.contentIndex];
    return node?.type === "LITERAL" ? node : undefined;
  }
  const block = doc.blocks[index.blockIndex];
  const content = block?.content[index.contentIndex];
  if (!content) return undefined;
  if (isTableCellIndex(index) && isTable(content)) {
    const cell =
      index.rowIndex === -1
        ? content.header.colSpec[index.cellIndex]?.headerContent
        : content.rows[index.rowIndex]?.cells[index.cellIndex];
    const node = cell?.text[index.cellContentIndex];
    return node?.type === "LITERAL" ? node : undefined;
  }
  if (isItemContentIndex(index) && content.type === "ITEM_LIST") {
    const node = content.items[index.itemIndex]?.content[index.itemContentIndex];
    return node?.type === "LITERAL" ? node : undefined;
  }
  return content.type === "LITERAL" ? content : undefined;
}

function getLogicalLiteralText(literal: LiteralValue): string {
  const raw = textOf(literal);
  return raw === "" || raw === ZERO_WIDTH_SPACE ? "" : raw;
}

function stripFocusMeta(focus: Focus): LiteralIndex {
  const { cursorPosition: _c, selectAll: _s, ...literalIndex } = focus;
  return literalIndex;
}

function isSameLiteral(a: LiteralIndex, b: LiteralIndex): boolean {
  if (isTableCellIndex(a) && isTableCellIndex(b)) {
    return (
      a.blockIndex === b.blockIndex &&
      a.contentIndex === b.contentIndex &&
      a.rowIndex === b.rowIndex &&
      a.cellIndex === b.cellIndex &&
      a.cellContentIndex === b.cellContentIndex
    );
  }
  if (isItemContentIndex(a) && isItemContentIndex(b)) {
    return (
      a.blockIndex === b.blockIndex &&
      a.contentIndex === b.contentIndex &&
      a.itemIndex === b.itemIndex &&
      a.itemContentIndex === b.itemContentIndex
    );
  }
  if (isBlockContentIndex(a) && isBlockContentIndex(b)) {
    return a.blockIndex === b.blockIndex && a.contentIndex === b.contentIndex;
  }
  return false;
}

function isSameSelection(a: SelectionIndex | undefined, b: SelectionIndex | undefined): boolean {
  if (a === b) return true;
  if (!a || !b) return false;
  return (
    isSameLiteral(a.start, b.start) &&
    a.start.cursorPosition === b.start.cursorPosition &&
    isSameLiteral(a.end, b.end) &&
    a.end.cursorPosition === b.end.cursorPosition
  );
}

/** Whether the DOM selection already shows the model's caret or selection, though maybe at other DOM points. */
function isInTextNodes(selection: Selection | null): boolean {
  return selection?.anchorNode?.nodeType === Node.TEXT_NODE && selection.focusNode?.nodeType === Node.TEXT_NODE;
}

function domSelectionMatchesModel(root: HTMLElement, focus: Focus, selection: SelectionIndex | undefined): boolean {
  const mapped = resolveDomSelectionToModel(root);
  if (!mapped) return false;
  if (selection) return isSameSelection(selection, mapped.selection);
  return (
    !mapped.selection && isSameLiteral(focus, mapped.focus) && focus.cursorPosition === mapped.focus.cursorPosition
  );
}

const graphemes = new Intl.Segmenter(undefined, { granularity: "grapheme" });

/** The start of the user-perceived character before `offset`, so a flag or emoji with skin tone is one character. */
function prevGraphemeOffset(str: string, offset: number): number {
  let start = 0;
  for (const { index } of graphemes.segment(str)) {
    if (index >= offset) break;
    start = index;
  }
  return start;
}

/** The end of the user-perceived character at `offset`. */
function nextGraphemeOffset(str: string, offset: number): number {
  for (const { index, segment } of graphemes.segment(str)) {
    if (index + segment.length > offset) return index + segment.length;
  }
  return str.length;
}

function wordBoundaryBackward(str: string, offset: number): number {
  let i = Math.min(offset, str.length);
  while (i > 0 && /\s/.test(str[i - 1])) i--;
  while (i > 0 && !/\s/.test(str[i - 1])) i--;
  return i;
}

function wordBoundaryForward(str: string, offset: number): number {
  let i = Math.max(0, offset);
  while (i < str.length && /\s/.test(str[i])) i++;
  while (i < str.length && !/\s/.test(str[i])) i++;
  return i;
}

export type EditableSurfaceProps = {
  surfaceRef?: React.Ref<HTMLDivElement>;
} & React.ComponentPropsWithoutRef<"div">;

export function EditableSurface({
  surfaceRef,
  onKeyDown: externalOnKeyDown,
  onFocus: externalOnFocus,
  onBlur: externalOnBlur,
  children,
  tabIndex,
  ...rest
}: EditableSurfaceProps) {
  const hostRef = useRef<HTMLDivElement | null>(null);
  const lastAppliedDomSelectionRef = useRef<DomSelectionSnapshot | null>(null);
  const hasCompletedInitialLayoutRef = useRef(false);
  const pointerDownInsideRef = useRef(false);
  // Whether the editor got its focus from code rather than from the user's mouse or keyboard.
  const focusedByScriptRef = useRef(false);
  // A primary-button press, which may become a drag selection.
  const dragPointerDownRef = useRef(false);
  const clickedVariableRef = useRef(false);
  const contextClickOverSelectionRef = useRef(false);
  const pasteViaKeyboardRef = useRef(false);
  const pasteViaContextMenuRef = useRef(false);
  const fritekstMouseDownRef = useRef<{ element: HTMLElement; wasInside: boolean } | null>(null);
  const shiftKeyDownRef = useRef(false);
  const lastKeyWasTabRef = useRef(false);
  const lastKeyWasArrowRef = useRef(false);
  // While the browser composes (dead key or IME), its caret counts text the model doesn't have yet, so it isn't synced.
  const isComposingRef = useRef(false);
  const compositionDeletedSelectionRef = useRef(false);
  const nativeInsertionRef = useRef<{
    literalEl: HTMLElement;
    literalIndex: LiteralIndex;
    text: string;
    cursorPosition: number;
  } | null>(null);

  const { freeze, editorState, setEditorState, undo, redo, restoreFocusFromOutside, tabEntryFocus } = useEditor();
  // Whether the user has placed the caret (by pointer or keyboard), so Tab back into the letter returns there.
  const caretPlacedByUserRef = useRef(false);
  const { diffHash, disableDiffMode } = useAttestantDiff();
  const prevFocusRef = useRef<Focus>(editorState.focus);
  const prevSelectionRef = useRef<SelectionIndex | undefined>(editorState.selection);
  const prevHistoryRef = useRef(editorState.history);
  // A focus set while frozen (e.g. after a tekstvalg toggle inserts text) is applied once editing is enabled again.
  const focusChangedWhileFrozenRef = useRef(false);
  const editorStateRef = useRef(editorState);
  editorStateRef.current = editorState;
  const freezeRef = useRef(freeze);
  freezeRef.current = freeze;

  const setRefs = (el: HTMLDivElement | null) => {
    hostRef.current = el;
    if (typeof surfaceRef === "function") {
      surfaceRef(el);
    } else if (surfaceRef && "current" in surfaceRef) {
      (surfaceRef as React.MutableRefObject<HTMLDivElement | null>).current = el;
    }
  };

  const fullRangeForLiteral = (literalIndex: LiteralIndex, length: number): SelectionIndex => ({
    start: { ...literalIndex, cursorPosition: 0 },
    end: { ...literalIndex, cursorPosition: length },
  });

  useLayoutEffect(() => {
    const root = hostRef.current;
    if (!root) return;

    const isInitialRender = !hasCompletedInitialLayoutRef.current;
    hasCompletedInitialLayoutRef.current = true;

    const focusOrSelectionChanged =
      editorState.focus !== prevFocusRef.current || editorState.selection !== prevSelectionRef.current;
    prevFocusRef.current = editorState.focus;
    prevSelectionRef.current = editorState.selection;
    // Undo and redo move the history pointer over the same entries; a new edit adds an entry.
    const isUndoOrRedo =
      editorState.history.entries === prevHistoryRef.current.entries &&
      editorState.history.entryPointer !== prevHistoryRef.current.entryPointer;
    prevHistoryRef.current = editorState.history;
    const applyFocusSetWhileFrozen = !freeze && focusChangedWhileFrozenRef.current;
    focusChangedWhileFrozenRef.current = freeze && (focusChangedWhileFrozenRef.current || focusOrSelectionChanged);

    // A caret change, e.g. from a tekstvalg response, must not take focus from a control outside the letter editor,
    // unless that control asked for it (a tekstvalg clicked with the mouse).
    const activeElement = document.activeElement;
    const letterEditor = root.closest("[data-letter-editor]");
    const focusIsOutsideEditor =
      !!activeElement &&
      activeElement !== document.body &&
      !!letterEditor &&
      !letterEditor.contains(activeElement) &&
      !restoreFocusFromOutside?.current;

    if (!freeze && focusIsOutsideEditor) {
      focusChangedWhileFrozenRef.current = false;
    } else if (!freeze) {
      const { focus, selection, redigertBrev } = editorState;
      const ownerTarget = selection ? selection.start : focus;
      const targetEl = findIndexElementInRoot(root, ownerTarget);

      if (targetEl) {
        if (!selection && focus.selectAll) {
          const literal = getLiteralFromState(redigertBrev, focus);
          if (literal && isUneditedFritekst(literal)) {
            const len = getLogicalLiteralText(literal).length;
            const idx = stripFocusMeta(focus);
            const fullSel = fullRangeForLiteral(idx, len);
            const nextFocus: Focus = { ...idx, cursorPosition: len };
            lastAppliedDomSelectionRef.current = applyModelSelectionToDom(root, nextFocus, fullSel, true);
            applyAction(updateSelection, setEditorState, fullSel, nextFocus);
            return;
          }
        }

        const hostHasFocus = document.activeElement === root;
        if (isInitialRender && !selection && focus.cursorPosition === undefined) {
          // The letter is focused by the user, not on load: Chrome only spellchecks edits made through the model once
          // the editor root has been focused by mouse or keyboard.
          lastAppliedDomSelectionRef.current = snapshotDomSelection(globalThis.getSelection());
        } else if (
          hostHasFocus &&
          !applyFocusSetWhileFrozen &&
          (dragPointerDownRef.current || isInTextNodes(globalThis.getSelection())) &&
          domSelectionMatchesModel(root, focus, selection)
        ) {
          // Rewriting an equivalent selection, e.g. in an empty table cell, would reset the anchor of a mouse drag.
          // A caret left at an element boundary, e.g. after its text node was removed, isn't drawn, so it is rewritten.
          lastAppliedDomSelectionRef.current = snapshotDomSelection(globalThis.getSelection());
        } else if (isInitialRender || hostHasFocus || focusOrSelectionChanged || applyFocusSetWhileFrozen) {
          lastAppliedDomSelectionRef.current = applyModelSelectionToDom(root, focus, selection, true);
          // A caret moved by a tekstvalg (e.g. to the end of inserted text) is shown, since it may be off-screen. Until the
          // user's next key or click, every caret change comes from the tekstvalg the user clicked.
          if (applyFocusSetWhileFrozen || restoreFocusFromOutside?.current) revealCaretInScrollContainer(root);
        }
        // Undo and redo can change text anywhere in the letter, so the caret they restore is scrolled into view.
        if (isUndoOrRedo) revealCaretInScrollContainer(root);
      }
    }
  });

  useEffect(() => {
    const onDocKeyDown = (event: KeyboardEvent) => {
      lastKeyWasTabRef.current = event.key === "Tab";
      lastKeyWasArrowRef.current = event.key.startsWith("Arrow") && !event.shiftKey;
      shiftKeyDownRef.current = event.shiftKey || event.key === "Shift";
    };
    const onDocPointerDown = () => {
      lastKeyWasTabRef.current = false;
      lastKeyWasArrowRef.current = false;
    };
    const clearPointer = () => {
      pointerDownInsideRef.current = false;
      if (!dragPointerDownRef.current) return;
      dragPointerDownRef.current = false;
      // A click or drag that ends inside an empty literal can leave a range around its placeholder; show it as a caret.
      const root = hostRef.current;
      const domSelection = globalThis.getSelection();
      if (!root || freezeRef.current || document.activeElement !== root || !domSelection || domSelection.isCollapsed) {
        return;
      }
      const mapped = resolveDomSelectionToModel(root);
      if (mapped && !mapped.selection) {
        lastAppliedDomSelectionRef.current = applyModelSelectionToDom(root, mapped.focus, undefined, false);
      }
    };
    const onSelectionChange = () => {
      const root = hostRef.current;
      if (
        !root ||
        freezeRef.current ||
        isComposingRef.current ||
        document.activeElement !== root ||
        isProgrammaticFocus() ||
        clickedVariableRef.current
      ) {
        return;
      }

      const domSelection = globalThis.getSelection();
      if (!domSelection || domSelection.rangeCount === 0) return;
      if (matchesDomSelectionSnapshot(domSelection, lastAppliedDomSelectionRef.current)) {
        return;
      }

      const range = domSelection.getRangeAt(0);
      if (!root.contains(range.startContainer) || !root.contains(range.endContainer)) return;

      const mapped = resolveDomSelectionToModel(root);
      if (!mapped) return;

      const cur = editorStateRef.current;
      if (mapped.selection) {
        if (isSameSelection(cur.selection, mapped.selection) && isSameLiteral(cur.focus, mapped.focus)) {
          lastAppliedDomSelectionRef.current = snapshotDomSelection(domSelection);
          return;
        }
        applyAction(updateSelection, setEditorState, mapped.selection, mapped.focus);
      } else {
        // Collapsing during a mouse drag would move the drag's anchor to the caret.
        if (!domSelection.isCollapsed && !dragPointerDownRef.current) {
          lastAppliedDomSelectionRef.current = applyModelSelectionToDom(root, mapped.focus, undefined, false);
        }
        if (lastKeyWasArrowRef.current && !isSameLiteral(cur.focus, mapped.focus)) {
          const literal = getLiteralFromState(cur.redigertBrev, mapped.focus);
          if (literal && isUneditedFritekst(literal)) {
            lastKeyWasArrowRef.current = false;
            applyAction(updateFocus, setEditorState, { ...mapped.focus, selectAll: true });
            return;
          }
        }
        if (
          cur.selection === undefined &&
          isSameLiteral(cur.focus, mapped.focus) &&
          cur.focus.cursorPosition === mapped.focus.cursorPosition
        ) {
          lastAppliedDomSelectionRef.current = snapshotDomSelection(domSelection);
          return;
        }
        applyAction(updateFocus, setEditorState, mapped.focus);
      }
    };

    document.addEventListener("keydown", onDocKeyDown, true);
    document.addEventListener("pointerdown", onDocPointerDown, true);
    document.addEventListener("pointerup", clearPointer, true);
    document.addEventListener("pointercancel", clearPointer, true);
    document.addEventListener("selectionchange", onSelectionChange);
    return () => {
      document.removeEventListener("keydown", onDocKeyDown, true);
      document.removeEventListener("pointerdown", onDocPointerDown, true);
      document.removeEventListener("pointerup", clearPointer, true);
      document.removeEventListener("pointercancel", clearPointer, true);
      document.removeEventListener("selectionchange", onSelectionChange);
    };
  }, [setEditorState]);

  const getEffectiveModelSelection = (): {
    focus: Focus & { cursorPosition: number };
    selection: SelectionIndex | undefined;
  } | null => {
    const root = hostRef.current;
    const state = editorStateRef.current;
    if (!root) return null;

    const domSelection = globalThis.getSelection();
    if (
      domSelection &&
      domSelection.rangeCount > 0 &&
      !matchesDomSelectionSnapshot(domSelection, lastAppliedDomSelectionRef.current)
    ) {
      const range = domSelection.getRangeAt(0);
      if (root.contains(range.startContainer) && root.contains(range.endContainer)) {
        const mapped = resolveDomSelectionToModel(root);
        if (mapped) {
          return { focus: mapped.focus, selection: mapped.selection };
        }
      }
    }

    if (state.selection && findIndexElementInRoot(root, state.selection.start)) {
      return {
        focus: { ...state.selection.start },
        selection: state.selection,
      };
    }

    if (findIndexElementInRoot(root, state.focus)) {
      const literal = getLiteralFromState(state.redigertBrev, state.focus);
      const fallbackLen = literal ? getLogicalLiteralText(literal).length : 0;
      const cursorPosition = !literal
        ? // A variable has no text to clamp to: 0 is before it, any other position after it.
          Math.max(0, state.focus.cursorPosition ?? 1)
        : state.focus.cursorPosition === undefined || state.focus.cursorPosition < 0
          ? fallbackLen
          : Math.min(state.focus.cursorPosition, fallbackLen);
      return {
        focus: { ...stripFocusMeta(state.focus), cursorPosition },
        selection: undefined,
      };
    }

    return null;
  };

  const getActiveLiteralContext = (): {
    literalEl: HTMLElement;
    literalIndex: LiteralIndex;
    content: LiteralValue | undefined;
    hasDiffDecoration: boolean;
    cursorPosition: number;
    selection: SelectionIndex | undefined;
  } | null => {
    const root = hostRef.current;
    if (!root) return null;

    const effective = getEffectiveModelSelection();
    if (!effective) return null;

    const literalIndex = stripFocusMeta(effective.focus);
    const el = findIndexElementInRoot(root, literalIndex);
    if (!el || !isEditableLiteralEl(el)) return null;

    const content = getLiteralFromState(editorStateRef.current.redigertBrev, literalIndex);
    const hasDiffDecoration = hasDiffMarkup(el);
    return {
      literalEl: el,
      literalIndex,
      content,
      hasDiffDecoration,
      cursorPosition: effective.focus.cursorPosition,
      selection: effective.selection,
    };
  };

  const hasDiffMarkup = (literalEl: HTMLElement) =>
    literalEl.dataset.diffVersion !== undefined ||
    (diffHash !== undefined && literalEl.querySelector("[data-diff-deletion],[data-diff-insertion]") != null);

  /**
   * Attestant diff markup shows deleted text the model doesn't have, so an edit in it, or in a selection that covers
   * part of it, leaves diff mode instead of changing the letter. Returns where to put the caret then.
   */
  const diffMarkedEditTarget = (
    ctx: ReturnType<typeof getActiveLiteralContext>,
  ): { literalEl: HTMLElement; literalIndex?: LiteralIndex } | undefined => {
    if (ctx?.hasDiffDecoration) return ctx;
    const root = hostRef.current;
    const domSelection = globalThis.getSelection();
    if (!root || !domSelection || domSelection.rangeCount === 0 || domSelection.isCollapsed) return undefined;
    const range = domSelection.getRangeAt(0);
    const marked = [...root.querySelectorAll<HTMLElement>("[data-literal-index]")].find(
      (literalEl) => range.intersectsNode(literalEl) && hasDiffMarkup(literalEl),
    );
    if (!marked) return undefined;
    return ctx ?? { literalEl: marked, literalIndex: parseLiteralIndex(marked) };
  };

  const handleEditIntent = (literalEl?: HTMLElement, literalIndex?: LiteralIndex) => {
    const cursorPosition = literalEl ? getEditableCharacterOffset(literalEl) : 0;
    disableDiffMode();
    if (literalIndex) {
      applyAction(updateFocus, setEditorState, { ...literalIndex, cursorPosition });
    }
  };

  const selectFullLiteralInModel = (literalEl: HTMLElement) => {
    const idx = parseLiteralIndex(literalEl);
    if (!idx) return;
    const len = getCleanTextLength(literalEl);
    const fullSel = fullRangeForLiteral(idx, len);
    const nextFocus: Focus = { ...idx, cursorPosition: len };
    const root = hostRef.current;
    if (root) {
      lastAppliedDomSelectionRef.current = applyModelSelectionToDom(root, nextFocus, fullSel, true);
    }
    applyAction(updateSelection, setEditorState, fullSel, nextFocus);
  };

  const insertBreak = (caret: Focus & { cursorPosition: number }, lineBreak: boolean) => {
    if (lineBreak) {
      applyAction(Actions.addNewLine, setEditorState, caret);
    } else {
      applyAction(Actions.split, setEditorState, stripFocusMeta(caret), caret.cursorPosition);
    }
  };

  const handleBeforeInput = (nativeEvent: InputEvent) => {
    nativeInsertionRef.current = null;
    const inputType = nativeEvent.inputType ?? "";
    // Keyboard shortcuts and toolbar controls own history; never replay the browser's separate undo stack.
    if (inputType === "historyUndo" || inputType === "historyRedo") {
      nativeEvent.preventDefault();
      return;
    }

    const root = hostRef.current;
    if (!root || freezeRef.current) {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      return;
    }

    const ctx = getActiveLiteralContext();
    const diffTarget = diffMarkedEditTarget(ctx);
    if (diffTarget) {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      handleEditIntent(diffTarget.literalEl, diffTarget.literalIndex);
      return;
    }
    // A selection that starts on a variable has no literal context, but must still be replaced.
    const selection = ctx?.selection ?? getEffectiveModelSelection()?.selection;

    if (nativeEvent.isComposing || inputType === "insertCompositionText") {
      return;
    }

    if (inputType.startsWith("format")) {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      if (inputType === "formatBold") {
        applyAction(Actions.switchFontType, setEditorState, FontType.BOLD);
      } else if (inputType === "formatItalic") {
        applyAction(Actions.switchFontType, setEditorState, FontType.ITALIC);
      }
      return;
    }
    if (inputType === "insertFromDrop" || inputType === "deleteByDrag") {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      return;
    }
    if (inputType === "insertParagraph" || inputType === "insertLineBreak") {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      if (selection) {
        const breakType = inputType === "insertLineBreak" ? "lineBreak" : "paragraph";
        applyAction(Actions.replaceSelectionWithBreak, setEditorState, selection, breakType);
        return;
      }
      // A caret after a variable that ends its line has no literal context, but the model focus is on the variable.
      const caret = ctx
        ? { ...ctx.literalIndex, cursorPosition: ctx.cursorPosition }
        : getEffectiveModelSelection()?.focus;
      if (caret) insertBreak(caret, inputType === "insertLineBreak");
      return;
    }
    if (inputType === "insertFromPaste") {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      if (nativeEvent.dataTransfer && selection) {
        applyAction(Actions.pasteReplacingSelection, setEditorState, selection, nativeEvent.dataTransfer);
      } else if (nativeEvent.dataTransfer && ctx) {
        applyAction(Actions.paste, setEditorState, ctx.literalIndex, ctx.cursorPosition, nativeEvent.dataTransfer);
      }
      return;
    }

    if (inputType === "insertReplacementText") {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      const replacement = (nativeEvent.data ?? nativeEvent.dataTransfer?.getData("text/plain") ?? "").replaceAll(
        "\u00A0",
        " ",
      );

      const targetStaticRange = nativeEvent.getTargetRanges?.()[0];
      const targetModel = targetStaticRange ? staticRangeToModelSelection(root, targetStaticRange) : undefined;
      const effectiveSelection = targetModel?.selection ?? selection;
      const effectiveFocus =
        targetModel?.focus ?? (ctx ? { ...ctx.literalIndex, cursorPosition: ctx.cursorPosition } : undefined);

      if (effectiveSelection) {
        applyAction(Actions.replaceSelectionWithText, setEditorState, effectiveSelection, replacement);
      } else if (effectiveFocus) {
        const literal = getLiteralFromState(editorStateRef.current.redigertBrev, effectiveFocus);
        if (!literal) return;
        const curText = getLogicalLiteralText(literal);
        const pos = Math.min(Math.max(0, effectiveFocus.cursorPosition), curText.length);
        const nextText = curText.slice(0, pos) + replacement + curText.slice(pos);
        applyAction(
          Actions.updateContentText,
          setEditorState,
          stripFocusMeta(effectiveFocus),
          nextText,
          pos + replacement.length,
        );
      }
      return;
    }

    if (inputType === "insertText") {
      if (
        nativeEvent.isTrusted &&
        nativeEvent.cancelable &&
        !nativeEvent.defaultPrevented &&
        !isComposingRef.current &&
        !selection &&
        ctx?.content &&
        !ctx.literalEl.hasAttribute("data-empty") &&
        !ctx.literalEl.hasAttribute("data-fritekst") &&
        nativeEvent.data
      ) {
        const node = ctx.literalEl.firstChild;
        const ranges = nativeEvent.getTargetRanges?.() ?? [];
        const domSelection = globalThis.getSelection();
        const currentText = getLogicalLiteralText(ctx.content);
        const inserted = nativeEvent.data.replaceAll("\u00A0", " ");
        const text = currentText.slice(0, ctx.cursorPosition) + inserted + currentText.slice(ctx.cursorPosition);
        if (
          ctx.literalEl.childNodes.length === 1 &&
          node?.nodeType === Node.TEXT_NODE &&
          node.textContent === currentText &&
          ranges.length === 1 &&
          ranges[0].startContainer === node &&
          ranges[0].endContainer === node &&
          ranges[0].startOffset === ctx.cursorPosition &&
          ranges[0].endOffset === ctx.cursorPosition &&
          domSelection?.isCollapsed &&
          domSelection.focusNode === node &&
          domSelection.focusOffset === ctx.cursorPosition &&
          !text.includes(ZERO_WIDTH_SPACE) &&
          cleanseText(text) === text
        ) {
          // A real native edit activates Chrome's typing-time spellchecker; the matching render must be a no-op.
          nativeInsertionRef.current = {
            literalEl: ctx.literalEl,
            literalIndex: ctx.literalIndex,
            text,
            cursorPosition: ctx.cursorPosition + inserted.length,
          };
          return;
        }
      }
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      const inserted = (nativeEvent.data ?? "").replaceAll("\u00A0", " ");

      if (selection) {
        applyAction(Actions.replaceSelectionWithText, setEditorState, selection, inserted);
        return;
      }
      if (!ctx?.content) {
        // The focus is on a variable or line break (or not rendered as a literal), so insert at the model focus.
        applyAction(Actions.insertText, setEditorState, inserted);
        return;
      }

      const curText = getLogicalLiteralText(ctx.content);
      const pos = Math.min(Math.max(0, ctx.cursorPosition), curText.length);
      const nextText = curText.slice(0, pos) + inserted + curText.slice(pos);
      applyAction(Actions.updateContentText, setEditorState, ctx.literalIndex, nextText, pos + inserted.length);
      return;
    }

    if (inputType.startsWith("delete")) {
      if (nativeEvent.cancelable) nativeEvent.preventDefault();
      const effective = getEffectiveModelSelection();
      if (!effective) return;

      if (effective.selection) {
        applyAction(Actions.deleteSelection, setEditorState, effective.selection);
        return;
      }

      const isForward = inputType.includes("Forward");
      const variable = variableNextToCaret(
        editorStateRef.current.redigertBrev,
        effective.focus,
        isForward ? "forward" : "backward",
      );
      if (variable) {
        applyAction(Actions.deleteVariable, setEditorState, variable);
        return;
      }

      const literalIndex = stripFocusMeta(effective.focus);
      const literal = getLiteralFromState(editorStateRef.current.redigertBrev, literalIndex);
      if (!literal) return;

      const curText = getLogicalLiteralText(literal);
      const pos = Math.min(Math.max(0, effective.focus.cursorPosition), curText.length);

      const isGranularDelete =
        inputType.startsWith("deleteWord") ||
        inputType.startsWith("deleteSoftLine") ||
        inputType.startsWith("deleteHardLine") ||
        inputType === "deleteEntireSoftLine";

      // The range the browser would delete, e.g. a whole word, or a whole 🇳🇴 or 👍🏽 for a single Backspace.
      const targetStaticRange = nativeEvent.getTargetRanges?.()[0];
      const targetModel = targetStaticRange ? staticRangeToModelSelection(root, targetStaticRange) : undefined;
      const targetInLiteral =
        targetModel?.selection &&
        isSameLiteral(targetModel.selection.start, literalIndex) &&
        isSameLiteral(targetModel.selection.end, literalIndex)
          ? targetModel.selection
          : undefined;
      const deleteTargetRange = (range: SelectionIndex) => {
        const delStart = Math.min(range.start.cursorPosition, curText.length);
        const delEnd = Math.min(range.end.cursorPosition, curText.length);
        const nextText = curText.slice(0, delStart) + curText.slice(delEnd);
        applyAction(Actions.updateContentText, setEditorState, literalIndex, nextText, delStart);
      };

      if (isGranularDelete) {
        if (!isForward && pos === 0) {
          if (isTableCellStartBlocked(editorStateRef.current, literalIndex, pos)) return;
          applyAction(Actions.merge, setEditorState, literalIndex, MergeTarget.PREVIOUS);
          return;
        }
        if (isForward && pos >= curText.length) {
          applyAction(Actions.merge, setEditorState, literalIndex, MergeTarget.NEXT);
          return;
        }

        if (targetInLiteral) {
          deleteTargetRange(targetInLiteral);
          return;
        }

        if (inputType.startsWith("deleteWord")) {
          const delStart = isForward ? pos : wordBoundaryBackward(curText, pos);
          const delEnd = isForward ? wordBoundaryForward(curText, pos) : pos;
          const nextText = curText.slice(0, delStart) + curText.slice(delEnd);
          applyAction(Actions.updateContentText, setEditorState, literalIndex, nextText, delStart);
          return;
        }

        const delStart = isForward && inputType !== "deleteEntireSoftLine" ? pos : 0;
        const delEnd = !isForward && inputType !== "deleteEntireSoftLine" ? pos : curText.length;
        const nextText = curText.slice(0, delStart) + curText.slice(delEnd);
        applyAction(Actions.updateContentText, setEditorState, literalIndex, nextText, delStart);
        return;
      }

      if (isForward) {
        if (pos >= curText.length) {
          applyAction(Actions.merge, setEditorState, literalIndex, MergeTarget.NEXT);
        } else if (targetInLiteral) {
          deleteTargetRange(targetInLiteral);
        } else {
          const endPos = nextGraphemeOffset(curText, pos);
          const nextText = curText.slice(0, pos) + curText.slice(endPos);
          applyAction(Actions.updateContentText, setEditorState, literalIndex, nextText, pos);
        }
      } else {
        if (isTableCellStartBlocked(editorStateRef.current, literalIndex, pos)) {
          return;
        }
        if (pos === 0) {
          applyAction(Actions.merge, setEditorState, literalIndex, MergeTarget.PREVIOUS);
        } else if (targetInLiteral) {
          deleteTargetRange(targetInLiteral);
        } else {
          const startPos = prevGraphemeOffset(curText, pos);
          const nextText = curText.slice(0, startPos) + curText.slice(pos);
          applyAction(Actions.updateContentText, setEditorState, literalIndex, nextText, startPos);
        }
      }
    }
  };

  const handleInput = (event: InputEvent) => {
    const insertion = nativeInsertionRef.current;
    nativeInsertionRef.current = null;
    if (!insertion || event.inputType !== "insertText" || event.isComposing || isComposingRef.current) return;

    const { literalEl, literalIndex } = insertion;
    let text = (literalEl.textContent ?? "").replaceAll("\u00A0", " ");
    const root = hostRef.current;
    const mapped = root ? resolveDomSelectionToModel(root) : undefined;
    let cursorPosition =
      mapped && !mapped.selection && isSameLiteral(mapped.focus, literalIndex)
        ? mapped.focus.cursorPosition
        : insertion.cursorPosition;
    const node = literalEl.firstChild;
    if (text !== insertion.text || literalEl.childNodes.length !== 1 || node?.nodeType !== Node.TEXT_NODE) {
      // Only this literal was admitted. Normalize an unexpected local DOM shape to the captured edit intent.
      text = insertion.text;
      cursorPosition = insertion.cursorPosition;
      renderPlainText(literalEl, text);
    }
    // Commit before another input, selectionchange or save can observe browser text with a stale model.
    flushSync(() => applyAction(Actions.updateContentText, setEditorState, literalIndex, text, cursorPosition));
  };

  const beforeInputHandlerRef = useRef(handleBeforeInput);
  beforeInputHandlerRef.current = handleBeforeInput;
  const inputHandlerRef = useRef(handleInput);
  inputHandlerRef.current = handleInput;

  useLayoutEffect(() => {
    const root = hostRef.current;
    if (!root) return;
    const listener = (event: Event) => {
      beforeInputHandlerRef.current(event as InputEvent);
    };
    const inputListener = (event: Event) => inputHandlerRef.current(event as InputEvent);
    root.addEventListener("beforeinput", listener);
    root.addEventListener("input", inputListener);
    return () => {
      root.removeEventListener("beforeinput", listener);
      root.removeEventListener("input", inputListener);
    };
  }, []);

  /**
   * Dead keys (é, ü on a Norwegian keyboard) and IMEs also let the browser apply input to the DOM:
   * their beforeinput can't be cancelled. When the composition ends, the caret is in the literal the browser composed
   * into, so that literal's text is read back into the model.
   */
  const handleCompositionStart = () => {
    nativeInsertionRef.current = null;
    const root = hostRef.current;
    if (!root || freezeRef.current) return;

    const effective = getEffectiveModelSelection();
    if (effective?.selection) {
      // Otherwise the browser deletes the selection itself, which can remove whole literals. Delete it through the
      // model first, so the composition starts at a caret in a DOM that matches the model.
      const selection = effective.selection;
      flushSync(() => applyAction(Actions.deleteSelection, setEditorState, selection));
    }
    compositionDeletedSelectionRef.current = !!effective?.selection;
    isComposingRef.current = true;
  };

  const handleCompositionEnd = (event: React.CompositionEvent<HTMLElement>) => {
    isComposingRef.current = false;
    const deletedSelection = compositionDeletedSelectionRef.current;
    compositionDeletedSelectionRef.current = false;
    const root = hostRef.current;
    if (!root || freezeRef.current) return;
    if (deletedSelection && event.data === "") {
      // A cancelled composition commits nothing, so bring back the selection deleted when it started.
      undo();
      return;
    }

    const domSelection = globalThis.getSelection();
    const range = domSelection && domSelection.rangeCount > 0 ? domSelection.getRangeAt(0) : undefined;
    const literalEl = range ? closestEditableLiteralEl(range.startContainer) : null;
    const literalIndex = literalEl && root.contains(literalEl) ? parseLiteralIndex(literalEl) : undefined;
    if (!range || !literalEl || !literalIndex) return;

    if (literalEl.dataset.diffVersion !== undefined) {
      handleEditIntent(literalEl, literalIndex);
      return;
    }
    const literal = getLiteralFromState(editorStateRef.current.redigertBrev, literalIndex);
    const domText = (literalEl.textContent ?? "").replaceAll(ZERO_WIDTH_SPACE, "").replaceAll("\u00A0", " ");
    if (!literal || domText === getLogicalLiteralText(literal)) return;

    const cursorPosition = getCleanOffsetInLiteral(literalEl, range.startContainer, range.startOffset);
    // The browser may leave the text split over several text nodes; the caret code expects one.
    literalEl.textContent = domText || ZERO_WIDTH_SPACE;
    applyAction(Actions.updateContentText, setEditorState, literalIndex, domText, cursorPosition);
  };

  const handleEnter = (
    event: React.KeyboardEvent<HTMLElement>,
    literalIndex: LiteralIndex,
    cursorPosition: number,
    selection: SelectionIndex | undefined,
  ) => {
    event.preventDefault();
    if (selection) {
      applyAction(
        Actions.replaceSelectionWithBreak,
        setEditorState,
        selection,
        event.shiftKey ? "lineBreak" : "paragraph",
      );
      return;
    }
    if (event.shiftKey) {
      applyAction(Actions.addNewLine, setEditorState, {
        ...literalIndex,
        cursorPosition,
      });
    } else {
      applyAction(Actions.split, setEditorState, literalIndex, cursorPosition);
    }
  };

  const handleVerticalArrow = (
    event: React.KeyboardEvent<HTMLDivElement>,
    literalEl: HTMLElement,
    f: LiteralIndex,
    direction: "up" | "down",
  ) => {
    if (event.shiftKey || event.altKey || event.ctrlKey || event.metaKey) return;

    if (isTableCellIndex(f)) {
      const block = editorState.redigertBrev.blocks[f.blockIndex];
      const content = block?.content[f.contentIndex];

      if (isTable(content)) {
        const next = getTableArrowNavigationFocus(literalEl, f, content, direction);
        if (next === undefined) return;
        event.preventDefault();
        if (next === "exit") {
          setEditorState(exitTable(direction === "up" ? "backward" : "forward"));
        } else {
          applyAction(updateFocus, setEditorState, next);
        }
        return;
      }
    }

    if (isBlockContentIndex(f) && f.blockIndex !== TITLE_INDEX) {
      const tableEntry = adjacentTableEntryFocus(f, editorState.redigertBrev.blocks, direction);
      if (tableEntry) {
        const caretCoordinates = getCaretRect();
        if (!caretCoordinates) return;
        const elementRect = literalEl.getBoundingClientRect();
        const atEdge =
          direction === "up"
            ? caretCoordinates.top <= elementRect.top + 1
            : caretCoordinates.bottom >= elementRect.bottom - 1;
        if (!atEdge) return;

        event.preventDefault();
        applyAction(updateFocus, setEditorState, tableEntry);
        return;
      }
      ensureAdjacentLineVisible(literalEl, direction);
    }
  };

  const handleTab = (event: React.KeyboardEvent<HTMLElement>): boolean => {
    const { focus } = editorState;

    if (
      isTableCellIndex(focus) &&
      isTable(editorState.redigertBrev.blocks[focus.blockIndex]?.content[focus.contentIndex])
    ) {
      const direction = event.shiftKey ? "backward" : "forward";
      event.preventDefault();
      if (direction === "forward" && isAtLastTableCell(editorState)) {
        addRow(editorState, setEditorState, event as React.KeyboardEvent<HTMLSpanElement>);
        return true;
      }

      const next = nextTableFocus(editorState, direction);
      const didMove =
        isTableCellIndex(next) &&
        (next.rowIndex !== focus.rowIndex ||
          next.cellIndex !== focus.cellIndex ||
          next.cellContentIndex !== focus.cellContentIndex);

      if (didMove) {
        applyAction(updateFocus, setEditorState, next);
      } else {
        setEditorState(exitTable(direction));
      }
      return true;
    }

    const scope = hostRef.current?.closest<HTMLElement>(".editor") ?? hostRef.current;
    if (!scope) return false;

    const fritekstEls = [...scope.querySelectorAll<HTMLElement>("[data-fritekst]")];
    if (fritekstEls.length === 0) return false;

    const domSelection = globalThis.getSelection();
    const anchor: Node | null =
      findIndexElementInRoot(scope, focus) ??
      (domSelection && domSelection.rangeCount > 0 && scope.contains(domSelection.anchorNode)
        ? domSelection.anchorNode
        : null);

    let targetEl: HTMLElement | undefined;
    if (!anchor) {
      targetEl = event.shiftKey ? fritekstEls[fritekstEls.length - 1] : fritekstEls[0];
    } else if (event.shiftKey) {
      for (let i = fritekstEls.length - 1; i >= 0; i--) {
        const candidate = fritekstEls[i];
        if (
          !candidate.contains(anchor) &&
          anchor.compareDocumentPosition(candidate) & Node.DOCUMENT_POSITION_PRECEDING
        ) {
          targetEl = candidate;
          break;
        }
      }
    } else {
      for (const candidate of fritekstEls) {
        if (
          !candidate.contains(anchor) &&
          anchor.compareDocumentPosition(candidate) & Node.DOCUMENT_POSITION_FOLLOWING
        ) {
          targetEl = candidate;
          break;
        }
      }
    }

    if (!targetEl) return false;

    event.preventDefault();
    selectFullLiteralInModel(targetEl);
    // Unlike focusing an element, selecting text doesn't scroll, so the next fritekst could be off-screen.
    revealCaretInScrollContainer(targetEl);
    return true;
  };

  const handleOnPaste = (event: React.ClipboardEvent<HTMLElement>) => {
    event.preventDefault();
    const root = hostRef.current;
    if (!root || freeze) return;

    const diffTarget = diffMarkedEditTarget(getActiveLiteralContext());
    if (diffTarget) {
      handleEditIntent(diffTarget.literalEl, diffTarget.literalIndex);
      return;
    }

    logPastedClipboard(event.clipboardData);

    const limInnMetode = pasteViaKeyboardRef.current
      ? "tastatursnarvei"
      : pasteViaContextMenuRef.current
        ? "kontekstmeny"
        : "annet";
    pasteViaKeyboardRef.current = false;
    pasteViaContextMenuRef.current = false;

    const effective = getEffectiveModelSelection();
    if (!effective) return;
    // Undo restores the caret the model had before the paste, so it must be where the paste happens.
    flushPendingDomSelectionToModel();

    if (!effective.selection) {
      const literalIndex = stripFocusMeta(effective.focus);
      const offset = effective.focus.cursorPosition;

      const pastedText = event.clipboardData.getData("text/plain");
      const pasteLength = pastedText.length;
      if (hasPasteContent(event.clipboardData)) {
        const pasteMetadata = getPasteMetadata(event.clipboardData);
        trackEvent("tekst limt inn", {
          brevkode: editorState.info.brevkode,
          spraak: editorState.info.spraak,
          antallTegn: pasteLength,
          merEnn200: pasteLength > 200,
          limInnMetode,
          ...pasteMetadata,
        });
      }

      applyAction(Actions.paste, setEditorState, literalIndex, offset, event.clipboardData);
    } else {
      const pastedText = event.clipboardData.getData("text/plain");
      const pasteLength = pastedText.length;
      if (hasPasteContent(event.clipboardData)) {
        const pasteMetadata = getPasteMetadata(event.clipboardData);
        trackEvent("tekst erstattet", {
          brevkode: editorState.info.brevkode,
          spraak: editorState.info.spraak,
          antallTegn: pasteLength,
          merEnn200: pasteLength > 200,
          limInnMetode,
          ...pasteMetadata,
        });
      }

      applyAction(Actions.pasteReplacingSelection, setEditorState, effective.selection, event.clipboardData);
    }
  };

  const handleOnCut = (event: React.ClipboardEvent<HTMLElement>) => {
    const root = hostRef.current;
    if (!root || freeze) return;

    const diffTarget = diffMarkedEditTarget(getActiveLiteralContext());
    if (diffTarget) {
      event.preventDefault();
      handleEditIntent(diffTarget.literalEl, diffTarget.literalIndex);
      return;
    }

    const effective = getEffectiveModelSelection();
    if (!effective?.selection) return;

    writeSemanticClipboard(event, root);
    event.preventDefault();
    applyAction(Actions.deleteSelection, setEditorState, effective.selection);
  };

  const handleOnCopy = (event: React.ClipboardEvent<HTMLElement>) => {
    const root = hostRef.current;
    if (!root) return;
    if (writeSemanticClipboard(event, root)) event.preventDefault();
  };

  const flushPendingDomSelectionToModel = () => {
    const root = hostRef.current;
    if (!root || freezeRef.current || clickedVariableRef.current) return;
    const domSelection = globalThis.getSelection();
    if (!domSelection || domSelection.rangeCount === 0) return;
    if (matchesDomSelectionSnapshot(domSelection, lastAppliedDomSelectionRef.current)) return;

    const range = domSelection.getRangeAt(0);
    if (!root.contains(range.startContainer) || !root.contains(range.endContainer)) return;

    const mapped = resolveDomSelectionToModel(root);
    if (!mapped) return;

    const cur = editorStateRef.current;
    if (mapped.selection) {
      if (!isSameSelection(cur.selection, mapped.selection) || !isSameLiteral(cur.focus, mapped.focus)) {
        applyAction(updateSelection, setEditorState, mapped.selection, mapped.focus);
      }
    } else if (
      cur.selection !== undefined ||
      !isSameLiteral(cur.focus, mapped.focus) ||
      cur.focus.cursorPosition !== mapped.focus.cursorPosition
    ) {
      applyAction(updateFocus, setEditorState, mapped.focus);
    }
  };

  const handleOnKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if (e.key !== "Tab") caretPlacedByUserRef.current = true;
    // Keys during a composition belong to the IME, e.g. Enter that commits it.
    if (e.nativeEvent.isComposing) return;
    pasteViaContextMenuRef.current = false;
    const isFirstKeyAfterVariableClick = clickedVariableRef.current;
    clickedVariableRef.current = false;
    shiftKeyDownRef.current = e.shiftKey || e.key === "Shift";

    if (
      (e.target as HTMLElement | null)?.closest('button, [role="menu"], [role="menuitem"], [contenteditable="false"]')
    ) {
      return;
    }

    // A clicked variable has no DOM caret, and the browser invents one at the start of the editor before this event.
    // That caret must not reach the model, so type through the model, which puts the text right after the variable.
    // Enter breaks the line after it too, and Backspace and Delete remove the variable.
    const isCharacterKey = e.key.length === 1 && !e.ctrlKey && !e.metaKey && !e.altKey && !e.nativeEvent.isComposing;
    const { focus, redigertBrev } = editorStateRef.current;
    const isVariableFocused = !freeze && isFirstKeyAfterVariableClick && !getLiteralFromState(redigertBrev, focus);
    if (isVariableFocused && isCharacterKey) {
      e.preventDefault();
      applyAction(Actions.insertText, setEditorState, e.key);
      return;
    }
    if (isVariableFocused && (e.key === "Backspace" || e.key === "Delete")) {
      e.preventDefault();
      const variable = variableNextToCaret(redigertBrev, focus, e.key === "Delete" ? "forward" : "backward");
      if (variable) applyAction(Actions.deleteVariable, setEditorState, variable);
      return;
    }
    if (isVariableFocused && e.key === "Enter") {
      e.preventDefault();
      const variable = textContentAtIndex(redigertBrev, focus);
      insertBreak({ ...focus, cursorPosition: variable ? textOf(variable).length : 0 }, e.shiftKey);
      return;
    }

    if (externalOnKeyDown) {
      flushPendingDomSelectionToModel();
      externalOnKeyDown(e);
    }
    if (e.defaultPrevented || freeze) return;

    const ctx = getActiveLiteralContext();
    const diffTarget = isTextMutatingKey(e) ? diffMarkedEditTarget(ctx) : undefined;
    if (diffTarget) {
      e.preventDefault();
      e.stopPropagation();
      handleEditIntent(diffTarget.literalEl, diffTarget.literalIndex);
      return;
    }

    const hasMod = isMac ? e.metaKey : e.ctrlKey || e.metaKey;
    const isUndo = hasMod && e.key.toLowerCase() === "z" && !e.shiftKey;
    const isRedo = hasMod && (e.key.toLowerCase() === "y" || (e.key.toLowerCase() === "z" && e.shiftKey));
    const isPasteShortcut =
      ((isMac ? e.metaKey : e.ctrlKey) && e.key.toLowerCase() === "v") || (e.shiftKey && e.key === "Insert");

    if (isPasteShortcut) {
      pasteViaKeyboardRef.current = true;
    }

    if (isUndo) {
      e.preventDefault();
      e.stopPropagation();
      undo();
      return;
    }
    if (isRedo) {
      e.preventDefault();
      e.stopPropagation();
      redo();
      return;
    }

    if (e.key === "Tab") {
      handleTab(e);
      return;
    }

    if (!ctx) return;
    const { literalEl, literalIndex, cursorPosition, selection } = ctx;

    if ((e.key === "Backspace" || e.key === "Delete") && !selection) {
      const tableDeleteAction = determineTableCellDeleteAction(e as React.KeyboardEvent<HTMLSpanElement>, editorState);
      if (tableDeleteAction === "DELETE_TABLE") {
        e.preventDefault();
        applyAction(Actions.removeTable, setEditorState);
        e.stopPropagation();
        return;
      }
      if (tableDeleteAction === "DELETE_ROW") {
        e.preventDefault();
        applyAction(Actions.removeTableRow, setEditorState);
        e.stopPropagation();
        return;
      }
      if (tableDeleteAction === "BLOCK_DEFAULT") {
        e.preventDefault();
        e.stopPropagation();
        return;
      }
    }

    if (e.key === "Enter") {
      handleEnter(e, literalIndex, cursorPosition, selection);
      e.stopPropagation();
      return;
    }
    if (e.altKey && e.shiftKey && (e.key === "ArrowUp" || e.key === "ArrowDown")) {
      if (isTableCellIndex(editorState.focus)) {
        e.preventDefault();
        e.stopPropagation();
        applyAction(Actions.moveTableRow, setEditorState, e.key === "ArrowUp" ? "up" : "down");
      }
      return;
    }
    if (!selection && (e.key === "ArrowUp" || e.key === "ArrowDown")) {
      handleVerticalArrow(e, literalEl, literalIndex, e.key === "ArrowUp" ? "up" : "down");
    }
  };

  const handleOnKeyUp = (e: React.KeyboardEvent<HTMLElement>) => {
    pasteViaKeyboardRef.current = false;
    if (e.key === "Shift") shiftKeyDownRef.current = false;
  };

  const isPointOverCurrentSelection = (clientX: number, clientY: number): boolean => {
    const root = hostRef.current;
    const selection = globalThis.getSelection();
    if (!root || !selection || selection.rangeCount === 0 || selection.isCollapsed) return false;
    const range = selection.getRangeAt(0);
    if (!root.contains(range.startContainer) && !root.contains(range.endContainer)) return false;
    return Array.from(range.getClientRects()).some(
      (rect) =>
        rect.width > 0 &&
        clientX >= rect.left - 4 &&
        clientX <= rect.right + 4 &&
        clientY >= rect.top - 4 &&
        clientY <= rect.bottom + 4,
    );
  };

  const handleOnPointerDown = (e: React.PointerEvent<HTMLElement>) => {
    pointerDownInsideRef.current = true;
    caretPlacedByUserRef.current = true;
    dragPointerDownRef.current = e.button === 0 && !e.ctrlKey;
    if (e.button === 2 || e.ctrlKey) {
      contextClickOverSelectionRef.current = isPointOverCurrentSelection(e.clientX, e.clientY);
    }
  };

  // Chrome only spellchecks edits made through the model while the editor has the user's own focus, and a click in an
  // already focused editor doesn't give it that. Blurring lets the browser focus it again as this press's default
  // action. Should the press still be cancelled, the editor is focused from code so the user can keep typing.
  const letBrowserRefocus = (e: React.MouseEvent<HTMLElement>) => {
    const root = hostRef.current;
    if (
      !root ||
      freeze ||
      e.button !== 0 ||
      e.isDefaultPrevented() ||
      !focusedByScriptRef.current ||
      document.activeElement !== root
    ) {
      return;
    }
    focusedByScriptRef.current = false;
    root.blur();
    setTimeout(() => {
      if (!document.activeElement || document.activeElement === document.body) focusEditingHost(root);
    });
  };

  const handleOnMouseDown = (e: React.MouseEvent<HTMLElement>) => {
    updateMouseDownSelection(e);
    letBrowserRefocus(e);
  };

  const updateMouseDownSelection = (e: React.MouseEvent<HTMLElement>) => {
    pasteViaContextMenuRef.current = false;
    pointerDownInsideRef.current = true;

    const targetEl = e.target as HTMLElement | null;
    // A shift-click on a variable extends the selection, which is synced like any other selection change.
    clickedVariableRef.current = !e.shiftKey && !!targetEl?.closest("[data-variable]");
    if (!targetEl || targetEl.closest('[contenteditable="false"]')) {
      fritekstMouseDownRef.current = null;
      return;
    }

    const literalEl = closestEditableLiteralEl(targetEl);
    const erFritekst = !!literalEl?.hasAttribute("data-fritekst");

    if (literalEl && !erFritekst && e.detail === 3) {
      e.preventDefault();
      selectFullLiteralInModel(literalEl);
      fritekstMouseDownRef.current = null;
      return;
    }

    if (!literalEl || !erFritekst) {
      fritekstMouseDownRef.current = null;
      return;
    }

    const literalIdx = parseLiteralIndex(literalEl);
    const curState = editorStateRef.current;
    const wasInside =
      !!literalIdx &&
      ((isSameLiteral(curState.focus, literalIdx) && curState.selection !== undefined) ||
        (!!globalThis.getSelection()?.rangeCount &&
          literalEl.contains(globalThis.getSelection()!.anchorNode) &&
          literalEl.contains(globalThis.getSelection()!.focusNode)));
    fritekstMouseDownRef.current = { element: literalEl, wasInside };

    const domSel = globalThis.getSelection();
    if (domSel && !domSel.isCollapsed && domSel.containsNode(literalEl, true)) {
      domSel.collapse(literalEl, 0);
    }

    if (e.detail >= 2) {
      e.preventDefault();
    }
  };

  const placeContextMenuCaretAt = (clientX: number, clientY: number) => {
    const root = hostRef.current;
    if (!root) return;
    const hasPoint = clientX !== 0 || clientY !== 0;

    if (hasPoint && !contextClickOverSelectionRef.current) {
      gotoCoordinates({ x: clientX, y: clientY });
    }
    contextClickOverSelectionRef.current = false;

    const mapped = resolveDomSelectionToModel(root);
    if (mapped) {
      if (mapped.selection) {
        applyAction(updateSelection, setEditorState, mapped.selection, mapped.focus);
      } else {
        applyAction(updateFocus, setEditorState, mapped.focus);
      }
    }
  };

  const handleOnMouseUp = (e: React.MouseEvent<HTMLElement>) => {
    if (freeze || !e.ctrlKey || e.button !== 0) return;
    placeContextMenuCaretAt(e.clientX, e.clientY);
  };

  const handleOnClick = (e: React.MouseEvent<HTMLElement>) => {
    pointerDownInsideRef.current = false;
    const root = hostRef.current;
    if (!root || freeze) return;

    const targetEl = e.target as HTMLElement | null;
    if (targetEl?.closest('[contenteditable="false"]')) return;

    if (e.ctrlKey && e.button === 0) {
      pasteViaContextMenuRef.current = true;
      placeContextMenuCaretAt(e.clientX, e.clientY);
      return;
    }

    const literalEl = closestEditableLiteralEl(targetEl);
    const fritekstState = fritekstMouseDownRef.current;
    fritekstMouseDownRef.current = null;

    if (literalEl?.hasAttribute("data-fritekst")) {
      const domSel = globalThis.getSelection();
      if (domSel?.isCollapsed && e.detail === 1 && !fritekstState?.wasInside) {
        e.preventDefault();
        selectFullLiteralInModel(literalEl);
        return;
      }
      const mapped = resolveDomSelectionToModel(root);
      if (mapped && !mapped.selection) {
        applyAction(updateFocus, setEditorState, mapped.focus);
      }
      return;
    }

    const mapped = resolveDomSelectionToModel(root);
    if (mapped) {
      if (mapped.selection) {
        applyAction(updateSelection, setEditorState, mapped.selection, mapped.focus);
      } else {
        applyAction(updateFocus, setEditorState, mapped.focus);
      }
    }
  };

  const handleOnDoubleClick = (e: React.MouseEvent<HTMLElement>) => {
    const literalEl = closestEditableLiteralEl(e.target as Node);
    if (!literalEl?.hasAttribute("data-fritekst")) return;
    e.preventDefault();
    e.stopPropagation();
    selectFullLiteralInModel(literalEl);
  };

  const handleOnContextMenu = (e: React.MouseEvent<HTMLElement>) => {
    if (e.defaultPrevented) return;
    pasteViaContextMenuRef.current = true;
    const root = hostRef.current;
    if (!root || freeze) return;
    if ((e.target as HTMLElement | null)?.closest('[contenteditable="false"]')) return;

    placeContextMenuCaretAt(e.clientX, e.clientY);
  };

  const handleOnFocus = (e: React.FocusEvent<HTMLDivElement>) => {
    externalOnFocus?.(e);
    focusedByScriptRef.current = isProgrammaticFocus() || (!pointerDownInsideRef.current && !lastKeyWasTabRef.current);
    const root = hostRef.current;
    if (!root || freeze) return;

    const fromOutside = !e.relatedTarget || !root.contains(e.relatedTarget as Node);
    if (fromOutside && lastKeyWasTabRef.current && !pointerDownInsideRef.current && !isProgrammaticFocus()) {
      // Tab stops in the letter are the unanswered fritekst fields and the entry caret: where the user last placed the
      // caret, or else the title. Tab enters at the first of them in reading order, Shift+Tab at the last.
      const { redigertBrev } = editorStateRef.current;
      const entry = caretPlacedByUserRef.current
        ? tabEntryFocus
        : findTabEntryFocus(redigertBrev, { blockIndex: TITLE_INDEX, contentIndex: 0 });
      const entryEl = entry ? findIndexElementInRoot(root, entry) : null;
      const stops = [...root.querySelectorAll<HTMLElement>("[data-fritekst]")];
      if (entryEl && !stops.includes(entryEl)) {
        stops.push(entryEl);
        stops.sort((a, b) => (a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING ? -1 : 1));
      }
      const target = shiftKeyDownRef.current ? stops.at(-1) : stops[0];
      if (target?.hasAttribute("data-fritekst")) {
        selectFullLiteralInModel(target);
        return;
      }
      if (target && entry) {
        applyAction(updateFocus, setEditorState, { ...entry, cursorPosition: entry.cursorPosition ?? 0 });
        return;
      }

      const firstLiteral = root.querySelector<HTMLElement>("[data-literal]");
      const idx = firstLiteral ? parseLiteralIndex(firstLiteral) : undefined;
      if (idx) {
        applyAction(updateFocus, setEditorState, { ...idx, cursorPosition: 0 });
      }
    }
  };

  return (
    // biome-ignore lint/a11y/useSemanticElements: A textarea cannot contain the structured letter.
    <div
      {...rest}
      aria-label="Brevinnhold"
      aria-multiline="true"
      aria-readonly={freeze}
      contentEditable={!freeze}
      onBlur={(e: React.FocusEvent<HTMLDivElement>) => {
        nativeInsertionRef.current = null;
        externalOnBlur?.(e);
        // selectionchange arrives after the focus has moved on, and is then ignored; keep the last caret, for Tab back.
        flushPendingDomSelectionToModel();
      }}
      onClick={handleOnClick}
      onCompositionEnd={handleCompositionEnd}
      onCompositionStart={handleCompositionStart}
      onContextMenu={handleOnContextMenu}
      onCopy={handleOnCopy}
      onCut={handleOnCut}
      onDoubleClick={handleOnDoubleClick}
      onDragOver={(e: React.DragEvent<HTMLElement>) => {
        e.preventDefault();
        e.dataTransfer.dropEffect = "none";
      }}
      onDragStart={(e: React.DragEvent<HTMLElement>) => e.preventDefault()}
      onDrop={(e: React.DragEvent<HTMLElement>) => e.preventDefault()}
      onFocus={handleOnFocus}
      onKeyDown={handleOnKeyDown}
      onKeyUp={handleOnKeyUp}
      onMouseDown={handleOnMouseDown}
      onMouseUp={handleOnMouseUp}
      onPaste={handleOnPaste}
      onPointerDown={handleOnPointerDown}
      ref={setRefs}
      role="textbox"
      suppressContentEditableWarning
      tabIndex={tabIndex ?? (freeze ? -1 : 0)}
    >
      {children}
    </div>
  );
}

function isTableCellStartBlocked(
  editorState: { redigertBrev: EditedDocument },
  literalIndex: LiteralIndex,
  cursorPosition: number,
): boolean {
  if (!isTableCellIndex(literalIndex)) return false;
  const block = editorState.redigertBrev.blocks[literalIndex.blockIndex];
  const contentAtFocus = block?.content[literalIndex.contentIndex];
  if (!isTable(contentAtFocus)) return false;
  const cell =
    literalIndex.rowIndex === -1
      ? contentAtFocus.header.colSpec[literalIndex.cellIndex]?.headerContent
      : contentAtFocus.rows[literalIndex.rowIndex]?.cells[literalIndex.cellIndex];
  if (!cell) return false;
  const cellIsEmpty = cell.text.every(
    (node) => node.type === "LITERAL" && getLogicalLiteralText(node).trim().length === 0,
  );
  return (literalIndex.cellContentIndex === 0 && cursorPosition === 0) || cellIsEmpty;
}
