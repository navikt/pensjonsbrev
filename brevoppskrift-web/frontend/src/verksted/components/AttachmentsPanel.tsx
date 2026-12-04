import { Box, Button, HStack, Select, Tag, VStack } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { isEqual } from "lodash";
import { useLayoutEffect, useMemo, useRef, useState } from "react";

import { workshopApi, workshopKeys } from "../api";
import { removeAt, replaceAt } from "../draftOps";
import { type Attachment, type Draft, type Field } from "../types";
import { useEditor } from "./EditorContext";
import { ProblemMessage } from "./Problems";

function fieldShape(fields: Field[]): unknown {
  return fields
    .toSorted((a, b) => a.name.localeCompare(b.name))
    .map((field) => ({
      name: field.name,
      kind: field.kind,
      nullable: field.nullable,
      enumValues: field.enumValues,
      typeReference: field.typeReference ?? null,
      children: fieldShape(field.children),
    }));
}

function validBinding(fields: Field[], fieldId: string | null | undefined, attachment: Draft): boolean {
  if (!fieldId) return true;
  const binding = fields.find((field) => field.id === fieldId);
  return binding?.kind === "OBJECT" && isEqual(fieldShape(binding.children), fieldShape(attachment.fields));
}

const BINDING_ERROR =
  "Velg et objektfelt med samme feltnavn, typer, nullbarhet og enumverdier som vedleggets datafelt.";

export function AttachmentsPanel({
  draft,
  draftId,
  onChange,
}: {
  draft: Draft;
  draftId: string;
  onChange: (next: Draft) => void;
}) {
  const { canEditStructure: canEdit, draft: current } = useEditor();
  const attachments = draft.attachments ?? [];
  const drafts = useQuery({ queryKey: workshopKeys.drafts, queryFn: workshopApi.drafts });
  const candidates = (drafts.data ?? []).filter(
    (d) => d.metadata.type === "VEDLEGG" && d.id !== draftId && !attachments.some((a) => a.id === d.id),
  );
  const [pick, setPick] = useState("");
  const [fieldId, setFieldId] = useState("");
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);
  const pending = useRef(false);
  const context = useMemo(() => ({ draft, draftId, canEdit }), [draft, draftId, canEdit]);
  const activeContext = useRef<typeof context | undefined>(context);
  useLayoutEffect(() => {
    activeContext.current = context;
    return () => {
      activeContext.current = undefined;
    };
  }, [context]);

  const add = async () => {
    if (pending.current || !canEdit || !candidates.some((candidate) => candidate.id === pick)) return;
    const request = context;
    pending.current = true;
    setBusy(true);
    setError(undefined);
    try {
      const record = await workshopApi.draft(pick);
      if (activeContext.current !== request) return;
      if (record.archivedAt || record.draft.metadata.type !== "VEDLEGG" || record.id === draftId) {
        setError(new Error("Utkastet er ikke et aktivt vedlegg."));
        return;
      }
      if (!validBinding(draft.fields, fieldId, record.draft)) {
        setError(new Error(BINDING_ERROR));
        return;
      }
      const attachment: Attachment = {
        id: record.id,
        revision: record.revision,
        draft: record.draft,
        fieldId: fieldId || null,
      };
      onChange({ ...draft, attachments: [...attachments, attachment] });
      setPick("");
    } catch (e) {
      if (activeContext.current === request) setError(e);
    } finally {
      pending.current = false;
      setBusy(false);
    }
  };

  return (
    <VStack gap="space-12">
      {draft.metadata.type === "VEDLEGG" ? <AttachmentUsageList draftId={draftId} /> : null}
      <span>
        Et vedlegg er en fastlåst kopi av en bestemt revisjon. Endringer i vedleggsutkastet slår ikke inn før du
        oppdaterer.
      </span>
      {drafts.isError ? <ProblemMessage error={drafts.error}>Kunne ikke hente vedlegg</ProblemMessage> : null}
      {attachments.length === 0 ? <span>Ingen vedlegg.</span> : null}
      {attachments.map((attachment, index) => (
        <AttachmentRow
          attachment={attachment}
          canEdit={canEdit && !busy}
          key={`${attachment.id}:${index}`}
          onRemove={() => onChange({ ...draft, attachments: removeAt(attachments, index) })}
          onUpdate={(next) => {
            if (!validBinding(draft.fields, next.fieldId, next.draft)) {
              setError(new Error(BINDING_ERROR));
              return;
            }
            onChange({ ...draft, attachments: replaceAt(attachments, index, next) });
          }}
          setError={setError}
        />
      ))}
      {error ? <ProblemMessage error={error}>Vedlegg</ProblemMessage> : null}
      {canEdit ? (
        <Box background="neutral-soft" borderRadius="4" padding="space-8">
          <VStack gap="space-8">
            <Select
              disabled={busy}
              label="Legg til vedlegg"
              onChange={(e) => setPick(e.target.value)}
              size="small"
              value={pick}
            >
              <option value="">Velg vedleggsutkast…</option>
              {candidates.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.metadata.name} (rev. {d.revision})
                </option>
              ))}
            </Select>
            <Select
              description="Valgfritt: et objektfelt som gir vedlegget data. Delfeltene må ha samme navn og typer som vedleggets datafelt."
              disabled={busy}
              label="Knyttet til datafelt"
              onChange={(e) => setFieldId(e.target.value)}
              size="small"
              value={fieldId}
            >
              <option value="">Ingen</option>
              {current.fields
                .filter((field) => field.kind === "OBJECT")
                .map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.name}
                  </option>
                ))}
            </Select>
            <div>
              <Button disabled={!pick} loading={busy} onClick={() => void add()} size="small">
                Legg til
              </Button>
            </div>
          </VStack>
        </Box>
      ) : null}
    </VStack>
  );
}

function AttachmentUsageList({ draftId }: { draftId: string }) {
  const usage = useQuery({
    queryKey: workshopKeys.usage(draftId),
    queryFn: () => workshopApi.usage(draftId),
    retry: false,
  });
  return (
    <Box background="neutral-soft" borderRadius="4" padding="space-8">
      <VStack gap="space-4">
        <strong>Brukes i</strong>
        {usage.isPending ? <span>Henter bruk…</span> : null}
        {usage.isError ? <ProblemMessage error={usage.error}>Kunne ikke hente bruk av vedlegget</ProblemMessage> : null}
        {usage.data && usage.data.length === 0 ? <span>Ikke brukt i noen aktive brev.</span> : null}
        {usage.data && usage.data.length > 0 ? (
          <ul>
            {usage.data.map((u) => (
              <li key={u.id}>
                <Link params={{ draftId: u.id }} to="/arbeidsutkast/$draftId">
                  {u.name}
                </Link>{" "}
                (kopi av rev. {u.revision})
              </li>
            ))}
          </ul>
        ) : null}
      </VStack>
    </Box>
  );
}

function AttachmentRow({
  attachment,
  canEdit,
  onRemove,
  onUpdate,
  setError,
}: {
  attachment: Attachment;
  canEdit: boolean;
  onRemove: () => void;
  onUpdate: (next: Attachment) => void;
  setError: (e: unknown) => void;
}) {
  const latest = useQuery({
    queryKey: workshopKeys.draft(attachment.id),
    queryFn: () => workshopApi.draft(attachment.id),
    retry: false,
  });
  const newer = latest.data && latest.data.revision > attachment.revision ? latest.data : undefined;
  return (
    <Box borderColor="neutral-subtle" borderRadius="4" borderWidth="1" padding="space-8">
      <VStack gap="space-4">
        <HStack gap="space-8" justify="space-between" wrap>
          <strong>{attachment.draft.metadata.name}</strong>
          <Tag data-color="neutral" size="xsmall" variant="outline">
            rev. {attachment.revision}
          </Tag>
        </HStack>
        {newer ? (
          <Tag data-color="info" size="xsmall" variant="moderate">
            Ny revisjon {newer.revision} finnes
          </Tag>
        ) : latest.isError ? (
          <Tag data-color="warning" size="xsmall" variant="moderate">
            Kan ikke sjekke ny versjon
          </Tag>
        ) : null}
        {canEdit ? (
          <HStack gap="space-8">
            {newer ? (
              <Button
                onClick={() => {
                  setError(undefined);
                  onUpdate({ ...attachment, revision: newer.revision, draft: newer.draft });
                }}
                size="xsmall"
                variant="secondary"
              >
                Oppdater til rev. {newer.revision}
              </Button>
            ) : null}
            <Button onClick={onRemove} size="xsmall" variant="tertiary">
              Fjern
            </Button>
          </HStack>
        ) : null}
      </VStack>
    </Box>
  );
}
