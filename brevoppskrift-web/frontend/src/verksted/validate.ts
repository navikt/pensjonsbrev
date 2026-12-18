import {
  allFields,
  collectTranslations,
  enterRepeatScope,
  type FieldInfo,
  flattenBlocks,
  indexFields,
  inlineSequences,
  isCompatibleAttachmentBinding,
  predicateRefs,
  walkInlines,
} from "./draftOps";
import { type Draft, type Inline, type Predicate } from "./types";

export type ValidationIssue = {
  key: string;
  severity: "error" | "warning";
  message: string;
  blockId?: string;
  fieldId?: string;
  choiceId?: string;
  language?: string;
};

/**
 * Rask klientvalidering som viser feil ved kilden. Serveren er autoritativ;
 * dette er ingen tillitsgrense og erstatter ikke generatorens diagnostikk.
 */
export function validateDraft(draft: Draft): ValidationIssue[] {
  const issues: ValidationIssue[] = [];
  const add = (issue: Omit<ValidationIssue, "key">) =>
    issues.push({ ...issue, key: `${issues.length}:${issue.message}` });
  const languages = draft.metadata.languages;
  const index = indexFields(draft.fields);
  const choiceIds = new Set(draft.choices.map((c) => c.id));

  if (draft.metadata.name.trim() === "") {
    add({ severity: "error", message: "Malen mangler navn." });
  }
  if (languages.length === 0) {
    add({ severity: "error", message: "Malen må ha minst ett språk." });
  }

  for (const { where, blockId, choiceId, t, requireText } of collectTranslations(draft)) {
    for (const language of languages) {
      if (t[language] === undefined || (requireText && t[language].trim() === "")) {
        add({
          severity: "error",
          message: `${where} mangler tekst på ${language}.`,
          blockId,
          choiceId,
          language,
        });
      }
    }
    for (const language of Object.keys(t).filter((language) => !languages.some((selected) => selected === language))) {
      add({
        severity: "error",
        message: `${where} har tekst på et språk som ikke er valgt: ${language}.`,
        blockId,
        choiceId,
        language,
      });
    }
  }

  const seenFieldIds = new Set<string>();
  for (const field of allFields(draft.fields)) {
    if (seenFieldIds.has(field.id)) {
      add({ severity: "error", message: `Duplisert felt-ID for «${field.name}».`, fieldId: field.id });
    }
    seenFieldIds.add(field.id);
  }
  const seenNames = new Map<string, string>();
  for (const [id, info] of index) {
    if (!/^[a-zA-Z_][a-zA-Z0-9_]*$/.test(info.field.name)) {
      add({ severity: "error", message: `Feltnavnet «${info.field.name}» er ikke et gyldig navn.`, fieldId: id });
    }
    const parentPath = info.path.slice(0, Math.max(0, info.path.lastIndexOf(".")));
    const siblingKey = `${parentPath}/${info.field.name}`;
    if (seenNames.has(siblingKey)) {
      add({ severity: "error", message: `Duplisert feltnavn «${info.path}».`, fieldId: id });
    }
    seenNames.set(siblingKey, id);
    if (info.field.kind === "ENUM" && info.field.enumValues.filter((v) => v.trim() !== "").length === 0) {
      add({ severity: "error", message: `Enum-feltet «${info.path}» mangler verdier.`, fieldId: id });
    }
    if (info.field.kind === "LIST" && info.field.children.length === 0) {
      add({ severity: "warning", message: `Listefeltet «${info.path}» har ingen delfelt.`, fieldId: id });
    }
  }

  const checkPredicate = (predicate: Predicate, blockId: string | undefined, repeatLists: string[]) => {
    const refs = predicateRefs(predicate);
    for (const fieldId of refs.fieldIds) {
      checkFieldRef(fieldId, blockId, repeatLists, "Vilkår");
    }
    for (const choiceId of refs.choiceIds) {
      if (!choiceIds.has(choiceId)) {
        add({ severity: "error", message: "Vilkåret peker på et valg som ikke finnes.", blockId });
      }
    }
  };

  const checkFieldRef = (fieldId: string, blockId: string | undefined, repeatLists: string[], what: string) => {
    const info: FieldInfo | undefined = index.get(fieldId);
    if (!info) {
      add({ severity: "error", message: `${what} peker på et felt som ikke finnes eller ikke er valgt.`, blockId });
    } else if (!info.listAncestorIds.every((id) => repeatLists.includes(id))) {
      add({
        severity: "error",
        message: `${what} bruker «${info.path}» utenfor en gjentakelse over listen.`,
        blockId,
        fieldId,
      });
    }
  };

  const checkInlines = (inlines: readonly Inline[], blockId: string, repeatLists: string[]) =>
    walkInlines(inlines, (inline) => {
      if (inline.type === "FIELD") {
        checkFieldRef(inline.fieldId, blockId, repeatLists, "Variabel");
      } else if (inline.type === "CONDITIONAL") {
        checkPredicate(inline.predicate, blockId, repeatLists);
      }
    });

  const walk = (blocks: Draft["outline"], repeatLists: string[]) => {
    for (const block of blocks) {
      for (const sequence of inlineSequences(block)) {
        checkInlines(sequence, block.id, repeatLists);
      }
      if (block.type === "TABLE") {
        if (block.rows.some((row) => row.length !== block.header.length)) {
          add({ severity: "error", message: "Tabellen har rader med feil antall celler.", blockId: block.id });
        }
      }
      if (block.type === "CONDITIONAL") {
        checkPredicate(block.predicate, block.id, repeatLists);
        walk(block.ifTrue, repeatLists);
        walk(block.ifFalse, repeatLists);
      } else if (block.type === "REPEAT") {
        checkFieldRef(block.fieldId, block.id, repeatLists, "Gjentakelse");
        const info = index.get(block.fieldId);
        if (info?.field.kind === "LIST") {
          walk(block.body, enterRepeatScope(index, repeatLists, block.fieldId));
        } else {
          add({ severity: "error", message: "Gjentakelsen må peke på et listefelt.", blockId: block.id });
          walk(block.body, repeatLists);
        }
      }
    }
  };
  walk(draft.outline, []);

  const seenBlockIds = new Set<string>();
  for (const { block } of flattenBlocks(draft.outline)) {
    if (seenBlockIds.has(block.id)) {
      add({ severity: "error", message: "To blokker har samme ID.", blockId: block.id });
    }
    seenBlockIds.add(block.id);
  }

  for (const attachment of draft.attachments) {
    if (!isCompatibleAttachmentBinding(draft.fields, attachment.fieldId, attachment.draft)) {
      const binding = attachment.fieldId ? index.get(attachment.fieldId) : undefined;
      add({
        severity: "error",
        message: binding
          ? `Vedlegget «${attachment.draft.metadata.name}» er knyttet til «${binding.path}», som ikke lenger har samme feltnavn, typer, nullbarhet og enumverdier som vedleggets datafelt.`
          : `Vedlegget «${attachment.draft.metadata.name}» er knyttet til et datafelt som ikke finnes.`,
        fieldId: binding ? (attachment.fieldId ?? undefined) : undefined,
      });
    }
  }

  return issues;
}

export function issuesForBlock(issues: readonly ValidationIssue[], blockId: string): ValidationIssue[] {
  return issues.filter((issue) => issue.blockId === blockId);
}

export function hasBlockingIssues(issues: readonly ValidationIssue[]): boolean {
  return issues.some((issue) => issue.severity === "error");
}
