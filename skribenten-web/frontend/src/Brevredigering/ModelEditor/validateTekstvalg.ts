import { type SaksbehandlerValg } from "~/types/brev";
import { type FieldType, type TEnum } from "~/types/brevbakerTypes";

export const missingEnumMessage = "Obligatorisk: du må velge et alternativ";

/** Matches the backend: blank or obsolete values do not answer a tekstvalg. */
export const isMissingEnumChoice = (field: TEnum, value: unknown) =>
  typeof value !== "string" || !field.values.some((entry) => entry.value === value);

export const findMissingEnumChoices = (fields: [string, FieldType][], values: SaksbehandlerValg) =>
  fields
    .filter(([key, fieldType]) => fieldType.type === "enum" && isMissingEnumChoice(fieldType, values[key]))
    .map(([key]) => key);
