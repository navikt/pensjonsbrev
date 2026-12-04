import { describe, expect, it } from "vitest";

import { type FieldType, type ObjectTypeSpecifications } from "~/types/brevbakerTypes";

import { hasMissingNestedEnumChoices } from "./validateTekstvalg";

const object = (typeName: string, nullable: boolean) => ({ type: "object", typeName, nullable }) as FieldType;
const choice = (nullable: boolean) => ({ type: "enum", nullable, values: [] }) as FieldType;

describe("hasMissingNestedEnumChoices", () => {
  const fields = { group: object("Group", false), optional: object("Optional", true) };
  const types: ObjectTypeSpecifications = {
    Group: {
      choice: choice(true),
      deeper: object("Deeper", false),
      nestedOptional: object("Optional", true),
    },
    Deeper: { choice: choice(false) },
    Optional: { choice: choice(true) },
  };
  const complete = { group: { choice: "A", deeper: { choice: "B" } } };

  it("checks nullable and non-nullable enums through multiple object levels", () => {
    expect(hasMissingNestedEnumChoices(fields, {}, types)).toBe(true);
    expect(hasMissingNestedEnumChoices(fields, { group: { deeper: { choice: "B" } } }, types)).toBe(true);
    expect(hasMissingNestedEnumChoices(fields, { group: { choice: "A", deeper: {} } }, types)).toBe(true);
    expect(hasMissingNestedEnumChoices(fields, complete, types)).toBe(false);
  });

  it("requires choices in active optional objects, but not inactive ones", () => {
    expect(hasMissingNestedEnumChoices(fields, { ...complete, optional: null }, types)).toBe(false);
    expect(hasMissingNestedEnumChoices(fields, { ...complete, optional: {} }, types)).toBe(true);
    expect(hasMissingNestedEnumChoices(fields, { ...complete, optional: { choice: "C" } }, types)).toBe(false);
    expect(hasMissingNestedEnumChoices(fields, { group: { ...complete.group, nestedOptional: {} } }, types)).toBe(true);
    expect(
      hasMissingNestedEnumChoices(fields, { group: { ...complete.group, nestedOptional: { choice: "C" } } }, types),
    ).toBe(false);
  });

  it("fails closed for missing, invalid or cyclic object specifications", () => {
    expect(() => hasMissingNestedEnumChoices({ group: object("Missing", false) }, {}, types)).toThrow();
    expect(() => hasMissingNestedEnumChoices(fields, { group: "invalid" }, types)).toThrow();
    expect(() =>
      hasMissingNestedEnumChoices({ group: object("Cycle", false) }, {}, { Cycle: { next: object("Cycle", false) } }),
    ).toThrow();
  });
});
