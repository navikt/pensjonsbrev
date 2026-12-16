import { type SaksbehandlerValg } from "~/types/brev";
import { type FieldType } from "~/types/brevbakerTypes";

export const hasMissingEnumChoices = (specification: Record<string, FieldType>, values: SaksbehandlerValg) =>
  Object.entries(specification).some(([key, fieldType]) => {
    if (fieldType.type !== "enum") return false;
    const value = values[key];
    return value == null || (typeof value === "string" && value.trim().length === 0);
  });
