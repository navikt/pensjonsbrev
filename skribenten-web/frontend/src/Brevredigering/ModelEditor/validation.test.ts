import { describe, expect, it } from "vitest";

import { hasInvalidNumber, numberRules } from "./validation";

describe("number validation", () => {
  it("allows empty nullable values and the maximum Int", () => {
    expect(numberRules.validate(null)).toBe(true);
    expect(numberRules.validate("")).toBe(true);
    expect(numberRules.validate("2147483647")).toBe(true);
    expect(hasInvalidNumber(["value"], { value: "2147483647" })).toBe(false);
  });

  it("rejects values above the maximum Int for validation and autosave", () => {
    expect(numberRules.validate("2147483648")).toBe("Må være et heltall mellom 0 og 2 147 483 647");
    expect(hasInvalidNumber(["value"], { value: "2147483648" })).toBe(true);
  });
});
