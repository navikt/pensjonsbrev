import { type FieldErrors } from "react-hook-form";

import { type SaksbehandlerValgFormData } from "~/Brevredigering/hooks/useSaksbehandlerValgForm";
import { type SaksbehandlerValg } from "~/types/brev";

export const missingEnum = "missingEnum";

const numberPattern = /^\d+$/;
const maxInt = 2_147_483_647;
const maxIntMessage = "Må være et heltall mellom 0 og 2 147 483 647";

const isValidNumber = (value: unknown) =>
  typeof value === "number"
    ? Number.isInteger(value) && value >= 0 && value <= maxInt
    : typeof value === "string" && numberPattern.test(value) && Number(value) <= maxInt;

export const numberRules = {
  pattern: { value: numberPattern, message: "Må være et tall" },
  validate: (value: unknown) =>
    value == null || value === "" || !numberPattern.test(String(value)) || Number(value) <= maxInt || maxIntMessage,
};

export const hasInvalidNumber = (numberFields: string[], valg: SaksbehandlerValg) =>
  numberFields.some((field) => {
    const value = valg[field];
    return value != null && value !== "" && !isValidNumber(value);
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
