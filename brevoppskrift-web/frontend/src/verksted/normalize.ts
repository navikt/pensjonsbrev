import { type components } from "./api-types";
import { type Attachment, type Block, type Draft, type Field, type Inline } from "./types";

type Schemas = components["schemas"];

function inline(value: Schemas["Inline"]): Inline {
  switch (value.type) {
    case "TEXT":
      return { ...value, fontType: value.fontType ?? "PLAIN" };
    case "FIELD":
      return { ...value, formatter: value.formatter ?? "DEFAULT" };
    case "CONDITIONAL":
      return { ...value, ifTrue: value.ifTrue.map(inline), ifFalse: value.ifFalse.map(inline) };
    default:
      return value;
  }
}

function block(value: Schemas["Block"]): Block {
  switch (value.type) {
    case "HEADING":
    case "PARAGRAPH":
      return { ...value, text: value.text.map(inline) };
    case "ITEM_LIST":
      return { ...value, items: value.items.map((item) => item.map(inline)) };
    case "TABLE":
      return { ...value, rows: value.rows.map((row) => row.map((cell) => cell.map(inline))) };
    case "CONDITIONAL":
      return { ...value, ifTrue: value.ifTrue.map(block), ifFalse: (value.ifFalse ?? []).map(block) };
    case "REPEAT":
      return { ...value, body: value.body.map(block) };
    default:
      return value;
  }
}

function field(value: Schemas["DataField"]): Field {
  return {
    ...value,
    nullable: value.nullable ?? false,
    children: (value.children ?? []).map(field),
    enumValues: value.enumValues ?? [],
  };
}

export function normalizeDraft(value: Schemas["Draft"]): Draft {
  return {
    ...value,
    fields: (value.fields ?? []).map(field),
    choices: value.choices ?? [],
    outline: (value.outline ?? []).map(block),
    scenarios: (value.scenarios ?? []).map((scenario) => ({ ...scenario, choices: scenario.choices ?? {} })),
    comments: (value.comments ?? []).map((comment) => ({
      ...comment,
      replies: comment.replies ?? [],
      states: comment.states ?? [],
    })),
    baseline: value.baseline ? { ...value.baseline, draft: normalizeDraft(value.baseline.draft) } : value.baseline,
    attachments: (value.attachments ?? []).map(
      (attachment): Attachment => ({ ...attachment, draft: normalizeDraft(attachment.draft) }),
    ),
  };
}
