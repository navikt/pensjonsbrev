import { type FieldType, type TEnum, type TScalar } from "~/types/brevbakerTypes";

export type EditableScalar = TScalar & { kind: "BOOLEAN" | "NUMBER" | "STRING" };
export type EditableField = TEnum | EditableScalar;

export const isEditableField = (field: FieldType): field is EditableField =>
  field.type === "enum" ||
  (field.type === "scalar" && (field.kind === "BOOLEAN" || field.kind === "NUMBER" || field.kind === "STRING"));

export function convertFieldToReadableLabel(field: string) {
  const lastFragment = field.split(".").at(-1) ?? "";
  return norskeTegn(capitalizeAsSentence(splitWords(lastFragment)));
}

const reAcronym = /^[A-ZÆØÅ][A-Z0-9ÆØÅ]+$/;
function capitalizeAsSentence(str: string) {
  return str
    .split(" ")
    .map((value, index) => {
      if (reAcronym.test(value)) {
        return value;
      } else if (index === 0) {
        return value.length > 0 ? value[0].toUpperCase() + value.slice(1) : value;
      } else {
        return value.length > 0 ? value[0].toLowerCase() + value.slice(1) : value;
      }
    })
    .reduce((previous, current) => `${previous} ${current}`);
}

const reWords = /^[a-zæøå][a-z0-9æøå]+|[A-ZÆØÅ][a-z0-9æøå]+|[A-ZÆØÅ]([A-Z0-9ÆØÅ][^a-zæøå])+/g;
function splitWords(str: string) {
  const words = str.match(reWords) ?? [];
  return words.reduce((previous, current) => `${previous} ${current}`);
}

function norskeTegn(str: string) {
  return str
    .replaceAll("Ae", "Æ")
    .replaceAll("ae", "æ")
    .replaceAll("Oe", "Ø")
    .replaceAll("oe", "ø")
    .replaceAll("Aa", "Å")
    .replaceAll("aa", "å");
}

export const isBooleanField = (field: FieldType) => field.type === "scalar" && field.kind === "BOOLEAN";
