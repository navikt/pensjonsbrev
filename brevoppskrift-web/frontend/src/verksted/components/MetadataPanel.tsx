import { Checkbox, CheckboxGroup, Select, TextField, VStack } from "@navikt/ds-react";

import { collectTranslations, languagesWithContent } from "../draftOps";
import { type Draft, type DraftType, LANGUAGE_LABELS, LANGUAGES, type Language, type TargetModule } from "../types";
import { type OnChange, useEditorAccess } from "./EditorContext";
import { TranslationsField } from "./TranslationsField";

const TYPE_LABELS: Record<DraftType, string> = {
  AUTOBREV: "Autobrev",
  REDIGERBAR: "Redigerbart brev",
  VEDLEGG: "Vedlegg",
};
const MODULE_LABELS: Record<TargetModule, string> = {
  UFOERE: "Uføre",
  PENSJON: "Pensjon",
  ALDER: "Alder",
  PLANLEGGE_PENSJON: "Planlegge pensjon",
};

export function MetadataPanel({ draft, onChange }: { draft: Draft; onChange: OnChange<Draft> }) {
  const { canEditStructure: canEdit } = useEditorAccess();
  const used = languagesWithContent(draft);
  const setMeta = (patch: Partial<Draft["metadata"]>, group?: string) =>
    onChange({ ...draft, metadata: { ...draft.metadata, ...patch } }, group);
  return (
    <VStack gap="space-16">
      <TextField
        label="Navn"
        onChange={(event) => {
          setMeta({ name: event.target.value }, "metadata-name");
        }}
        readOnly={!canEdit}
        size="small"
        value={draft.metadata.name}
      />
      <TranslationsField
        label="Tittel"
        onChange={(title, group) => onChange({ ...draft, title }, group)}
        value={draft.title}
      />
      <Select
        disabled={!canEdit}
        label="Brevtype"
        onChange={(event) => setMeta({ type: event.target.value as DraftType })}
        size="small"
        value={draft.metadata.type}
      >
        {Object.entries(TYPE_LABELS).map(([value, label]) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </Select>
      <Select
        disabled={!canEdit}
        label="Målmodul"
        onChange={(event) => setMeta({ targetModule: event.target.value as TargetModule })}
        size="small"
        value={draft.metadata.targetModule}
      >
        {Object.entries(MODULE_LABELS).map(([value, label]) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </Select>
      <CheckboxGroup
        description="Et språk med innhold kan ikke fjernes, siden det ville slette oversettelser."
        legend="Språk"
        onChange={(values: Language[]) => {
          if (
            !canEdit ||
            values.length === 0 ||
            draft.metadata.languages.some((language) => !values.includes(language) && used.has(language))
          )
            return;
          const languages = LANGUAGES.filter((language) => values.includes(language));
          const next = {
            ...draft,
            metadata: { ...draft.metadata, languages },
            title: { ...draft.title },
            choices: structuredClone(draft.choices),
            outline: structuredClone(draft.outline),
          };
          for (const { t } of collectTranslations(next)) {
            for (const language of LANGUAGES) {
              if (!languages.includes(language)) delete t[language];
            }
            for (const language of languages) t[language] ??= "";
          }
          onChange(next);
        }}
        size="small"
        value={draft.metadata.languages}
      >
        {LANGUAGES.map((language) => (
          <Checkbox
            disabled={
              !canEdit ||
              (draft.metadata.languages.includes(language) &&
                (used.has(language) || draft.metadata.languages.length === 1))
            }
            key={language}
            value={language}
          >
            {LANGUAGE_LABELS[language]} ({language})
          </Checkbox>
        ))}
      </CheckboxGroup>
      {draft.source ? (
        <dl>
          <dt>Kilde</dt>
          <dd>
            {draft.source.id} @ {draft.source.commit.slice(0, 10)}
          </dd>
        </dl>
      ) : null}
    </VStack>
  );
}
