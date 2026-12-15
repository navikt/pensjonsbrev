import "./editor.css";

import { CheckmarkIcon, XMarkIcon } from "@navikt/aksel-icons";
import { Box, Button, Heading, HStack, VStack } from "@navikt/ds-react";
import React, {
  createContext,
  type Dispatch,
  type SetStateAction,
  useCallback,
  useContext,
  useMemo,
  useRef,
  useState,
} from "react";

import { isLetterDocument } from "~/Brevredigering/LetterEditor/actions/common";
import { applyAction, type CallbackReceiver } from "~/Brevredigering/LetterEditor/lib/actions";
import {
  focusEditingHost,
  getCleanTextLength,
  parseLiteralIndex,
} from "~/Brevredigering/LetterEditor/services/caretUtils";
import { TITLE_INDEX } from "~/types/brevbakerTypes";
import { getClickTrackingAttributes } from "~/utils/clickTracking";
import { type MissingInRenderedEventName, trackMissingInRenderedAction } from "~/utils/editorTracking";

import Actions from "./actions";
import { countMissingInRenderedBlocks, getBlockClassName, isMissingInRendered } from "./actions/common";
import { BlockHeading } from "./components/BlockHeading";
import { ContentGroup } from "./components/ContentGroup";
import { EditableSurface } from "./components/EditableSurface";
import { EditorMenu } from "./components/EditorMenu";
import { SakspartView } from "./components/SakspartView";
import { SignaturView } from "./components/SignaturView";
import { DeletedBlocksAt } from "./diff/DeletedMarkup";
import { applyHistoryPatches } from "./history";
import { isTekstValgHighlighted, useInsertedTekstValgHighlight } from "./InsertedTekstValgHighlight";
import { remapFocus, tabEntryFocus } from "./model/remapFocus";
import { type Focus, type LetterEditorState } from "./model/state";
import { useRedigeringsflate } from "./RedigeringsflateContext";
import { useEditorKeyboardShortcuts } from "./utils";

const DebugPanel = React.lazy(() => import("./components/DebugPanel"));

export const LetterEditor = ({
  freeze,
  error,
  editorState,
  setEditorState,
  showDebug,
  renderTilbakestillModal,
  diffToggleMenu,
  restoreFocusFromOutside,
}: {
  freeze: boolean;
  error: boolean;
  editorState: LetterEditorState;
  setEditorState: Dispatch<SetStateAction<LetterEditorState>>;
  showDebug: boolean;
  /** Owned by the caller because what "tilbakestill" resets depends on the document being edited. */
  renderTilbakestillModal?: (args: { open: boolean; onClose: () => void }) => React.ReactNode;
  diffToggleMenu?: React.ReactNode;
  restoreFocusFromOutside?: React.RefObject<boolean>;
}) => {
  const redigeringsflate = useRedigeringsflate();
  const letter = editorState.redigertBrev;
  // Signature focus must not replace the text caret used when tabbing back into the letter.
  const lastTextFocus = useRef({ document: letter, focus: editorState.focus });
  if (editorState.focus.contentIndex >= 0) {
    lastTextFocus.current = { document: letter, focus: editorState.focus };
  } else if (lastTextFocus.current.document !== letter) {
    lastTextFocus.current = {
      document: letter,
      focus: remapFocus(lastTextFocus.current.focus, lastTextFocus.current.document, letter),
    };
  }
  const savedTextFocus = lastTextFocus.current.focus;
  const tabEntry = useMemo(() => tabEntryFocus(letter, savedTextFocus), [letter, savedTextFocus]);
  const blocks = letter.blocks;
  const editorKeyboardShortcuts = useEditorKeyboardShortcuts(setEditorState);
  const highlightedIds = useInsertedTekstValgHighlight();

  const [editorRoot, setEditorRoot] = useState<HTMLDivElement | null>(null);
  const [showFocusRing, setShowFocusRing] = useState(false);
  const tabHandledByEditor = useRef(false);
  const pointerDownOnEditorBox = useRef(false);
  const editorRootRef = useCallback((el: HTMLDivElement | null) => setEditorRoot(el), []);
  const focusEditor = useCallback(() => focusEditingHost(editorRoot), [editorRoot]);

  const sporMissingInRenderedHandling = useCallback(
    (eventName: MissingInRenderedEventName, blockIndex: number) =>
      trackMissingInRenderedAction(eventName, redigeringsflate, {
        brevId: editorState.info.id,
        brevkode: editorState.info.brevkode,
        brevtype: editorState.info.brevtype,
        spraak: editorState.info.spraak,
        antallGjenstaaende: countMissingInRenderedBlocks(letter) - 1,
        blockIndex,
      }),
    [redigeringsflate, editorState.info, letter],
  );

  const [vilTilbakestilleMal, setVilTilbakestilleMal] = useState(false);

  const showMissingInRendered = redigeringsflate !== "attestant-redigering";

  const canUndo = !freeze && editorState.history.entryPointer >= 0;
  const canRedo = !freeze && editorState.history.entryPointer < editorState.history.entries.length - 1;

  const undo = useCallback(() => {
    setEditorState((current) => {
      if (freeze || current.history.entryPointer < 0) return current;
      const entry = current.history.entries[current.history.entryPointer];
      const previous =
        entry.type !== "PATCH"
          ? {
              ...current,
              // The restored caret is in the changed letter; a selection made since doesn't belong to it.
              selection: undefined,
              redigertBrev: structuredClone(entry.before.redigertBrev),
              redigertBrevHash: entry.before.redigertBrevHash,
              saksbehandlerValg: structuredClone(entry.before.saksbehandlerValg),
              focus:
                entry.type === "DOCUMENT_SNAPSHOT"
                  ? structuredClone(entry.beforeFocus)
                  : remapFocus(current.focus, current.redigertBrev, entry.before.redigertBrev, "reverse"),
            }
          : applyHistoryPatches(current, entry.inversePatches);
      return {
        ...previous,
        saveStatus: "DIRTY",
        history: {
          ...previous.history,
          entryPointer: current.history.entryPointer - 1,
        },
      };
    });
  }, [freeze, setEditorState]);

  const redo = useCallback(() => {
    setEditorState((current) => {
      if (freeze || current.history.entryPointer >= current.history.entries.length - 1) return current;
      const nextPointer = current.history.entryPointer + 1;
      const entry = current.history.entries[nextPointer];
      const next =
        entry.type !== "PATCH"
          ? {
              ...current,
              selection: undefined,
              redigertBrev: structuredClone(entry.after.redigertBrev),
              redigertBrevHash: entry.after.redigertBrevHash,
              saksbehandlerValg: structuredClone(entry.after.saksbehandlerValg),
              focus:
                entry.type === "DOCUMENT_SNAPSHOT"
                  ? structuredClone(entry.afterFocus)
                  : remapFocus(current.focus, current.redigertBrev, entry.after.redigertBrev),
            }
          : applyHistoryPatches(current, entry.patches);
      return {
        ...next,
        saveStatus: "DIRTY",
        history: {
          ...next.history,
          entryPointer: nextPointer,
        },
      };
    });
  }, [freeze, setEditorState]);

  return (
    <VStack data-letter-editor height="100%" overflowY="hidden">
      <EditorStateContext.Provider
        value={{
          freeze,
          error,
          editorState,
          setEditorState,
          undo,
          redo,
          focusEditor,
          restoreFocusFromOutside,
          tabEntryFocus: tabEntry,
        }}
      >
        <EditorMenu
          canRedo={canRedo}
          canUndo={canUndo}
          redo={redo}
          setVilTilbakestilleMal={renderTilbakestillModal ? setVilTilbakestilleMal : undefined}
          undo={undo}
        />
        {diffToggleMenu}
        <VStack align="center" flexGrow="1" minHeight="0" overflowY="auto">
          <Box
            className="editor"
            css={freeze ? { cursor: "wait" } : {}}
            data-focus-ring={showFocusRing}
            flexShrink="0"
            minHeight="100%"
            onBlur={(event) => {
              if (!event.currentTarget.contains(event.relatedTarget)) setShowFocusRing(false);
            }}
            onClick={(event) => {
              const startedOnBox = pointerDownOnEditorBox.current;
              pointerDownOnEditorBox.current = false;
              if (freeze || !startedOnBox || event.target !== event.currentTarget || !editorRoot) return;
              const allLiterals = editorRoot.querySelectorAll<HTMLElement>("[data-literal]");
              const lastLiteral = allLiterals[allLiterals.length - 1];
              if (!lastLiteral) return;
              const len = getCleanTextLength(lastLiteral);
              const idx = parseLiteralIndex(lastLiteral);
              if (idx) {
                applyAction(Actions.updateFocus, setEditorState, { ...idx, cursorPosition: len });
              }
            }}
            onKeyDown={(event) => {
              tabHandledByEditor.current = event.key === "Tab" && event.defaultPrevented;
            }}
            onKeyUp={(event) => {
              if (event.key === "Tab" && !tabHandledByEditor.current) setShowFocusRing(true);
              tabHandledByEditor.current = false;
            }}
            onPointerDown={(event) => {
              setShowFocusRing(false);
              pointerDownOnEditorBox.current = event.target === event.currentTarget;
            }}
          >
            {isLetterDocument(letter) && <SakspartView sakspart={letter.sakspart} spraak={editorState.info.spraak} />}
            <EditableSurface
              className="editor-surface"
              data-editor-root
              data-fill-height={!isLetterDocument(letter)}
              onKeyDown={editorKeyboardShortcuts}
              surfaceRef={editorRootRef}
            >
              <Heading className="letter-title" level="1" size="medium">
                <ContentGroup literalIndex={{ blockIndex: TITLE_INDEX, contentIndex: 0 }} />
              </Heading>
              {blocks.map((block, blockIndex) => (
                <React.Fragment key={blockIndex}>
                  <DeletedBlocksAt blockIndex={blockIndex} />
                  <div
                    className={getBlockClassName(
                      block,
                      isTekstValgHighlighted(highlightedIds, block),
                      showMissingInRendered,
                    )}
                  >
                    {isMissingInRendered(block) && showMissingInRendered && (
                      <HStack
                        className="missing-in-rendered-actions"
                        contentEditable={false}
                        gap="space-4"
                        justify="end"
                      >
                        <Button
                          {...getClickTrackingAttributes({ lenketekst: "Behold", komponent: "blokk fjernet fra mal" })}
                          disabled={freeze}
                          icon={<CheckmarkIcon aria-hidden />}
                          onClick={() => {
                            sporMissingInRenderedHandling("blokk beholdt", blockIndex);
                            applyAction(Actions.keepMissingInRenderedBlock, setEditorState, blockIndex);
                          }}
                          size="xsmall"
                          type="button"
                          variant="secondary"
                        >
                          Behold
                        </Button>
                        <Button
                          {...getClickTrackingAttributes({ lenketekst: "Slett", komponent: "blokk fjernet fra mal" })}
                          disabled={freeze}
                          icon={<XMarkIcon aria-hidden />}
                          onClick={() => {
                            sporMissingInRenderedHandling("blokk slettet", blockIndex);
                            applyAction(Actions.removeMissingInRenderedBlock, setEditorState, blockIndex);
                          }}
                          size="xsmall"
                          type="button"
                          variant="secondary"
                        >
                          Slett
                        </Button>
                      </HStack>
                    )}
                    <BlockHeading type={block.type}>
                      <ContentGroup literalIndex={{ blockIndex, contentIndex: 0 }} />
                    </BlockHeading>
                  </div>
                </React.Fragment>
              ))}
              <DeletedBlocksAt blockIndex={blocks.length} trailing />
            </EditableSurface>
            {isLetterDocument(letter) && <SignaturView signatur={letter.signatur} />}
          </Box>
        </VStack>
        {showDebug && <DebugPanel />}
        {vilTilbakestilleMal && renderTilbakestillModal?.({ open: true, onClose: () => setVilTilbakestilleMal(false) })}
      </EditorStateContext.Provider>
    </VStack>
  );
};

export const EditorStateContext = createContext<{
  freeze: boolean;
  error: boolean;
  editorState: LetterEditorState;
  setEditorState: CallbackReceiver<LetterEditorState>;
  undo: () => void;
  redo: () => void;
  /** Moves keyboard focus back to the letter, keeping its caret or selection. */
  focusEditor?: () => void;
  restoreFocusFromOutside?: React.RefObject<boolean>;
  /** The literal Tab enters the letter at; null when no literal should be a tab stop besides fritekst. */
  tabEntryFocus?: Focus | null;
}>({
  freeze: false,
  error: false,
  editorState: {} as LetterEditorState,
  setEditorState: () => {},
  undo: () => {},
  redo: () => {},
});
export const useEditor = () => {
  return useContext(EditorStateContext);
};
