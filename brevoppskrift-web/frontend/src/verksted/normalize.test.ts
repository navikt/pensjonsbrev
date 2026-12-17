import { describe, expect, it } from "vitest";

import { type components } from "./api-types";
import { normalizeDraft } from "./normalize";

type WireDraft = components["schemas"]["Draft"];
const minimal: WireDraft = {
  formatVersion: 1,
  metadata: { name: "Mal", type: "AUTOBREV", targetModule: "UFOERE", languages: ["NB", "NN"] },
  title: { NB: "Tittel" },
};

describe("normalizeDraft", () => {
  it("fills omitted defaults without inventing translations or changing the wire value", () => {
    const wire: WireDraft = {
      ...minimal,
      fields: [
        { id: "object", name: "person", kind: "OBJECT", children: [{ id: "name", name: "navn", kind: "STRING" }] },
      ],
      scenarios: [{ id: "s", name: "Scenario", values: { nullable: null, children: [false, { choices: null }] } }],
      comments: [{ id: "c", anchor: { type: "DOCUMENT" }, text: "Kommentar" }],
      attachments: [{ id: "a", revision: 2, draft: minimal }],
      baseline: { kind: "APPROVED", draft: minimal },
    };
    const before = structuredClone(wire);
    const normalized = normalizeDraft(wire);
    expect(normalized.fields[0].children[0]).toMatchObject({ nullable: false, children: [], enumValues: [] });
    expect(normalized.title).toEqual({ NB: "Tittel" });
    expect(normalized.scenarios[0]).toEqual({ ...wire.scenarios![0], choices: {} });
    expect(normalized.comments[0]).toMatchObject({ replies: [], states: [] });
    expect(normalized.attachments[0].draft.outline).toEqual([]);
    expect(normalized.baseline?.draft.fields).toEqual([]);
    expect(wire).toEqual(before);
    const assignable: WireDraft = normalized;
    expect(normalizeDraft(assignable)).toEqual(normalized);
  });

  it("normalizes nested blocks, lists, table cells and inline branches without losing locked bindings", () => {
    const normalized = normalizeDraft({
      ...minimal,
      outline: [
        {
          type: "CONDITIONAL",
          id: "conditional",
          predicate: { type: "CHOICE", choiceId: "choice", value: false },
          ifTrue: [
            {
              type: "REPEAT",
              id: "repeat",
              fieldId: "rows",
              body: [
                {
                  type: "TABLE",
                  id: "table",
                  header: [{ NN: "Kolonne" }],
                  rows: [[[{ type: "TEXT", text: { NN: "Celle" } }]]],
                },
              ],
            },
            { type: "ITEM_LIST", id: "list", numbered: false, items: [[{ type: "FIELD", fieldId: "name" }]] },
            {
              type: "PARAGRAPH",
              id: "paragraph",
              text: [
                {
                  type: "CONDITIONAL",
                  predicate: { type: "IS_NOT_NULL", fieldId: "name" },
                  ifTrue: [{ type: "FIELD", fieldId: "name" }],
                  ifFalse: [{ type: "TEXT", text: { NB: "Fallback" }, fontType: "BOLD" }],
                },
              ],
            },
          ],
        },
        { type: "LOCKED_SOURCE", id: "locked", bindingId: "binding" },
      ],
    });
    expect(normalized.outline[0]).toMatchObject({
      ifFalse: [],
      ifTrue: [
        { body: [{ header: [{ NN: "Kolonne" }], rows: [[[{ fontType: "PLAIN" }]]] }] },
        { numbered: false, items: [[{ formatter: "DEFAULT" }]] },
        { text: [{ ifTrue: [{ formatter: "DEFAULT" }], ifFalse: [{ fontType: "BOLD" }] }] },
      ],
    });
    expect(normalized.outline[1]).toEqual({ type: "LOCKED_SOURCE", id: "locked", bindingId: "binding" });
  });
});
