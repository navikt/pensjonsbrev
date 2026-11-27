import { normalizeDraft } from "~/verksted/normalize";
import { type Draft, type DraftRecord } from "~/verksted/types";

export const draft = (overrides: Partial<Draft> = {}): Draft => ({
  ...normalizeDraft({
    formatVersion: 1,
    metadata: { name: "Mal", type: "AUTOBREV", targetModule: "UFOERE", languages: ["NB", "NN", "EN"] },
    title: { NB: "Tittel" },
  }),
  ...overrides,
});

export const record = (value: Draft = draft(), revision = 1): DraftRecord => ({
  id: "00000000-0000-0000-0000-000000000001",
  revision,
  status: "WORK",
  draft: value,
  createdAt: "2026-01-01T00:00:00Z",
  updatedAt: "2026-01-01T00:00:00Z",
  updatedBy: "Test",
});
