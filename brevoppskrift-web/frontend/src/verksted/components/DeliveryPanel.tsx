import { Button, HStack, Link, Select, Tag, VStack } from "@navikt/ds-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useLayoutEffect, useMemo, useRef, useState } from "react";

import { workshopApi, workshopKeys } from "../api";
import { capabilityState } from "../capabilities";
import { type ArchiveReason, type DraftStatus, type Integrations } from "../types";
import { ProblemMessage } from "./Problems";

const CAPABILITIES: [keyof Integrations, string][] = [
  ["validation", "Validering"],
  ["persistence", "Lagring"],
  ["generation", "Kodegenerering"],
  ["ai", "KI-forslag"],
  ["slack", "Slack-varsling"],
  ["pullRequests", "Pull request"],
];

const REASONS: Record<ArchiveReason, string> = {
  DONE: "Ferdig – levert",
  RESET: "Tilbakestilt – start på nytt",
  DISCARDED: "Forkastet",
};

export function IntegrationStatus({ integrations }: { integrations: Integrations | undefined }) {
  return (
    <HStack gap="space-8" wrap>
      {CAPABILITIES.map(([key, label]) => {
        const state = integrations ? capabilityState(integrations[key]) : { enabled: false, label: "Ukjent" };
        return (
          <Tag data-color={state.enabled ? "success" : "neutral"} key={key} size="xsmall" variant="outline">
            {label}: {state.label}
          </Tag>
        );
      })}
    </HStack>
  );
}

export function DeliveryPanel({
  draftId,
  revision,
  status,
  dirty,
  canEdit,
  writing,
  blocking,
  integrations,
  onSetStatus,
  onArchive,
  onArchived,
}: {
  draftId: string;
  revision: number;
  status: DraftStatus;
  dirty: boolean;
  canEdit: boolean;
  /** En annen skriving mot utkastet pågår (lagring, status, grunnlinje eller arkivering). */
  writing: boolean;
  blocking: boolean;
  integrations: Integrations | undefined;
  /** Eies av utkastøkten; kvitterer revisjonen uten å overskrive lokale endringer. */
  onSetStatus: (next: DraftStatus) => Promise<boolean>;
  onArchive: (reason: ArchiveReason) => Promise<boolean>;
  onArchived: () => void;
}) {
  const client = useQueryClient();
  const [reason, setReason] = useState<ArchiveReason>("DONE");
  const [confirmArchive, setConfirmArchive] = useState(false);
  const context = useMemo(
    () => ({ draftId, revision, dirty, status, canEdit }),
    [draftId, revision, dirty, status, canEdit],
  );
  const activeContext = useRef<typeof context | undefined>(context);
  useLayoutEffect(() => {
    activeContext.current = context;
    return () => {
      activeContext.current = undefined;
    };
  }, [context]);
  const prEnabled = integrations ? capabilityState(integrations.pullRequests).enabled : false;

  const statusMutation = useMutation({
    mutationFn: (input: { context: typeof context; next: DraftStatus }) => onSetStatus(input.next),
    onSettled: () => void client.invalidateQueries({ queryKey: workshopKeys.drafts }),
  });
  const archive = useMutation({
    mutationFn: (input: { context: typeof context; reason: ArchiveReason }) => onArchive(input.reason),
    onSuccess: (applied, input) => {
      void client.invalidateQueries({ queryKey: workshopKeys.drafts });
      if (applied && activeContext.current?.draftId === input.context.draftId) onArchived();
    },
  });
  const pr = useQuery({
    queryKey: workshopKeys.pullRequest(draftId),
    queryFn: () => workshopApi.pullRequest(draftId),
    refetchInterval: (query) => {
      const s = query.state.data?.status;
      return s === "PENDING" || s === "RUNNING" ? 3000 : false;
    },
    retry: false,
  });
  const createPr = useMutation({
    mutationFn: (input: typeof context) => workshopApi.createPullRequest(input.draftId, input.revision),
    onSuccess: (job, input) => {
      if (activeContext.current === input) client.setQueryData(workshopKeys.pullRequest(input.draftId), job);
      void client.invalidateQueries({ queryKey: workshopKeys.pullRequest(input.draftId) });
    },
  });

  const locked = dirty ? "Lagre endringene først." : undefined;
  const job = pr.data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING";
  const busy = writing || statusMutation.isPending || archive.isPending || createPr.isPending;

  return (
    <VStack gap="space-16">
      <IntegrationStatus integrations={integrations} />

      <VStack gap="space-8">
        <HStack align="center" gap="space-8">
          <strong>Status</strong>
          <Tag data-color={status === "READY" ? "success" : "neutral"} size="small" variant="moderate">
            {status === "READY" ? "Klar" : "Under arbeid"}
          </Tag>
        </HStack>
        {canEdit ? (
          <div>
            <Button
              disabled={dirty || busy || (status === "WORK" && blocking)}
              loading={statusMutation.isPending}
              onClick={() => {
                statusMutation.mutate({ context, next: status === "READY" ? "WORK" : "READY" });
              }}
              size="small"
              variant="secondary"
            >
              {status === "READY" ? "Sett tilbake til under arbeid" : "Marker som klar"}
            </Button>
          </div>
        ) : null}
        {locked ? <span>{locked}</span> : null}
        {status === "WORK" && blocking ? <span>Rett feilene i brevet før det kan merkes som klart.</span> : null}
        {statusMutation.isError && statusMutation.variables.context === context ? (
          <ProblemMessage error={statusMutation.error}>Kunne ikke endre status</ProblemMessage>
        ) : null}
      </VStack>

      <VStack gap="space-8">
        <strong>Pull request</strong>
        {!prEnabled ? <span>Pull request-opprettelse er ikke aktivert i dette miljøet.</span> : null}
        {status !== "READY" ? <span>Utkastet må lagres og være klart før du kan opprette pull request.</span> : null}
        {canEdit ? (
          <div>
            <Button
              disabled={!prEnabled || status !== "READY" || dirty || running || busy || blocking}
              loading={createPr.isPending}
              onClick={() => createPr.mutate(context)}
              size="small"
            >
              Opprett utkast til pull request
            </Button>
          </div>
        ) : null}
        {job ? (
          <HStack gap="space-8">
            <Tag
              data-color={job.status === "FAILED" ? "danger" : job.status === "SUCCEEDED" ? "success" : "info"}
              size="small"
              variant="moderate"
            >
              {job.status}
            </Tag>
            {job.prUrl ? (
              <Link href={job.prUrl} rel="noreferrer" target="_blank">
                Åpne pull request
              </Link>
            ) : null}
            {job.error ? <span>{job.error}</span> : null}
          </HStack>
        ) : null}
        {createPr.isError && createPr.variables === context ? (
          <ProblemMessage error={createPr.error}>Kunne ikke opprette pull request</ProblemMessage>
        ) : null}
        {pr.isError ? <ProblemMessage error={pr.error}>Kunne ikke hente pull request-status</ProblemMessage> : null}
      </VStack>

      {canEdit ? (
        <VStack gap="space-8">
          <strong>Arkiver</strong>
          <Select
            disabled={busy}
            label="Årsak"
            onChange={(e) => setReason(e.target.value as ArchiveReason)}
            size="small"
            value={reason}
          >
            {(Object.keys(REASONS) as ArchiveReason[]).map((r) => (
              <option key={r} value={r}>
                {REASONS[r]}
              </option>
            ))}
          </Select>
          {confirmArchive ? (
            <HStack gap="space-8">
              <Button
                data-color="danger"
                disabled={dirty || busy}
                loading={archive.isPending}
                onClick={() => {
                  archive.mutate({ context, reason });
                }}
                size="small"
              >
                Bekreft arkivering
              </Button>
              <Button disabled={busy} onClick={() => setConfirmArchive(false)} size="small" variant="tertiary">
                Avbryt
              </Button>
            </HStack>
          ) : (
            <div>
              <Button disabled={dirty || busy} onClick={() => setConfirmArchive(true)} size="small" variant="secondary">
                Arkiver utkastet
              </Button>
            </div>
          )}
          {archive.isError && archive.variables.context === context ? (
            <ProblemMessage error={archive.error}>Kunne ikke arkivere</ProblemMessage>
          ) : null}
        </VStack>
      ) : null}
    </VStack>
  );
}
