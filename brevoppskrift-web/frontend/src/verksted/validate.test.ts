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
    const missing: Block = {
      type: "PARAGRAPH",
      id: "p",
      text: [{ type: "TEXT", text: { NB: "Hei", EN: "Hi" }, fontType: "PLAIN" }],
    };
    const issues = validateDraft(base([missing]));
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

  it("allows blank text and fallback values but requires nonblank titles, prompts and headers", () => {
    const value = {
      ...base([
        {
          type: "PARAGRAPH",
          id: "p",
          text: [
            { type: "TEXT", text: { NB: " ", NN: "", EN: "\n" }, fontType: "PLAIN" },
            { type: "FIELD", fieldId: "name", formatter: "DEFAULT", fallback: { NB: "", NN: "", EN: "" } },
          ],
        },
      ]),
      fields: [field("name")],
    };
    expect(validateDraft(value)).toEqual([]);
    value.title.NB = " ";
    expect(validateDraft(value)).toEqual([expect.objectContaining({ language: "NB", severity: "error" })]);
    expect(
      validateDraft({ ...base([]), choices: [{ id: "c", name: "choice", prompt: { NB: "", NN: "T", EN: "T" } }] }),
    ).toEqual([expect.objectContaining({ choiceId: "c", severity: "error" })]);
    expect(validateDraft(base([{ type: "TABLE", id: "t", header: [{ NB: "", NN: "T", EN: "T" }], rows: [] }]))).toEqual(
      [expect.objectContaining({ blockId: "t", severity: "error" })],
    );
  });

  it("resets descendant bindings when repeating a parent list again", () => {
    const fields: Field[] = [
      {
        ...field("rows"),
        kind: "LIST",
        children: [{ ...field("children"), kind: "LIST", children: [field("value")] }],
      },
    ];
    const read: Block = {
      type: "PARAGRAPH",
      id: "p",
      text: [{ type: "FIELD", fieldId: "value", formatter: "DEFAULT" }],
    };
    const outerAgain: Block = { type: "REPEAT", id: "again", fieldId: "rows", body: [read] };
    const outline: Block[] = [
      {
        type: "REPEAT",
        id: "outer",
        fieldId: "rows",
        body: [{ type: "REPEAT", id: "inner", fieldId: "children", body: [outerAgain] }],
      },
    ];
    expect(validateDraft({ ...base(outline), fields })).toEqual([
      expect.objectContaining({ blockId: "p", fieldId: "value" }),
    ]);
    outerAgain.body = [{ type: "REPEAT", id: "fresh", fieldId: "children", body: [read] }];
    expect(validateDraft({ ...base(outline), fields })).toEqual([]);
  });

  it("reports each unselected translation key once", () => {
    const value = base([]);
    value.metadata.languages = ["NB", "NN"];
    expect(validateDraft(value)).toEqual([expect.objectContaining({ language: "EN" })]);
  });

  it("detects duplicate block IDs and ragged tables", () => {
    const table: Block = { type: "TABLE", id: "t", header: [{ NB: "A", NN: "A", EN: "A" }], rows: [[[], []]] };
    const issues = validateDraft(base([paragraph("same"), paragraph("same"), table]));
    expect(issues.some((issue) => issue.message.includes("samme ID"))).toBe(true);
    expect(issues.some((issue) => issue.blockId === "t")).toBe(true);
  });

  it("reports an attachment binding at the field once the bound object no longer matches", () => {
    const attachmentDraft = draft({ metadata: { ...draft().metadata, type: "VEDLEGG" }, fields: [field("amount")] });
    const bound = (children: Field[]) =>
      validateDraft({
        ...base([paragraph("p")]),
        fields: [{ ...field("data"), kind: "OBJECT", children }],
        attachments: [{ id: "a", revision: 1, draft: attachmentDraft, fieldId: "data" }],
      });
    expect(bound([field("amount")])).toEqual([]);
    const renamed = bound([{ ...field("amount"), name: "belop" }]).find((issue) => issue.fieldId === "data");
    expect(renamed?.severity).toBe("error");
    expect(bound([{ ...field("amount"), nullable: true }]).some((issue) => issue.fieldId === "data")).toBe(true);
  });
});
