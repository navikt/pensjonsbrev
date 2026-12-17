import { describe, expect, it } from "vitest";

import { type FieldType } from "~/types/brevbakerTypes";

import { hasMissingEnumChoices } from "./validateTekstvalg";

describe("hasMissingEnumChoices", () => {
  const fields: [string, FieldType][] = [
    ["valg", { type: "enum", nullable: true, values: [{ value: "A" }] }],
    ["gruppe", { type: "object", nullable: false, typeName: "Gruppe" }],
    ["dato", { type: "scalar", nullable: false, kind: "DATE" }],
  ];

  it("requires a non-blank answer even for nullable enums", () => {
    expect(hasMissingEnumChoices(fields, {})).toBe(true);
    expect(hasMissingEnumChoices(fields, { valg: null })).toBe(true);
    expect(hasMissingEnumChoices(fields, { valg: " " })).toBe(true);
  });

  it("ignores unsupported fields once all top-level enums have answers", () => {
    expect(hasMissingEnumChoices(fields, { valg: "A" })).toBe(false);
  });
});
