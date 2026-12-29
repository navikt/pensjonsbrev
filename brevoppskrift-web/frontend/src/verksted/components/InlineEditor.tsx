import { ScissorsIcon } from "@navikt/aksel-icons";
import { Box, Button, HStack, Select, Tag, ToggleGroup, VStack } from "@navikt/ds-react";
import { useEffect, useMemo, useRef, useState } from "react";

import { type AiKind, type AiRequest, buildAiRequest, isSuggestionStale, validateSuggestion } from "../aiSuggestion";
import { toApiProblem, workshopApi } from "../api";
import { duplicateInline, moveItem, newInline, removeAt, replaceAt, withTranslation } from "../draftOps";
import { type FontType, type Formatter, type Inline } from "../types";
import { type OnChange, useEditor, useEditorAccess, useEditorLanguage } from "./EditorContext";
import { FieldSelect, PredicateEditor } from "./PredicateEditor";
import { RowActions } from "./RowActions";
import { TranslationsField } from "./TranslationsField";

const INLINE_LABELS: Record<Inline["type"], string> = {
  TEXT: "Tekst",
  FIELD: "Variabel",
  NEW_LINE: "Linjeskift",
  CONDITIONAL: "Vilkår i tekst",
  FREE_TEXT: "Fritekst",
};

const FORMATTERS: [Formatter, string][] = [
  ["DEFAULT", "Standard"],
  ["CURRENCY", "Kroner"],
  ["MONTH_YEAR", "Måned og år"],
];

export function InlineSequenceEditor({
  inlines,
  onChange,
  scope,
  depth = 0,
  label,
  onSplitAfter,
  plain = false,
}: {
  inlines: Inline[];
  onChange: OnChange<Inline[]>;
  scope: string[];
  depth?: number;
  label: string;
  plain?: boolean;
  /** Når satt vises «Del etter dette» på hvert element unntatt det siste. */
  onSplitAfter?: (index: number) => void;
}) {
  const { languages } = useEditorLanguage();
  const { canEditStructure: canEdit } = useEditorAccess();
  const { draft } = useEditor();
  const allowFreeText = !plain && draft.metadata.type === "REDIGERBAR";
  const kinds = (Object.keys(INLINE_LABELS) as Inline["type"][]).filter(
    (kind) => (allowFreeText || kind !== "FREE_TEXT") && (!plain || kind !== "NEW_LINE"),
  );
  return (
    <VStack aria-label={label} gap="space-8" role="group">
      {inlines.map((inline, index) => (
        <InlineRow
          count={inlines.length}
          depth={depth}
          inline={inline}
          key={index}
          onChange={(next, group) => onChange(replaceAt(inlines, index, next), group)}
          onDelete={() => onChange(removeAt(inlines, index))}
          onDuplicate={() => onChange(duplicateInline(inlines, index))}
          onMove={(delta) => onChange(moveItem(inlines, index, delta))}
          onSplit={onSplitAfter && index < inlines.length - 1 ? () => onSplitAfter(index) : undefined}
          plain={plain}
          position={index}
          scope={scope}
        />
      ))}
      {canEdit ? (
        <HStack gap="space-4" wrap>
          {kinds.map((kind) => (
            <Button
              key={kind}
              onClick={() => onChange([...inlines, newInline(kind, languages)])}
              size="xsmall"
              variant="tertiary"
            >
              + {INLINE_LABELS[kind]}
            </Button>
          ))}
        </HStack>
      ) : null}
    </VStack>
  );
}

function InlineRow({
  inline,
  position,
  count,
  scope,
  depth,
  onChange,
  onDelete,
  onDuplicate,
  onMove,
  onSplit,
  plain,
}: {
  inline: Inline;
  position: number;
  count: number;
  scope: string[];
  depth: number;
  plain: boolean;
  onChange: OnChange<Inline>;
  onDelete: () => void;
  onDuplicate: () => void;
  onMove: (delta: -1 | 1) => void;
  onSplit?: () => void;
}) {
  const { canEditStructure: canEdit } = useEditorAccess();
  const { languages } = useEditorLanguage();
  return (
    <Box background="default" borderColor="neutral-subtle" borderRadius="4" borderWidth="1" padding="space-8">
      <VStack gap="space-8">
        <HStack align="center" gap="space-8" justify="space-between">
          <Tag data-color="neutral" size="xsmall" variant="outline">
            {INLINE_LABELS[inline.type]}
          </Tag>
          <RowActions
            count={count}
            extra={
              onSplit ? (
                <Button
                  icon={<ScissorsIcon aria-hidden />}
                  onClick={onSplit}
                  size="xsmall"
                  title="Del avsnittet etter dette elementet"
                  variant="tertiary"
                />
              ) : undefined
            }
            index={position}
            onDelete={onDelete}
            onDuplicate={onDuplicate}
            onMove={onMove}
            what={INLINE_LABELS[inline.type].toLowerCase()}
          />
        </HStack>
        {inline.type === "TEXT" ? (
          <>
            <TranslationsField
              label="Tekst"
              multiline
              onChange={(text, group) => onChange({ ...inline, text }, group)}
              value={inline.text}
            />
            <HStack align="center" gap="space-8" wrap>
              {!plain ? (
                <ToggleGroup
                  label="Tekststil"
                  onChange={(value) => canEdit && onChange({ ...inline, fontType: value as FontType })}
                  size="small"
                  value={inline.fontType}
                >
                  <ToggleGroup.Item disabled={!canEdit} label="Vanlig" value="PLAIN" />
                  <ToggleGroup.Item disabled={!canEdit} label="Fet" value="BOLD" />
                  <ToggleGroup.Item disabled={!canEdit} label="Kursiv" value="ITALIC" />
                </ToggleGroup>
              ) : null}
              <AiSuggestions inline={inline} onAccept={onChange} />
            </HStack>
          </>
        ) : null}
        {inline.type === "FIELD" ? (
          <HStack align="end" gap="space-8" wrap>
            <FieldSelect
              label="Felt"
              onChange={(fieldId) => onChange({ ...inline, fieldId })}
              onlyKinds={["STRING", "NUMBER", "DOUBLE", "BOOLEAN", "DATE", "YEAR", "MONTH", "PERCENT", "ENUM"]}
              scope={scope}
              value={inline.fieldId}
            />
            <Select
              disabled={!canEdit}
              label="Formatering"
              onChange={(event) => onChange({ ...inline, formatter: event.target.value as Formatter })}
              size="small"
              value={inline.formatter}
            >
              {FORMATTERS.map(([value, text]) => (
                <option key={value} value={value}>
                  {text}
                </option>
              ))}
            </Select>
            {canEdit ? (
              <Button
                onClick={() =>
                  onChange(
                    inline.fallback
                      ? { ...inline, fallback: null }
                      : { ...inline, fallback: Object.fromEntries(languages.map((l) => [l, ""])) },
                  )
                }
                size="small"
                variant="tertiary"
              >
                {inline.fallback ? "Fjern reservetekst" : "Legg til reservetekst"}
              </Button>
            ) : null}
            {inline.fallback ? (
              <TranslationsField
                label="Reservetekst når feltet mangler"
                onChange={(fallback, group) => onChange({ ...inline, fallback }, group)}
                value={inline.fallback}
              />
            ) : null}
          </HStack>
        ) : null}
        {inline.type === "FREE_TEXT" ? (
          <TranslationsField
            description="Veiledning til saksbehandler som fyller ut teksten."
            label="Veiledning"
            multiline
            onChange={(prompt, group) => onChange({ ...inline, prompt }, group)}
            value={inline.prompt}
          />
        ) : null}
        {inline.type === "CONDITIONAL" ? (
          <VStack gap="space-8">
            <PredicateEditor
              onChange={(predicate) => onChange({ ...inline, predicate })}
              predicate={inline.predicate}
              scope={scope}
            />
            <InlineSequenceEditor
              depth={depth + 1}
              inlines={inline.ifTrue}
              label="Hvis vilkåret er sant"
              onChange={(ifTrue, group) => onChange({ ...inline, ifTrue }, group)}
              plain={plain}
              scope={scope}
            />
            <InlineSequenceEditor
              depth={depth + 1}
              inlines={inline.ifFalse}
              label="Ellers"
              onChange={(ifFalse, group) => onChange({ ...inline, ifFalse }, group)}
              plain={plain}
              scope={scope}
            />
          </VStack>
        ) : null}
      </VStack>
    </Box>
  );
}

type AiState =
  | { status: "idle" }
  | { status: "loading"; request: AiRequest }
  | { status: "ready"; request: AiRequest; suggestion: string }
  | { status: "message"; message: string };

function AiSuggestions({
  inline,
  onAccept,
}: {
  inline: Extract<Inline, { type: "TEXT" }>;
  onAccept: (next: Inline) => void;
}) {
  const { aiEnabled, canEdit } = useEditorAccess();
  const { language, languages } = useEditorLanguage();
  const [state, setState] = useState<AiState>({ status: "idle" });
  const context = useMemo(
    () => ({ inline, language, languages, aiEnabled, canEdit }),
    [inline, language, languages, aiEnabled, canEdit],
  );
  const activeContext = useRef<typeof context | undefined>(context);

  // Indeksnøkler kan gjenbruke raden til et annet tekstelement mens KI-kallet pågår.
  useEffect(() => {
    activeContext.current = context;
    setState({ status: "idle" });
    return () => {
      activeContext.current = undefined;
    };
  }, [context]);

  if (!aiEnabled || !canEdit) {
    return null;
  }

  const ask = async (kind: AiKind) => {
    const request = buildAiRequest(kind, inline, language, languages);
    if ("error" in request) {
      setState({ status: "message", message: request.error });
      return;
    }
    setState({ status: "loading", request });
    try {
      const call = kind === "nynorsk" ? workshopApi.aiNynorsk : workshopApi.aiKlarsprak;
      const result = await call(request.sourceText, request.sourceLanguage);
      if (activeContext.current !== context) return;
      const suggestion = validateSuggestion(request, result.text);
      setState(
        suggestion === undefined
          ? { status: "message", message: "KI-svaret kunne ikke brukes. Prøv igjen eller skriv selv." }
          : { status: "ready", request, suggestion },
      );
    } catch (error) {
      if (activeContext.current !== context) return;
      setState({ status: "message", message: `KI-forslag feilet: ${toApiProblem(error).message}` });
    }
  };

  return (
    <VStack gap="space-4">
      <HStack gap="space-4">
        <Button
          disabled={state.status === "loading"}
          loading={state.status === "loading" && state.request.kind === "nynorsk"}
          onClick={() => ask("nynorsk")}
          size="xsmall"
          variant="secondary"
        >
          Foreslå nynorsk
        </Button>
        <Button
          disabled={state.status === "loading"}
          loading={state.status === "loading" && state.request.kind === "klarsprak"}
          onClick={() => ask("klarsprak")}
          size="xsmall"
          variant="secondary"
        >
          Foreslå klarspråk
        </Button>
      </HStack>
      {state.status === "message" ? <span role="status">{state.message}</span> : null}
      {state.status === "ready" ? (
        <Box background="info-soft" borderRadius="4" padding="space-8">
          <VStack gap="space-8">
            <span>
              <strong>Forslag ({state.request.targetLanguage}):</strong> {state.suggestion}
            </span>
            <HStack gap="space-8">
              <Button
                onClick={() => {
                  if (isSuggestionStale(inline, state.request, language)) {
                    setState({
                      status: "message",
                      message: "Teksten er endret siden forespørselen. Forslaget ble forkastet.",
                    });
                    return;
                  }
                  onAccept({
                    ...inline,
                    text: withTranslation(inline.text, state.request.targetLanguage, state.suggestion),
                  });
                  setState({ status: "idle" });
                }}
                size="xsmall"
              >
                Godta forslag
              </Button>
              <Button onClick={() => setState({ status: "idle" })} size="xsmall" variant="tertiary">
                Avvis forslag
              </Button>
            </HStack>
          </VStack>
        </Box>
      ) : null}
    </VStack>
  );
}
