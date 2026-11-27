import { describe, expect, it } from "vitest";

import { draft } from "~test/fixtures/workshop";

import { type Block, type Field } from "./types";
import { hasBlockingIssues, validateDraft } from "./validate";

const paragraph = (id: string, nb = "Hei", nn = "Hei", en = "Hi"): Block => ({
  type: "PARAGRAPH",
  id,
  text: [{ type: "TEXT", text: { NB: nb, NN: nn, EN: en }, fontType: "PLAIN" }],
});
const base = (outline: Block[]) => draft({ title: { NB: "T", NN: "T", EN: "T" }, outline });
const field = (id: string): Field => ({
  id,
  name: id,
  kind: "STRING",
  nullable: false,
  children: [],
  enumValues: [],
});

describe("validateDraft", () => {
  it("finds missing translations at their block while accepting complete drafts", () => {
    const issues = validateDraft(base([paragraph("p", "Hei", "", "Hi")]));
    expect(hasBlockingIssues(issues)).toBe(true);
    expect(issues.find((issue) => issue.blockId === "p")?.language).toBe("NN");
    expect(validateDraft(base([paragraph("p")]))).toEqual([]);
  });

  it("flags unknown references, references outside a repeat and repeats over non-lists", () => {
    const fields: Field[] = [field("name"), { ...field("rows"), kind: "LIST", children: [field("amount")] }];
    const value = {
      ...base([
        {
          type: "PARAGRAPH",
          id: "p",
          text: [
            { type: "FIELD", fieldId: "amount", formatter: "DEFAULT" },
            { type: "FIELD", fieldId: "missing", formatter: "DEFAULT" },
          ],
        },
        { type: "REPEAT", id: "bad", fieldId: "name", body: [] },
        {
          type: "REPEAT",
          id: "valid",
          fieldId: "rows",
          body: [
            { type: "PARAGRAPH", id: "inside", text: [{ type: "FIELD", fieldId: "amount", formatter: "DEFAULT" }] },
          ],
        },
      ]),
      fields,
    };
    const issues = validateDraft(value);
    expect(issues.filter((issue) => issue.blockId === "p")).toHaveLength(2);
    expect(issues.some((issue) => issue.blockId === "bad")).toBe(true);
    expect(issues.some((issue) => issue.blockId === "inside")).toBe(false);
  });

  it("detects duplicate IDs before building the field lookup", () => {
    const value = { ...base([]), fields: [field("same"), { ...field("same"), name: "other" }] };
    expect(validateDraft(value)).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ severity: "error", fieldId: "same", message: expect.stringContaining("ID") }),
      ]),
    );
  });

  it("requires the enclosing repeat before repeating over a nested list", () => {
    const fields: Field[] = [
      {
        ...field("outer"),
        kind: "LIST",
        children: [{ ...field("inner"), kind: "LIST", children: [field("amount")] }],
      },
    ];
    const inner: Block = {
      type: "REPEAT",
      id: "inner-repeat",
      fieldId: "inner",
      body: [{ type: "PARAGRAPH", id: "p", text: [{ type: "FIELD", fieldId: "amount", formatter: "DEFAULT" }] }],
    };
    const invalid = validateDraft({ ...base([inner]), fields });
    expect(invalid.some((issue) => issue.blockId === "inner-repeat")).toBe(true);
    expect(invalid.some((issue) => issue.blockId === "p")).toBe(true);
    expect(
      validateDraft({ ...base([{ type: "REPEAT", id: "outer-repeat", fieldId: "outer", body: [inner] }]), fields }),
    ).toEqual([]);
  });

  it("includes field fallbacks in translation validation", () => {
    const value = {
      ...base([
        {
          type: "PARAGRAPH",
          id: "p",
          text: [{ type: "FIELD", fieldId: "name", formatter: "DEFAULT", fallback: { NB: "Ukjent" } }],
        },
      ]),
      fields: [field("name")],
    };
    expect(
      validateDraft(value)
        .filter((issue) => issue.blockId === "p")
        .map((issue) => issue.language),
    ).toEqual(["NN", "EN"]);
  });

  it("detects duplicate block IDs and ragged tables", () => {
    const table: Block = { type: "TABLE", id: "t", header: [{ NB: "A", NN: "A", EN: "A" }], rows: [[[], []]] };
    const issues = validateDraft(base([paragraph("same"), paragraph("same"), table]));
    expect(issues.some((issue) => issue.message.includes("samme ID"))).toBe(true);
    expect(issues.some((issue) => issue.blockId === "t")).toBe(true);
  });
});
