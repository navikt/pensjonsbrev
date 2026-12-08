import { applyPatches, type Patch } from "immer";

import { type SaksbehandlerValg } from "~/types/brev";
import { type EditedLetter } from "~/types/brevbakerTypes";

import { type Focus, type LetterEditorState } from "./model/state";

export type PatchKind = "TEXT_UPDATE";

export type LetterSnapshot = {
  redigertBrev: EditedLetter;
  redigertBrevHash: string;
  saksbehandlerValg: SaksbehandlerValg;
};

export function createLetterSnapshot(state: {
  redigertBrev: EditedLetter;
  redigertBrevHash: string;
  saksbehandlerValg: SaksbehandlerValg;
}): LetterSnapshot {
  return {
    redigertBrev: structuredClone(state.redigertBrev),
    redigertBrevHash: state.redigertBrevHash,
    saksbehandlerValg: structuredClone(state.saksbehandlerValg),
  };
}

export interface PatchHistoryEntry {
  type: "PATCH";
  patches: Patch[];
  inversePatches: Patch[];
  kind?: PatchKind;
  timestamp?: number;
}

export interface SaksbehandlerValgEndretHistoryEntry {
  type: "SAKSBEHANDLERVALG_ENDRET";
  before: LetterSnapshot;
  after: LetterSnapshot;
  timestamp?: number;
}

export interface DocumentSnapshotHistoryEntry {
  type: "DOCUMENT_SNAPSHOT";
  before: LetterSnapshot;
  after: LetterSnapshot;
  beforeFocus: Focus;
  afterFocus: Focus;
  kind?: PatchKind;
  patchPath?: string;
  timestamp: number;
}

export type HistoryEntry = PatchHistoryEntry | SaksbehandlerValgEndretHistoryEntry | DocumentSnapshotHistoryEntry;

/** Snapshot edits while a template merge is pending: positional patches cannot cross that structural change. */
export function snapshotPendingEdit(
  before: LetterSnapshot & { focus: Focus },
  after: LetterSnapshot & { focus: Focus },
  entry: PatchHistoryEntry,
) {
  return {
    type: "DOCUMENT_SNAPSHOT" as const,
    before: createLetterSnapshot(before),
    after: createLetterSnapshot(after),
    beforeFocus: structuredClone(before.focus),
    afterFocus: structuredClone(after.focus),
    kind: entry.kind,
    patchPath: entry.patches[0]?.path.toString(),
    timestamp: entry.timestamp ?? Date.now(),
  };
}

/**
 * Applies a history entry's patches for undo or redo. A selection is kept only when the entry restores one, e.g. the
 * selection a paste replaced; otherwise it belongs to another part of the letter than the edit that is undone.
 */
export function applyHistoryPatches(state: LetterEditorState, patches: Patch[]): LetterEditorState {
  const restoresSelection = patches.some((patch) => patch.path[0] === "selection");
  const { selection: _selection, ...withoutSelection } = state;
  return applyPatches(restoresSelection ? state : withoutSelection, patches);
}

export interface History {
  entries: HistoryEntry[];
  entryPointer: number;
}

// Time threshold for merging text update actions in history (1 second)
const MERGE_TIME_THRESHOLD_MS = 1000;

function getHistoryEntryPatchKind(patches: Patch[]): PatchKind | undefined {
  const allowedPaths: (string | number)[] = ["editedText", "saveStatus", "focus", "cursorPosition"];

  const isTextUpdate =
    patches.some((p) => p.path[p.path.length - 1] === "editedText" && typeof p.value === "string") &&
    patches.every((p) => allowedPaths.includes(p.path[p.path.length - 1]));

  if (isTextUpdate) {
    return "TEXT_UPDATE";
  }
  return undefined;
}

function createHistoryEntry(patches: Patch[], inversePatches: Patch[]): PatchHistoryEntry {
  return {
    type: "PATCH",
    patches,
    inversePatches,
    kind: getHistoryEntryPatchKind(patches),
    timestamp: Date.now(),
  };
}

export function createSaksbehandlerValgEndretHistoryEntry(
  before: LetterSnapshot,
  after: LetterSnapshot,
): SaksbehandlerValgEndretHistoryEntry {
  return {
    type: "SAKSBEHANDLERVALG_ENDRET",
    before: {
      redigertBrev: structuredClone(before.redigertBrev),
      redigertBrevHash: before.redigertBrevHash,
      saksbehandlerValg: structuredClone(before.saksbehandlerValg),
    },
    after: {
      redigertBrev: structuredClone(after.redigertBrev),
      redigertBrevHash: after.redigertBrevHash,
      saksbehandlerValg: structuredClone(after.saksbehandlerValg),
    },
    timestamp: Date.now(),
  };
}

function updateHistory(history: History, newHistoryEntry: HistoryEntry): History {
  const lastHistoryEntry = history.entries[history.entries.length - 1];

  if (
    lastHistoryEntry?.type === "DOCUMENT_SNAPSHOT" &&
    newHistoryEntry.type === "DOCUMENT_SNAPSHOT" &&
    lastHistoryEntry.kind === "TEXT_UPDATE" &&
    newHistoryEntry.kind === "TEXT_UPDATE" &&
    lastHistoryEntry.patchPath === newHistoryEntry.patchPath &&
    newHistoryEntry.timestamp - lastHistoryEntry.timestamp < MERGE_TIME_THRESHOLD_MS
  ) {
    return {
      entries: [
        ...history.entries.slice(0, -1),
        {
          ...newHistoryEntry,
          before: lastHistoryEntry.before,
          beforeFocus: lastHistoryEntry.beforeFocus,
        },
      ],
      entryPointer: history.entries.length - 1,
    };
  }

  const shouldMerge =
    lastHistoryEntry &&
    lastHistoryEntry.type === "PATCH" &&
    newHistoryEntry.type === "PATCH" &&
    newHistoryEntry.kind === "TEXT_UPDATE" &&
    lastHistoryEntry.kind === "TEXT_UPDATE" &&
    lastHistoryEntry.timestamp != null &&
    newHistoryEntry.timestamp != null &&
    newHistoryEntry.timestamp - lastHistoryEntry.timestamp < MERGE_TIME_THRESHOLD_MS &&
    newHistoryEntry.patches.length > 0 &&
    lastHistoryEntry.patches.length > 0 &&
    newHistoryEntry.patches[0]?.path.toString() === lastHistoryEntry.patches[0]?.path.toString();

  if (shouldMerge) {
    // patches are combined in sequential order (last then new) to ensure "redo" applies changes correctly.
    // inversePatches are combined in reverse sequential order (new then last) because undoing requires reverting the last action first.
    const mergedEntry: HistoryEntry = {
      ...newHistoryEntry,
      patches: [...lastHistoryEntry.patches, ...newHistoryEntry.patches],
      inversePatches: [...newHistoryEntry.inversePatches, ...lastHistoryEntry.inversePatches],
    };

    const newEntries = [...history.entries.slice(0, -1), mergedEntry];
    return {
      entries: newEntries,
      entryPointer: newEntries.length - 1,
    };
  } else {
    const newEntries = [...history.entries, newHistoryEntry];
    return {
      entries: newEntries,
      entryPointer: newEntries.length - 1,
    };
  }
}

export function addToHistory(history: History, patches: Patch[], inversePatches: Patch[]): History {
  const newEntry = createHistoryEntry(patches, inversePatches);

  return addHistoryEntry(history, newEntry);
}

export function addHistoryEntry(history: History, newEntry: HistoryEntry): History {
  const baseEntries =
    history.entryPointer < history.entries.length - 1
      ? history.entries.slice(0, history.entryPointer + 1)
      : history.entries;

  return updateHistory({ ...history, entries: baseEntries }, newEntry);
}
