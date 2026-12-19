import { useCallback } from "react";
import { type UseFormReturn } from "react-hook-form";

import {
  countMissingInRenderedBlocks,
  countUneditedFritekstPlaceholders,
} from "~/Brevredigering/LetterEditor/actions/common";
import { type WarnModalKind } from "~/Brevredigering/LetterEditor/components/warnModal";
import { useEditableModelSpecification } from "~/Brevredigering/ModelEditor/ModelEditor";
import { findMissingEnumChoices } from "~/Brevredigering/ModelEditor/validateTekstvalg";
import { type SaksbehandlerValg } from "~/types/brev";
import { type EditedDocument, type PropertyUsage } from "~/types/brevbakerTypes";

interface UseBrevEditorWarningsParams<FormSchema extends { saksbehandlerValg: SaksbehandlerValg }> {
  brevkode: string;
  form: UseFormReturn<FormSchema>;
  redigertBrev: EditedDocument;
  propertyUsage?: PropertyUsage[];
  warnAboutMissingInRendered?: boolean;
  getMissingInRenderedVedleggCount?: () => Promise<number>;
}

type WarningResult = { kind: WarnModalKind; count?: number } | null;

export function useBrevEditorWarnings<FormSchema extends { saksbehandlerValg: SaksbehandlerValg }>({
  brevkode,
  form,
  redigertBrev,
  propertyUsage,
  warnAboutMissingInRendered = true,
  getMissingInRenderedVedleggCount,
}: UseBrevEditorWarningsParams<FormSchema>) {
  const { status, fieldsFor } = useEditableModelSpecification(brevkode);

  // `usage` lets callers check against the propertyUsage of a save response that has not re-rendered yet.
  const findMissingSaksbehandlerValg = useCallback(
    (valg?: SaksbehandlerValg, usage: PropertyUsage[] | undefined = propertyUsage): string[] => {
      if (status !== "success") return [];

      const values = valg ?? form.getValues()?.saksbehandlerValg ?? {};

      return findMissingEnumChoices(fieldsFor(usage), values);
    },
    [fieldsFor, form, propertyUsage, status],
  );

  const numberOfUneditedFritekstPlaceholders = useCallback(
    (document: EditedDocument = redigertBrev) => countUneditedFritekstPlaceholders(document),
    [redigertBrev],
  );

  const numberOfMissingInRenderedBlocks = useCallback(
    (document: EditedDocument = redigertBrev) => countMissingInRenderedBlocks(document),
    [redigertBrev],
  );

  const getWarning = useCallback(
    async (
      document: EditedDocument = redigertBrev,
      valg?: SaksbehandlerValg,
      usage?: PropertyUsage[],
    ): Promise<WarningResult> => {
      const unedited = numberOfUneditedFritekstPlaceholders(document);
      const missingRequired = findMissingSaksbehandlerValg(valg, usage).length > 0;

      if (unedited > 0 && missingRequired) {
        return { kind: "fritekstOgTekstValg", count: unedited };
      }
      if (unedited > 0) {
        return { kind: "fritekst", count: unedited };
      }
      if (missingRequired) {
        return { kind: "tekstValg" };
      }
      if (warnAboutMissingInRendered) {
        const missingInRendered =
          numberOfMissingInRenderedBlocks(document) + ((await getMissingInRenderedVedleggCount?.()) ?? 0);
        if (missingInRendered > 0) {
          return { kind: "avsnittIkkeIMal", count: missingInRendered };
        }
      }
      return null;
    },
    [
      findMissingSaksbehandlerValg,
      numberOfUneditedFritekstPlaceholders,
      numberOfMissingInRenderedBlocks,
      warnAboutMissingInRendered,
      getMissingInRenderedVedleggCount,
    ],
  );

  return { getWarning, findMissingSaksbehandlerValg, numberOfUneditedFritekstPlaceholders };
}
