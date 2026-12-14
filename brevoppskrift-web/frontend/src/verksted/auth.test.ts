import { describe, expect, it } from "vitest";

import { workshopLoginUrl } from "./auth";

describe("passive workshop login links", () => {
  it.each(["/arbeidsutkast", "/opprett", "/arbeidsutkast/test?language=NN#innhold"])("returns to %s", (href) => {
    expect(workshopLoginUrl(href)).toBe(`/oauth2/login?redirect=${encodeURIComponent(href)}`);
  });
  it.each(["https://other.invalid/arbeidsutkast", "//other.invalid/opprett", "/templates", "http://["])(
    "rejects foreign or invalid destination %s",
    (href) => expect(workshopLoginUrl(href)).toBe("/oauth2/login?redirect=%2Farbeidsutkast"),
  );
});
