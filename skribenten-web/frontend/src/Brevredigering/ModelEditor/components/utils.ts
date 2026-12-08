import { type FieldType, type TEnum, type TScalar } from "~/types/brevbakerTypes";

export type EditableScalar = TScalar & { kind: "BOOLEAN" | "NUMBER" | "STRING" };
export type EditableField = TEnum | EditableScalar;

export const isEditableField = (field: FieldType): field is EditableField =>
  field.type === "enum" ||
  (field.type === "scalar" && (field.kind === "BOOLEAN" || field.kind === "NUMBER" || field.kind === "STRING"));

export const isBooleanField = (field: FieldType) => field.type === "scalar" && field.kind === "BOOLEAN";
