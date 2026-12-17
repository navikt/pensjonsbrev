import { describe, expect, it } from "vitest";

import { buildAiRequest, isSuggestionStale, validateSuggestion } from "./aiSuggestion";
import { type Inline } from "./types";

const inline: Extract<Inline, { type: "TEXT" }> = {
  type: "TEXT",
  fontType: "PLAIN",
  text: { NB: "En tekst", NN: "Ein tekst", EN: "Some text" },
};

describe("AI proposal validation", () => {
  it.each([
    [" Du får ", " Du får ", "\tForslag\n", " Forslag "],
    ["  Du får\n", "", "Forslag", "  Forslag\n"],
    ["Du får ", "Du får", "Forslag ", "Forslag"],
  ])(
    "preserves segment boundaries from the target or new translation source",
    (sourceText, targetBefore, response, expected) => {
      expect(
        validateSuggestion(
          {
            kind: "nynorsk",
            sourceLanguage: "NB",
            sourceText,
            targetLanguage: "NN",
            targetBefore,
            activeLanguage: "NB",
          },
          response,
        ),
      ).toBe(expected);
    },
  );
  it("requires a supported nonempty source and enabled target language", () => {
    expect(buildAiRequest("nynorsk", inline, "NB", ["NB"])).toHaveProperty("error");
    expect(buildAiRequest("nynorsk", { ...inline, text: { NB: " " } }, "NB", ["NB", "NN"])).toHaveProperty("error");
    expect(buildAiRequest("klarsprak", { ...inline, text: {} }, "EN", ["EN"])).toHaveProperty("error");
  });

  it("rejects empty, nontext, control characters and oversized responses", () => {
    const request = buildAiRequest("klarsprak", inline, "NB", ["NB", "NN"]);
    if ("error" in request) throw new Error(request.error);
    for (const response of [null, 4, "", " ", "bad\u0000text", "x".repeat(2001)]) {
      expect(validateSuggestion(request, response)).toBeUndefined();
    }
    expect(validateSuggestion(request, "  Første\nAndre  ")).toBe("Første\nAndre");
  });

  it("detects source, target or language changes before accepting a translation", () => {
    const request = buildAiRequest("nynorsk", inline, "NB", ["NB", "NN"]);
    if ("error" in request) throw new Error(request.error);
    expect(isSuggestionStale(inline, request, "NB")).toBe(false);
    expect(isSuggestionStale(inline, request, "NN")).toBe(true);
    expect(isSuggestionStale({ ...inline, text: { ...inline.text, NB: "Endret" } }, request, "NB")).toBe(true);
    expect(isSuggestionStale({ ...inline, text: { ...inline.text, NN: "Endra" } }, request, "NB")).toBe(true);
  });
});
