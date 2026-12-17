import { type SaksbehandlerValg } from "~/types/brev";
import { type FieldType } from "~/types/brevbakerTypes";

export const hasMissingEnumChoices = (fields: [string, FieldType][], values: SaksbehandlerValg) =>
  fields.some(([key, fieldType]) => {
    if (fieldType.type !== "enum") return false;
    const value = values[key];
    return value == null || (typeof value === "string" && value.trim().length === 0);
  });
