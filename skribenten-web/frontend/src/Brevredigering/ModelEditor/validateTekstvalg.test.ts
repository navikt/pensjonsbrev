import { describe, expect, it } from "vitest";

import { type FieldType } from "~/types/brevbakerTypes";

import { findMissingEnumChoices } from "./validateTekstvalg";

describe("findMissingEnumChoices", () => {
  const fields: [string, FieldType][] = [
    ["valg", { type: "enum", nullable: true, values: [{ value: "A" }] }],
    ["gruppe", { type: "object", nullable: false, typeName: "Gruppe" }],
    ["dato", { type: "scalar", nullable: false, kind: "DATE" }],
  ];

  it("requires a non-blank answer even for nullable enums", () => {
    expect(findMissingEnumChoices(fields, {})).toEqual(["valg"]);
    expect(findMissingEnumChoices(fields, { valg: null })).toEqual(["valg"]);
    expect(findMissingEnumChoices(fields, { valg: " " })).toEqual(["valg"]);
  });

  it("treats a value that is no longer one of the alternatives as missing", () => {
    expect(findMissingEnumChoices(fields, { valg: "B" })).toEqual(["valg"]);
  });

  it("ignores unsupported fields once all top-level enums have answers", () => {
    expect(findMissingEnumChoices(fields, { valg: "A" })).toEqual([]);
  });
});
