import { type Dispatch, type SetStateAction, useCallback } from "react";

import { FontType } from "~/types/brevbakerTypes";

import Actions from "./actions";
import { applyAction } from "./lib/actions";
import { type LetterEditorState } from "./model/state";
import { getCursorOffset } from "./services/caretUtils";

export enum Typography {
  PARAGRAPH = "PARAGRAPH",
  TITLE1 = "TITLE1",
  TITLE2 = "TITLE2",
  TITLE3 = "TITLE3",
}

export const isMac = /Mac|iPod|iPad/.test(navigator.userAgent);

export const TypographyToText = isMac
  ? ({
      [Typography.TITLE1]: "Overskrift 1 (⌥+1)",
      [Typography.TITLE2]: "Overskrift 2 (⌥+2)",
      [Typography.TITLE3]: "Overskrift 3 (⌥+3)",
      [Typography.PARAGRAPH]: "Normal (⌥+4)",
    } as const)
  : ({
      [Typography.TITLE1]: "Overskrift 1 (Alt+1)",
      [Typography.TITLE2]: "Overskrift 2 (Alt+2)",
      [Typography.TITLE3]: "Overskrift 3 (Alt+3)",
      [Typography.PARAGRAPH]: "Normal (Alt+4)",
    } as const);

export const tooltipText = {
  bold: isMac ? "Fet (⌘+B)" : "Fet (Ctrl+F)",
  italic: isMac ? "Kursiv (⌘+I)" : "Kursiv (Ctrl+I)",
  bulletList: isMac ? "Punktliste (⌥+5)" : "Punktliste (Alt+5)",
  numberList: isMac ? "Nummerert liste (⌥+6)" : "Nummerert liste (Alt+6)",
  undo: isMac ? "Angre (⌘+Z)" : "Angre (Ctrl+Z)",
  redo: isMac ? "Gjør om (⌘+⇧+Z)" : "Gjør om (Ctrl+Y)",
  table: "Sett inn tabell",
  tilbakestill: "Tilbakestill mal",
} as const;

// Keeps the letter focused when a toolbar button is clicked while the letter already has focus. Refocusing it from code
// afterwards would turn off Chrome's spellcheck, which only checks the letter while the user's own focus is on it.
export const keepEditorFocus = (event: React.MouseEvent) => {
  const surface = event.currentTarget.closest("[data-letter-editor]")?.querySelector("[data-editor-root]");
  if (surface && document.activeElement === surface) {
    event.preventDefault();
  }
};

export const useEditorKeyboardShortcuts = (setEditorState: Dispatch<SetStateAction<LetterEditorState>>) => {
  return useCallback(
    (event: React.KeyboardEvent<HTMLDivElement>) => {
      if (event.defaultPrevented || event.repeat) return;
      const switchTypography = (typography: Typography) => {
        event.preventDefault();
        applyAction(Actions.switchTypography, setEditorState, typography);
        // A new heading level re-renders the text, so keep the caret like the typography menu does.
        applyAction(Actions.cursorPosition, setEditorState, getCursorOffset());
      };

      if (event.altKey && event.code === "Digit1") {
        switchTypography(Typography.TITLE1);
      } else if (event.altKey && event.code === "Digit2") {
        switchTypography(Typography.TITLE2);
      } else if (event.altKey && event.code === "Digit3") {
        switchTypography(Typography.TITLE3);
      } else if (event.altKey && event.code === "Digit4") {
        switchTypography(Typography.PARAGRAPH);
      } else if (event.altKey && event.code === "Digit5") {
        event.preventDefault();
        setEditorState((previous) => Actions.toggleBulletList(previous, previous.focus));
      } else if (event.altKey && event.code === "Digit6") {
        event.preventDefault();
        setEditorState((previous) => Actions.toggleNumberList(previous, previous.focus));
      }

      // Word-hurtigtaster (norsk)
      // fet/bold        cmd-b (macos) | ctrl-f (windows) | ctrl-f (web)
      // kursiv/italic   cmd-i (macos) | ctrl-i (windows) | ctrl-i (web)
      // finn/søk/find   cmd-f (macos) | ctrl-b (windows) | ctrl-b (web)
      // søk i Chrome    cmd-f (macos) | ctrl-f / F3 (windows)
      // ref. Microsoft Support 2025-10-15
      // https://support.microsoft.com/nb-no/office/hurtigtaster-i-word-95ef89dd-7142-4b50-afb2-f762f663ceb2
      if (!isMac) {
        if (event.ctrlKey) {
          // Omdirigerer både ctrl-f og ctrl-b, for å unngå innebygd fet tekst-snarvei i nettleser
          if (event.key === "f" || event.key === "b") {
            event.preventDefault();
            applyAction(Actions.switchFontType, setEditorState, FontType.BOLD);
          }
          // Omdirigerer ikke ctrl-k, siden det er en generell nettleser-snarvei for å fokusere addresselinjen
          else if (event.key === "i") {
            event.preventDefault();
            applyAction(Actions.switchFontType, setEditorState, FontType.ITALIC);
          }
          // Blokker innebygget ctrl-u for å hindre understreking, som vi ikke støtter
          else if (event.key === "u") {
            event.preventDefault();
          }
        }
      } else {
        if (event.metaKey) {
          if (event.key === "b") {
            event.preventDefault();
            applyAction(Actions.switchFontType, setEditorState, FontType.BOLD);
          } else if (event.key === "i") {
            event.preventDefault();
            applyAction(Actions.switchFontType, setEditorState, FontType.ITALIC);
          } else if (event.key === "u") {
            // block cmd-u from applying underline
            event.preventDefault();
          }
        }
      }
    },
    [setEditorState],
  );
};
