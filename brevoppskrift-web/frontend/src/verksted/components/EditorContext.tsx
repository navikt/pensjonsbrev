import { createContext, type ReactNode, useContext, useMemo } from "react";

import { type BlockChange } from "../diff";
import { type FieldInfo, type MoveTargetOption } from "../draftOps";
import { type CommentAnchor, type Draft, type Language } from "../types";
import { type ValidationIssue } from "../validate";

/**
 * Endring fra en editorkomponent. `group` slår sammen påfølgende endringer med samme nøkkel til
 * ett angresteg, for eksempel tasting i ett felt. Videresend den uendret oppover.
 */
export type OnChange<T> = (next: T, group?: string) => void;

/** Hvilke språk som redigeres og vises. */
export type EditorLanguage = {
  languages: Language[];
  language: Language;
  showAllLanguages: boolean;
};

/** Hva brukeren har lov til å endre. */
export type EditorAccess = {
  canEdit: boolean;
  /** Falsk for importerte kildeprofiler: da kan bare tekst og oversettelser endres, ikke struktur, datafelt, vilkår eller metadata. */
  canEditStructure: boolean;
  aiEnabled: boolean;
};

/** Utkastet og det som er avledet av det. Endres ved hver redigering. */
export type EditorDocument = {
  draft: Draft;
  fieldIndex: Map<string, FieldInfo>;
  issues: ValidationIssue[];
  blockChanges: Map<string, BlockChange>;
  onComment: (anchor: CommentAnchor) => void;
  commentCounts: Map<string, number>;
  moveTargets: (blockId: string) => MoveTargetOption[];
  onRelocate: (blockId: string, option: MoveTargetOption) => void;
};

export type EditorContextValue = EditorLanguage & EditorAccess & EditorDocument;

const LanguageContext = createContext<EditorLanguage | undefined>(undefined);
const AccessContext = createContext<EditorAccess | undefined>(undefined);
const DocumentContext = createContext<EditorDocument | undefined>(undefined);

export function EditorProvider({ value, children }: { value: EditorContextValue; children: ReactNode }) {
  const { languages, language, showAllLanguages, canEdit, canEditStructure, aiEnabled, ...document } = value;
  const languageValue = useMemo(
    () => ({ languages, language, showAllLanguages }),
    [languages, language, showAllLanguages],
  );
  const access = useMemo(() => ({ canEdit, canEditStructure, aiEnabled }), [canEdit, canEditStructure, aiEnabled]);
  return (
    <AccessContext.Provider value={access}>
      <LanguageContext.Provider value={languageValue}>
        <DocumentContext.Provider value={document}>{children}</DocumentContext.Provider>
      </LanguageContext.Provider>
    </AccessContext.Provider>
  );
}

function required<T>(value: T | undefined): T {
  if (!value) {
    throw new Error("Editorkomponenter må brukes inni EditorProvider");
  }
  return value;
}

export function useEditorLanguage(): EditorLanguage {
  return required(useContext(LanguageContext));
}

export function useEditorAccess(): EditorAccess {
  return required(useContext(AccessContext));
}

export function useEditor(): EditorDocument {
  return required(useContext(DocumentContext));
}
