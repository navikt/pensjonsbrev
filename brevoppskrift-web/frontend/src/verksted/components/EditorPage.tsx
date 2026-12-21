import { ArrowRedoIcon, ArrowUndoIcon } from "@navikt/aksel-icons";
import {
  Box,
  Button,
  Checkbox,
  HGrid,
  HStack,
  InlineMessage,
  LocalAlert,
  Select,
  Tabs,
  Tag,
  ToggleGroup,
  VStack,
} from "@navikt/ds-react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useBlocker, useNavigate } from "@tanstack/react-router";
import { useCallback, useLayoutEffect, useMemo, useRef, useState } from "react";

import { ApiProblem, workshopApi, workshopKeys } from "../api";
import { capabilityState } from "../capabilities";
import { openCommentCount } from "../comments";
import { diffDrafts } from "../diff";
import { blockMoveTargets, containsLockedSource, indexFields, metadataLanguages, relocateBlock } from "../draftOps";
import { useDraftSession } from "../draftSession";
import { canRedo, canUndo } from "../history";
import { type CommentAnchor, type Draft, type DraftRecord, type Integrations, type Language } from "../types";
import { hasBlockingIssues, validateDraft } from "../validate";
import { AttachmentsPanel } from "./AttachmentsPanel";
import { BlockList } from "./BlockEditor";
import { CodePanel } from "./CodePanel";
import { DeliveryPanel } from "./DeliveryPanel";
import { EditorProvider } from "./EditorContext";
import { ChoicesPanel, FieldsPanel } from "./FieldsPanel";
import { MetadataPanel } from "./MetadataPanel";
import { PreviewPane } from "./PreviewPane";
import { ProblemMessage } from "./Problems";
import { ReviewPanel } from "./ReviewPanel";
import { ScenariosPanel } from "./ScenariosPanel";
import { TranslationsField } from "./TranslationsField";

function exportJson(draft: Draft, name: string) {
  const url = URL.createObjectURL(new Blob([JSON.stringify(draft, null, 2)], { type: "application/json" }));
  const a = document.createElement("a");
  a.href = url;
  a.download = `${name || "utkast"}-lokale-endringer.json`;
  a.click();
  URL.revokeObjectURL(url);
}

export function EditorPage({
  record,
  canEdit,
  integrations,
}: {
  record: DraftRecord;
  canEdit: boolean;
  integrations: Integrations | undefined;
}) {
  const navigate = useNavigate();
  const client = useQueryClient();
  const { session, draft, dirty, edit, save, undo, redo, adoptRecord, approveBaseline, setStatus, archive } =
    useDraftSession(record, record.id);
  const archived = session.archived;
  const archiving = session.pendingWrite === "archive";
  const editable = canEdit && !archived && !archiving;

  const [language, setLanguage] = useState<Language>(draft.metadata.languages[0] ?? "NB");
  const [showAll, setShowAll] = useState(false);
  const [selectedScenarioId, setScenarioId] = useState<string>();
  const sourceProfile = Boolean(draft.source) || draft.outline.some(containsLockedSource);
  // Valget lever utenfor angrehistorikken; et scenario som er angret bort eller slettet regnes som ikke valgt.
  const scenarioId =
    sourceProfile || !draft.scenarios.some((s) => s.id === selectedScenarioId) ? undefined : selectedScenarioId;
  const [mainTab, setMainTab] = useState("innhold");
  const [sideTab, setSideTab] = useState("forhandsvisning");
  const [commentAnchor, setCommentAnchor] = useState<CommentAnchor>();
  const [serverRecord, setServerRecord] = useState<DraftRecord>();
  const [confirmAdopt, setConfirmAdopt] = useState(false);
  const [conflictError, setConflictError] = useState<unknown>();
  const [notice, setNotice] = useState<string>();
  const context = useMemo(
    () => ({ draft, draftId: record.id, revision: session.revision, editable }),
    [draft, record.id, session.revision, editable],
  );
  const activeContext = useRef<typeof context | undefined>(context);
  useLayoutEffect(() => {
    activeContext.current = context;
    return () => {
      activeContext.current = undefined;
    };
  }, [context]);
  const serverRequest = useRef(0);

  const pendingKey = useRef<string | undefined>(undefined);
  const update = useCallback(
    (next: Draft) => {
      const key = pendingKey.current;
      pendingKey.current = undefined;
      edit(() => next, key);
    },
    [edit],
  );
  const typing = useCallback((key: string) => {
    pendingKey.current = key;
  }, []);

  const blocker = useBlocker({ shouldBlockFn: () => dirty, enableBeforeUnload: () => dirty, withResolver: true });

  const languages = useMemo(() => metadataLanguages(draft), [draft]);
  const activeLanguage = languages.includes(language) ? language : (languages[0] ?? "NB");
  const fieldIndex = useMemo(() => indexFields(draft.fields), [draft.fields]);
  const issues = useMemo(() => validateDraft(draft), [draft]);
  // Editoren trenger bare blokkmarkører; ordvis diff beregnes kun når gjennomgangen vises.
  const markers = useMemo(
    () => (draft.baseline ? diffDrafts(draft.baseline.draft, draft, { words: false }) : undefined),
    [draft],
  );
  const reviewing = sideTab === "gjennomgang";
  const diff = useMemo(
    () => (reviewing && draft.baseline ? diffDrafts(draft.baseline.draft, draft) : undefined),
    [draft, reviewing],
  );
  const commentCounts = useMemo(() => {
    const counts = new Map<string, number>();
    for (const c of draft.comments ?? []) {
      const id = c.anchor.blockId;
      if (id && !(c.states.at(-1)?.resolved ?? false)) {
        counts.set(id, (counts.get(id) ?? 0) + 1);
      }
    }
    return counts;
  }, [draft.comments]);

  const aiEnabled = integrations ? capabilityState(integrations.ai).enabled : false;
  const blocking = hasBlockingIssues(issues);

  const onComment = useCallback((anchor: CommentAnchor) => {
    setCommentAnchor(anchor);
    setSideTab("gjennomgang");
  }, []);

  const approve = useMutation({
    mutationFn: (_request: typeof context) => approveBaseline(),
    onSuccess: (applied, request) => {
      if (applied && activeContext.current !== request && activeContext.current?.draftId === request.draftId) {
        setNotice("Grunnlinjen ble godkjent på serveren. Dine senere lokale endringer er beholdt.");
      }
      void client.invalidateQueries({ queryKey: workshopKeys.drafts });
    },
  });

  const fetchServer = async () => {
    const request = context;
    const sequence = ++serverRequest.current;
    setConflictError(undefined);
    try {
      const result = await workshopApi.draft(request.draftId);
      if (activeContext.current === request && sequence === serverRequest.current) {
        setServerRecord(result);
        setConfirmAdopt(false);
      }
    } catch (error) {
      if (activeContext.current === request && sequence === serverRequest.current) setConflictError(error);
    }
  };

  const saving = session.save.state === "saving";
  const openComments = openCommentCount(draft.comments);

  return (
    <EditorProvider
      value={{
        draft,
        languages,
        language: activeLanguage,
        showAllLanguages: showAll,
        canEdit: editable,
        canEditStructure: editable && !sourceProfile,
        aiEnabled,
        fieldIndex,
        issues,
        blockChanges: markers?.blocks ?? new Map(),
        onComment,
        commentCounts,
        typing,
        moveTargets: (blockId) => blockMoveTargets(draft.outline, blockId),
        onRelocate: (blockId, option) => {
          const next = relocateBlock(draft.outline, blockId, {
            containerId: option.containerId,
            branch: option.branch,
            index: Number.MAX_SAFE_INTEGER,
          });
          if (next) {
            update({ ...draft, outline: next });
          }
        },
      }}
    >
      <VStack gap="space-16">
        <Box background="default" borderColor="neutral-subtle" borderRadius="4" borderWidth="1" padding="space-12">
          <HStack align="end" gap="space-12" justify="space-between" wrap>
            <HStack align="end" gap="space-12" wrap>
              <ToggleGroup
                label="Språk"
                onChange={(v) => setLanguage(v as Language)}
                size="small"
                value={activeLanguage}
              >
                {languages.map((l) => (
                  <ToggleGroup.Item key={l} value={l}>
                    {l}
                  </ToggleGroup.Item>
                ))}
              </ToggleGroup>
              <Checkbox checked={showAll} onChange={(e) => setShowAll(e.target.checked)} size="small">
                Vis alle språk
              </Checkbox>
              {sourceProfile ? null : (
                <Select
                  label="Scenario"
                  onChange={(e) => setScenarioId(e.target.value || undefined)}
                  size="small"
                  value={scenarioId ?? ""}
                >
                  <option value="">Ingen</option>
                  {(draft.scenarios ?? []).map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))}
                </Select>
              )}
            </HStack>
            <HStack align="center" gap="space-8" wrap>
              {dirty ? (
                <Tag data-color="warning" size="small" variant="moderate">
                  Ulagrede endringer
                </Tag>
              ) : (
                <Tag data-color="success" size="small" variant="outline">
                  Lagret (rev. {session.revision})
                </Tag>
              )}
              {blocking ? (
                <Tag data-color="danger" size="small" variant="moderate">
                  Feil i brevet
                </Tag>
              ) : null}
              {editable ? (
                <>
                  <Button
                    disabled={!canUndo(session.history)}
                    icon={<ArrowUndoIcon aria-hidden />}
                    onClick={undo}
                    size="small"
                    title="Angre"
                    variant="tertiary"
                  >
                    Angre
                  </Button>
                  <Button
                    disabled={!canRedo(session.history)}
                    icon={<ArrowRedoIcon aria-hidden />}
                    onClick={redo}
                    size="small"
                    title="Gjør om"
                    variant="tertiary"
                  >
                    Gjør om
                  </Button>
                  <Button
                    disabled={!dirty || session.save.state === "conflict" || Boolean(session.pendingWrite)}
                    loading={saving}
                    onClick={() => void save()}
                    size="small"
                  >
                    Lagre
                  </Button>
                </>
              ) : null}
            </HStack>
          </HStack>
        </Box>

        {sourceProfile ? (
          <InlineMessage status="info">
            Importert fra kilde med tekstprofil: bare tekst og oversettelser kan redigeres. Låste kildeblokker, datafelt
            og strukturen bak dem vises som de er og kan ikke endres, kopieres eller slettes her. Scenarier og
            forhåndsvisning med data støttes ikke for denne malen.
          </InlineMessage>
        ) : null}

        {archived ? (
          <LocalAlert status="announcement">
            <LocalAlert.Header>
              <LocalAlert.Title as="h2">
                Utkastet er arkivert{record.archiveReason ? ` (${record.archiveReason})` : ""}
              </LocalAlert.Title>
            </LocalAlert.Header>
            <LocalAlert.Content>
              <VStack gap="space-8">
                <span>Arkiverte utkast kan bare leses.</span>
                {dirty ? (
                  <div>
                    <Button onClick={() => exportJson(draft, draft.metadata.name)} size="small" variant="secondary">
                      Last ned mine endringer (JSON)
                    </Button>
                  </div>
                ) : null}
              </VStack>
            </LocalAlert.Content>
          </LocalAlert>
        ) : !canEdit ? (
          <InlineMessage status="info">Du har kun lesetilgang til malverkstedet.</InlineMessage>
        ) : null}

        {session.save.state === "error" ? (
          <ProblemMessage error={new ApiProblem(session.save)}>Lagring feilet</ProblemMessage>
        ) : null}
        {notice ? <InlineMessage status="info">{notice}</InlineMessage> : null}

        {session.save.state === "conflict" ? (
          <LocalAlert status="warning">
            <LocalAlert.Header>
              <LocalAlert.Title as="h2">Noen andre har lagret nyere versjon</LocalAlert.Title>
            </LocalAlert.Header>
            <LocalAlert.Content>
              <VStack gap="space-8">
                <span>
                  Dine endringer er beholdt og ingenting er overskrevet. Serverens revisjon er{" "}
                  {session.save.currentRevision ?? "nyere enn din"} (din: {session.revision}).
                </span>
                <HStack gap="space-8" wrap>
                  <Button onClick={() => exportJson(draft, draft.metadata.name)} size="small" variant="secondary">
                    Last ned mine endringer (JSON)
                  </Button>
                  <Button onClick={() => void fetchServer()} size="small" variant="secondary">
                    Hent serverens versjon
                  </Button>
                </HStack>
                {conflictError ? (
                  <ProblemMessage error={conflictError}>Kunne ikke hente serverens versjon</ProblemMessage>
                ) : null}
                {serverRecord ? (
                  <VStack gap="space-8">
                    <span>
                      Serverens revisjon {serverRecord.revision}, sist endret av {serverRecord.updatedBy}. Forskjell fra
                      dine endringer: {diffDrafts(serverRecord.draft, draft, { words: false }).items.length} punkter.
                    </span>
                    {confirmAdopt ? (
                      <HStack gap="space-8">
                        <Button
                          data-color="danger"
                          onClick={() => {
                            adoptRecord(serverRecord);
                            setServerRecord(undefined);
                            setConfirmAdopt(false);
                          }}
                          size="small"
                        >
                          Forkast mine endringer og bruk serverens
                        </Button>
                        <Button onClick={() => setConfirmAdopt(false)} size="small" variant="tertiary">
                          Avbryt
                        </Button>
                      </HStack>
                    ) : (
                      <div>
                        <Button onClick={() => setConfirmAdopt(true)} size="small" variant="secondary">
                          Erstatt mine endringer med serverens…
                        </Button>
                      </div>
                    )}
                  </VStack>
                ) : null}
              </VStack>
            </LocalAlert.Content>
          </LocalAlert>
        ) : null}

        {blocker.status === "blocked" ? (
          <LocalAlert status="warning">
            <LocalAlert.Header>
              <LocalAlert.Title as="h2">Du har ulagrede endringer</LocalAlert.Title>
            </LocalAlert.Header>
            <LocalAlert.Content>
              <HStack gap="space-8">
                <Button onClick={() => blocker.reset?.()} size="small">
                  Bli og fortsett
                </Button>
                <Button data-color="danger" onClick={() => blocker.proceed?.()} size="small" variant="secondary">
                  Forlat uten å lagre
                </Button>
              </HStack>
            </LocalAlert.Content>
          </LocalAlert>
        ) : null}

        <HGrid align="start" columns={{ xs: 1, xl: "minmax(0, 3fr) minmax(0, 2fr)" }} gap="space-24">
          <Tabs onChange={setMainTab} size="small" style={{ minWidth: 0 }} value={mainTab}>
            <Tabs.List>
              <Tabs.Tab label="Innhold" value="innhold" />
              <Tabs.Tab label="Datafelt og valg" value="data" />
              <Tabs.Tab label="Scenarier" value="scenarier" />
              <Tabs.Tab label="Metadata" value="metadata" />
            </Tabs.List>
            <Tabs.Panel value={mainTab}>
              <Box paddingBlock="space-16">
                {mainTab === "innhold" ? (
                  <VStack gap="space-16">
                    <TranslationsField
                      label="Tittel"
                      onChange={(title) => update({ ...draft, title })}
                      value={draft.title}
                    />
                    <BlockList
                      blocks={draft.outline}
                      label="Brevets innhold"
                      onChange={(outline) => update({ ...draft, outline })}
                      scope={[]}
                    />
                  </VStack>
                ) : null}
                {mainTab === "data" ? (
                  <VStack gap="space-24">
                    <FieldsPanel draft={draft} onChange={update} />
                    <ChoicesPanel draft={draft} onChange={update} />
                  </VStack>
                ) : null}
                {mainTab === "scenarier" ? (
                  sourceProfile ? (
                    <InlineMessage status="info">
                      Scenarier støttes ikke for importerte kildeprofiler, siden datafeltene ikke kan redigeres her.
                    </InlineMessage>
                  ) : (
                    <ScenariosPanel draft={draft} onChange={update} onSelect={setScenarioId} selectedId={scenarioId} />
                  )
                ) : null}
                {mainTab === "metadata" ? <MetadataPanel draft={draft} onChange={update} /> : null}
              </Box>
            </Tabs.Panel>
          </Tabs>

          <Tabs onChange={setSideTab} size="small" style={{ minWidth: 0 }} value={sideTab}>
            <Tabs.List>
              <Tabs.Tab label="Forhåndsvisning" value="forhandsvisning" />
              <Tabs.Tab
                label={openComments > 0 ? `Gjennomgang (${openComments})` : "Gjennomgang"}
                value="gjennomgang"
              />
              <Tabs.Tab label="Vedlegg" value="vedlegg" />
              <Tabs.Tab label="Kode" value="kode" />
              <Tabs.Tab label="Levering" value="levering" />
            </Tabs.List>
            <Tabs.Panel value={sideTab}>
              <Box paddingBlock="space-16">
                {sideTab === "forhandsvisning" ? (
                  <PreviewPane draft={draft} language={activeLanguage} scenarioId={scenarioId} />
                ) : null}
                {sideTab === "gjennomgang" ? (
                  <VStack gap="space-8">
                    {approve.isError && approve.variables === context ? (
                      <ProblemMessage error={approve.error}>Kunne ikke godkjenne grunnlinje</ProblemMessage>
                    ) : null}
                    <ReviewPanel
                      approveHint={dirty ? "Lagre endringene først." : undefined}
                      approving={approve.isPending}
                      canApproveBaseline={!dirty && editable && !session.pendingWrite}
                      diff={diff}
                      draft={draft}
                      draftAnchor={commentAnchor}
                      onApprove={() => {
                        setNotice(undefined);
                        approve.mutate(context);
                      }}
                      onChange={update}
                      onClearAnchor={() => setCommentAnchor(undefined)}
                      scenarioId={scenarioId}
                    />
                  </VStack>
                ) : null}
                {sideTab === "vedlegg" ? (
                  <AttachmentsPanel draft={draft} draftId={record.id} onChange={update} />
                ) : null}
                {sideTab === "kode" ? <CodePanel draft={draft} /> : null}
                {sideTab === "levering" ? (
                  <DeliveryPanel
                    blocking={blocking}
                    canEdit={canEdit && !archived}
                    dirty={dirty}
                    draftId={record.id}
                    integrations={integrations}
                    onArchive={archive}
                    onArchived={() => void navigate({ to: "/arbeidsutkast" })}
                    onSetStatus={setStatus}
                    revision={session.revision}
                    status={session.status}
                    writing={Boolean(session.pendingWrite)}
                  />
                ) : null}
              </Box>
            </Tabs.Panel>
          </Tabs>
        </HGrid>
      </VStack>
    </EditorProvider>
  );
}

export { EditorPage as default };
