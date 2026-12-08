import { type FieldErrors } from "react-hook-form";

import { type SaksbehandlerValgFormData } from "~/Brevredigering/hooks/useSaksbehandlerValgForm";
import { type SaksbehandlerValg } from "~/types/brev";

export const missingEnum = "missingEnum";

const numberPattern = /^\d+$/;
export const numberRules = { pattern: { value: numberPattern, message: "Må være et tall" } };

export const hasInvalidNumber = (numberFields: string[], valg: SaksbehandlerValg) =>
  numberFields.some((field) => {
    const value = valg[field];
    return typeof value === "string" && value !== "" && !numberPattern.test(value);
  });

export function hasOnlyMissingEnums({
  saksbehandlerValg,
  ...otherErrors
}: FieldErrors<SaksbehandlerValgFormData>): boolean {
  const entries = Object.values(saksbehandlerValg ?? {});
  return (
    Object.keys(otherErrors).length === 0 && entries.length > 0 && entries.every((error) => error?.type === missingEnum)
  );
}
