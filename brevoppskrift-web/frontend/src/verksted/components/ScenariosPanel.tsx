import { Box, Button, Checkbox, HStack, Select, Textarea, TextField, VStack } from "@navikt/ds-react";
import { useState } from "react";

import { removeAt, replaceAt } from "../draftOps";
import { newId } from "../ids";
import { type Draft, type Field, type Scenario } from "../types";
import { useEditorAccess } from "./EditorContext";

type JsonValue = Scenario["values"][string];

function JsonInput({
  label,
  value,
  onChange,
}: {
  label: string;
  value: JsonValue | undefined;
  onChange: (v: JsonValue) => void;
}) {
  const { canEdit } = useEditorAccess();
  const [input, setInput] = useState<{ value: JsonValue | undefined; text: string; error?: string }>({
    value,
    text: JSON.stringify(value ?? null, null, 2),
  });
  if (input.value !== value) {
    setInput({ value, text: JSON.stringify(value ?? null, null, 2) });
  }
  return (
    <Textarea
      description="JSON. Bare syntetiske verdier, aldri persondata."
      error={input.error}
      label={label}
      onChange={(event) => {
        const text = event.target.value;
        try {
          const parsed = JSON.parse(text) as JsonValue;
          setInput({ value: parsed, text });
          onChange(parsed);
        } catch {
          setInput({ value, text, error: "Ugyldig JSON" });
        }
      }}
      readOnly={!canEdit}
      size="small"
      value={input.text}
    />
  );
}

function ValueInput({
  field,
  value,
  onChange,
}: {
  field: Field;
  value: JsonValue | undefined;
  onChange: (v: JsonValue) => void;
}) {
  const { canEdit } = useEditorAccess();
  const label = field.name;
  if (field.nullable && (value === undefined || value === null)) {
    return (
      <HStack align="center" gap="space-8">
        <span>{label}: ingen verdi</span>
        {canEdit ? (
          <Button onClick={() => onChange(defaultValue(field))} size="xsmall" variant="tertiary">
            Sett verdi for {label}
          </Button>
        ) : null}
      </HStack>
    );
  }
  const clear =
    field.nullable && canEdit ? (
      <Button onClick={() => onChange(null)} size="xsmall" variant="tertiary">
        Fjern verdi for {label}
      </Button>
    ) : null;
  switch (field.kind) {
    case "MONTH": {
      return (
        <HStack align="end" gap="space-8">
          <Select
            description="Måned som tall fra 1 til 12."
            disabled={!canEdit}
            label={label}
            onChange={(event) => onChange(Number(event.target.value))}
            size="small"
            value={String(value ?? "")}
          >
            <option disabled value="">
              Velg måned …
            </option>
            {Array.from({ length: 12 }, (_, index) => index + 1).map((month) => (
              <option key={month} value={month}>
                {month}
              </option>
            ))}
          </Select>
          {clear}
        </HStack>
      );
    }
    case "BOOLEAN": {
      return (
        <HStack align="center" gap="space-8">
          <Checkbox
            checked={value === true}
            disabled={!canEdit}
            onChange={(e) => onChange(e.target.checked)}
            size="small"
          >
            {label}
          </Checkbox>
          {clear}
        </HStack>
      );
    }
    case "ENUM": {
      return (
        <HStack align="end" gap="space-8">
          <Select
            disabled={!canEdit}
            label={label}
            onChange={(e) => onChange(e.target.value)}
            size="small"
            value={String(value ?? "")}
          >
            <option value="">Velg …</option>
            {field.enumValues
              .filter((v) => v.trim() !== "")
              .map((v) => (
                <option key={v} value={v}>
                  {v}
                </option>
              ))}
          </Select>
          {clear}
        </HStack>
      );
    }
    case "OBJECT":
    case "LIST": {
      return (
        <VStack gap="space-8">
          <JsonInput label={label} onChange={onChange} value={value} />
          {clear}
        </VStack>
      );
    }
    default: {
      const numeric = ["NUMBER", "DOUBLE", "PERCENT", "YEAR"].includes(field.kind);
      const type = numeric ? "number" : "text";
      const hint = field.kind === "DATE" ? "ÅÅÅÅ-MM-DD" : undefined;
      return (
        <HStack align="end" gap="space-8">
          <TextField
            description={hint}
            label={label}
            onChange={(e) => onChange(numeric ? (e.target.value === "" ? 0 : Number(e.target.value)) : e.target.value)}
            readOnly={!canEdit}
            size="small"
            type={type}
            value={String(value ?? "")}
          />
          {clear}
        </HStack>
      );
    }
  }
}

function defaultValue(field: Field): JsonValue {
  switch (field.kind) {
    case "MONTH": {
      return 1;
    }
    case "BOOLEAN": {
      return false;
    }
    case "NUMBER":
    case "DOUBLE":
    case "PERCENT":
    case "YEAR": {
      return 0;
    }
    case "OBJECT": {
      return {};
    }
    case "LIST": {
      return [];
    }
    default: {
      return "";
    }
  }
}

export function ScenariosPanel({
  draft,
  onChange,
  selectedId,
  onSelect,
}: {
  draft: Draft;
  onChange: (next: Draft) => void;
  selectedId: string | undefined;
  onSelect: (id: string | undefined) => void;
}) {
  const { canEdit } = useEditorAccess();
  const scenarios = draft.scenarios ?? [];
  const selected = scenarios.find((s) => s.id === selectedId);
  const hasComments = selected !== undefined && draft.comments.some((comment) => comment.scenarioId === selected.id);
  const update = (scenario: Scenario) =>
    onChange({ ...draft, scenarios: replaceAt(scenarios, scenarios.indexOf(selected as Scenario), scenario) });

  const add = () => {
    const scenario: Scenario = {
      id: newId(),
      name: `Scenario ${scenarios.length + 1}`,
      values: {},
      choices: Object.fromEntries(draft.choices.map((choice) => [choice.id, false])),
    };
    for (const field of draft.fields) {
      if (!field.nullable) {
        scenario.values[field.id] = defaultValue(field);
      }
    }
    onChange({ ...draft, scenarios: [...scenarios, scenario] });
    onSelect(scenario.id);
  };

  return (
    <VStack gap="space-12">
      <span>Syntetiske testdata. Bruk aldri ekte person- eller saksopplysninger.</span>
      <HStack align="end" gap="space-8">
        <Select
          label="Scenario"
          onChange={(event) => onSelect(event.target.value || undefined)}
          size="small"
          value={selectedId ?? ""}
        >
          <option value="">Ingen scenario</option>
          {scenarios.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </Select>
        {canEdit ? (
          <Button onClick={add} size="small" variant="secondary">
            Nytt scenario
          </Button>
        ) : null}
      </HStack>
      {selected ? (
        <Box borderColor="neutral-subtle" borderRadius="4" borderWidth="1" padding="space-12">
          <VStack gap="space-12">
            <TextField
              label="Navn på scenario"
              onChange={(event) => update({ ...selected, name: event.target.value })}
              readOnly={!canEdit}
              size="small"
              value={selected.name}
            />
            {draft.fields.length === 0 ? <span>Malen har ingen datafelt.</span> : null}
            {draft.fields.map((field) => (
              <ValueInput
                field={field}
                key={`${selected.id}:${field.id}`}
                onChange={(value) => {
                  update({ ...selected, values: { ...selected.values, [field.id]: value } });
                }}
                value={selected.values[field.id]}
              />
            ))}
            {draft.choices.map((choice) => (
              <Checkbox
                checked={selected.choices[choice.id] ?? false}
                disabled={!canEdit}
                key={choice.id}
                onChange={(event) =>
                  update({ ...selected, choices: { ...selected.choices, [choice.id]: event.target.checked } })
                }
                size="small"
              >
                Valg: {choice.name}
              </Checkbox>
            ))}
            {canEdit ? (
              <div>
                <Button
                  data-color="danger"
                  disabled={hasComments}
                  onClick={() => {
                    onChange({ ...draft, scenarios: removeAt(scenarios, scenarios.indexOf(selected)) });
                    onSelect(undefined);
                  }}
                  size="xsmall"
                  variant="tertiary"
                >
                  Slett scenario
                </Button>
                {hasComments ? <p>Scenarioet kan ikke slettes fordi det er knyttet til kommentarer.</p> : null}
              </div>
            ) : null}
          </VStack>
        </Box>
      ) : null}
    </VStack>
  );
}
