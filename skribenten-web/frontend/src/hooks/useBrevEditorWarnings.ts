import { useCallback, useMemo } from "react";
import { type UseFormReturn } from "react-hook-form";

import {
  countMissingInRenderedBlocks,
  countUneditedFritekstPlaceholders,
} from "~/Brevredigering/LetterEditor/actions/common";
import { type WarnModalKind } from "~/Brevredigering/LetterEditor/components/warnModal";
import {
  filterModelSpecificationByPropertyUsage,
  useModelSpecificationForm,
} from "~/Brevredigering/ModelEditor/ModelEditor";
import { type SaksbehandlerValg } from "~/types/brev";
import { type EditedDocument, type FieldType, type PropertyUsage } from "~/types/brevbakerTypes";

interface UseBrevEditorWarningsParams<FormSchema extends { saksbehandlerValg: SaksbehandlerValg }> {
  brevkode: string;
  form: UseFormReturn<FormSchema>;
  redigertBrev: EditedDocument;
  propertyUsage?: PropertyUsage[];
  warnAboutMissingInRendered?: boolean;
  getMissingInRenderedVedleggCount?: () => Promise<number>;
}

type WarningResult = { kind: WarnModalKind; count?: number } | null;

export const hasMissingEnumChoices = (specification: Record<string, FieldType>, values: Record<string, unknown>) =>
  Object.entries(specification).some(([key, fieldType]) => {
    if (fieldType.type !== "enum") return false;
    const value = values[key];
    return value == null || (typeof value === "string" && value.trim().length === 0);
  });

export function useBrevEditorWarnings<FormSchema extends { saksbehandlerValg: SaksbehandlerValg }>({
  brevkode,
  form,
  redigertBrev,
  propertyUsage,
  warnAboutMissingInRendered = true,
  getMissingInRenderedVedleggCount,
}: UseBrevEditorWarningsParams<FormSchema>) {
  const { status, specification, saksbehandlerValgType } = useModelSpecificationForm(brevkode);

  const filteredSpecification = useMemo(
    () => filterModelSpecificationByPropertyUsage(specification, propertyUsage, saksbehandlerValgType),
    [specification, propertyUsage, saksbehandlerValgType],
  );

  const hasMissingRequiredSaksbehandlerValg = useCallback(
    (valg?: SaksbehandlerValg): boolean => {
      if (status !== "success" || !filteredSpecification) return false;

      const values = valg ?? form.getValues()?.saksbehandlerValg ?? {};

      return hasMissingEnumChoices(filteredSpecification, values);
    },
    [form, filteredSpecification, status],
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
    async (document: EditedDocument = redigertBrev, valg?: SaksbehandlerValg): Promise<WarningResult> => {
      const unedited = numberOfUneditedFritekstPlaceholders(document);
      const missingRequired = hasMissingRequiredSaksbehandlerValg(valg);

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
      hasMissingRequiredSaksbehandlerValg,
      numberOfUneditedFritekstPlaceholders,
      numberOfMissingInRenderedBlocks,
      warnAboutMissingInRendered,
      getMissingInRenderedVedleggCount,
    ],
  );

  return { getWarning, hasMissingRequiredSaksbehandlerValg, numberOfUneditedFritekstPlaceholders };
}
