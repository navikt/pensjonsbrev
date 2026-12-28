import { Alert, Box, Button, Heading, HStack, Label, VStack } from "@navikt/ds-react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { createFileRoute, redirect, useNavigate, useParams, useSearch } from "@tanstack/react-router";
import { type AxiosError } from "axios";
import { useCallback, useEffect, useRef, useState } from "react";
import { FormProvider } from "react-hook-form";
import { z } from "zod";

import { getBrev, getBrevInfo, getBrevmetadata, getBrevReservasjon } from "~/api/brev-queries";
import { useGuardedFormSubmit } from "~/Brevredigering/hooks/useGuardedFormSubmit";
import { useOppdaterBrevMutation } from "~/Brevredigering/hooks/useOppdaterBrevMutation";
import {
  type SaksbehandlerValgFormData,
  useSaksbehandlerValgForm,
} from "~/Brevredigering/hooks/useSaksbehandlerValgForm";
import { findFirstUneditedFritekstFocus } from "~/Brevredigering/LetterEditor/actions/common";
import { WarnModal } from "~/Brevredigering/LetterEditor/components/warnModal";
import { useTekstvalgInsertHighlight } from "~/Brevredigering/LetterEditor/hooks/useTekstvalgInsertHighlight";
import { InsertedTekstValgHighlightProvider } from "~/Brevredigering/LetterEditor/InsertedTekstValgHighlight";
import { RedigeringsflateProvider } from "~/Brevredigering/LetterEditor/RedigeringsflateContext";
import { useEditableModelSpecification } from "~/Brevredigering/ModelEditor/ModelEditor";
import { missingEnumMessage } from "~/Brevredigering/ModelEditor/validateTekstvalg";
import { hasOnlyMissingEnums, missingEnum } from "~/Brevredigering/ModelEditor/validation";
import { ApiError } from "~/components/ApiError";
import ArkivertBrev from "~/components/ArkivertBrev";
import BrevmalAlternativer from "~/components/brevmalAlternativer/BrevmalAlternativer";
import { ActiveDocumentProvider } from "~/components/brevOgVedlegg/ActiveDocumentContext";
import { BrevOgVedleggEditor } from "~/components/brevOgVedlegg/BrevOgVedleggEditor";
import { BrevOgVedleggEditorSidepanel } from "~/components/brevOgVedlegg/BrevOgVedleggEditorSidepanel";
import { useActiveDocumentCoordinator } from "~/components/brevOgVedlegg/useActiveDocumentCoordinator";
import { CenteredLoader } from "~/components/CenteredLoader";
import ManagedLetterEditor from "~/components/ManagedLetterEditor/ManagedLetterEditor";
import {
  ManagedLetterEditorContextProvider,
  useManagedLetterEditorContext,
} from "~/components/ManagedLetterEditor/ManagedLetterEditorContext";
import { UnderskriftTextField } from "~/components/ManagedLetterEditor/UnderskriftTextField";
import ReservertBrevError from "~/components/ReservertBrevError";
import { SlettBrev } from "~/components/SlettBrev";
import ThreeSectionLayout from "~/components/ThreeSectionLayout";
import { useBrevEditorWarnings } from "~/hooks/useBrevEditorWarnings";
import { useReleaseReservationOnPageExit } from "~/hooks/useReleaseReservationOnPageExit";
import { useUserInfo } from "~/hooks/useUserInfo";
import { BrevfeilHandlinger } from "~/routes/saksnummer_/$saksId/-components/BrevfeilHandlinger";
import { Route as BrevvelgerRoute } from "~/routes/saksnummer_/$saksId/brevvelger/route";
import { baseSearchSchema } from "~/routes/saksnummer_/$saksId/route";
import { type BrevResponse, type ReservasjonResponse } from "~/types/brev";
import { type PropertyUsage } from "~/types/brevbakerTypes";
import { genericErrorMessage, getErrorMessage } from "~/utils/errorUtils";
import { captureInnblikkVisit, trackEvent } from "~/utils/innblikk";
import { queryFold } from "~/utils/tanstackUtils";

const brevRedigeringSearchSchema = baseSearchSchema.extend({
  vedlegg: z.coerce.string().optional(),
});

export const Route = createFileRoute("/saksnummer_/$saksId/brev/$brevId")({
  params: {
    parse: ({ brevId }) => ({ brevId: z.coerce.number().parse(brevId) }),
  },
  validateSearch: (search) => brevRedigeringSearchSchema.parse(search),
  beforeLoad: ({ search: { vedlegg }, params, location }) => {
    if (vedlegg && /\/brev\/[^/]+\/?$/.test(location.pathname)) {
      throw redirect({
        to: "/saksnummer/$saksId/brev/$brevId/vedlegg/$vedleggId",
        params: { ...params, vedleggId: vedlegg },
        search: { ...location.search, vedlegg: undefined },
        hash: location.hash,
        replace: true,
      });
    }
  },
  component: () => <RedigerBrevPage />,
});

const queryRetries = 3;
const shouldSkipRetry = (status: number | undefined) =>
  status === 404 || status === 409 || status === 422 || status === 423;
const shouldHandleLocally = (status: number | undefined) => shouldSkipRetry(status) || status === 500;

function RedigerBrevPage() {
  const { brevId, saksId } = Route.useParams();
  const { enhetsId, vedtaksId } = Route.useSearch();

  const search = Route.useSearch();
  const navigate = Route.useNavigate();

  const brevQuery = useQuery({
    queryKey: getBrev.queryKey(brevId),
    queryFn: () => getBrev.queryFn(saksId, brevId),
    staleTime: Number.POSITIVE_INFINITY,
    retry: (failureCount: number, error: AxiosError) => {
      return failureCount < queryRetries && !shouldSkipRetry(error.response?.status);
    },
    throwOnError: (error: AxiosError) => !shouldHandleLocally(error.response?.status),
  });

  const brevInfoQuery = useQuery({
    ...getBrevInfo(brevId),
    enabled: brevQuery.isError && brevQuery.error.response?.status === 422,
  });

  useEffect(() => {
    const brev = brevQuery.data;
    if (!brev) return;

    const vedtaksIdFromBrev = brev.info.vedtaksId;
    if (vedtaksIdFromBrev == null) return;

    const vedtaksIdAsString = String(vedtaksIdFromBrev);

    if (search.vedtaksId !== vedtaksIdAsString) {
      navigate({
        unsafeRelative: "path",
        search: (prev) => ({
          ...prev,
          vedtaksId: vedtaksIdAsString,
        }),
        replace: true,
      });
    }
  }, [brevQuery.data, search.vedtaksId, navigate]);

  return queryFold({
    query: brevQuery,
    initial: () => null,
    pending: () => (
      <Box asChild background="default" marginInline="auto" maxWidth="1106px" minWidth="945px">
        <HStack align="stretch" flexGrow="1" gap="space-16" justify="space-around" padding="space-16" wrap={false}>
          <CenteredLoader label="Henter brev..." />
        </HStack>
      </Box>
    ),
    retrying: (failureCount, failureReason) => {
      const errorMessage = getErrorMessage(failureReason).trim();
      const retryErrorMessage =
        !errorMessage || errorMessage === genericErrorMessage
          ? undefined
          : /[.!?]$/.test(errorMessage)
            ? errorMessage
            : `${errorMessage}.`;

      return (
        <Box asChild background="default" marginInline="auto" maxWidth="1106px" minWidth="945px">
          <VStack align="center" flexGrow="1" gap="space-8" justify="center" padding="space-16">
            <CenteredLoader label="Henter brev..." />
            <Alert size="small" variant="warning">
              Klarte ikke å hente brevet. Prøver på nytt (forsøk {failureCount + 1} av {queryRetries + 1})...
              {retryErrorMessage && <p>{`Feilårsak: ${retryErrorMessage}`}</p>}
            </Alert>
          </VStack>
        </Box>
      );
    },
    error: (error) => {
      const errorStatus = error.response?.status;
      if (errorStatus === 423 && error.response?.data) {
        return (
          <ReservertBrevError
            doRetry={brevQuery.refetch}
            onNeiClick={() => navigate({ to: BrevvelgerRoute.fullPath, search: { enhetsId, vedtaksId } })}
            reservasjon={error.response.data as ReservasjonResponse}
          />
        );
      }
      if (errorStatus === 409) {
        return (
          <ArkivertBrev
            onGaTilBrevbehandler={() =>
              navigate({
                to: "/saksnummer/$saksId/brevbehandler",
                params: { saksId },
                search: { enhetsId, vedtaksId },
              })
            }
          />
        );
      }
      if (errorStatus === 404) {
        return (
          <VStack align="center" flexGrow="1" gap="space-8" padding="space-24">
            <ApiError error={error} title="Finner ikke brevet i databasen" />
            <HStack gap="space-8">
              <Button
                onClick={() =>
                  navigate({
                    to: "/saksnummer/$saksId/brevvelger",
                    params: { saksId },
                    search: { enhetsId, vedtaksId },
                  })
                }
                size="small"
                variant="secondary"
              >
                Gå til brevvelger
              </Button>
              <Button
                onClick={() =>
                  navigate({
                    to: "/saksnummer/$saksId/brevbehandler",
                    params: { saksId },
                    search: { enhetsId, vedtaksId },
                  })
                }
                size="small"
                variant="secondary"
              >
                Gå til brevbehandler
              </Button>
            </HStack>
          </VStack>
        );
      }
      if (errorStatus === 422) {
        const draftTitle = brevInfoQuery.data?.brevtittel;
        const statusType = brevInfoQuery.data?.status.type;
        const canDeleteDraft =
          brevInfoQuery.isSuccess &&
          brevInfoQuery.fetchStatus === "idle" &&
          (statusType === "Kladd" || statusType === "UnderRedigering");
        const resolvedVedtaksId = vedtaksId ?? brevInfoQuery.data?.vedtaksId?.toString();
        return (
          <VStack align="center" flexGrow="1" gap="space-8" padding="space-24">
            <ApiError error={error} title="En feil skjedde ved henting av brev" />
            <BrevfeilHandlinger brevInfo={vedtaksId === undefined ? brevInfoQuery : undefined}>
              {canDeleteDraft && (
                <SlettBrev
                  alignEnd={false}
                  brevId={brevId}
                  buttonText="Slett kladd"
                  modalTexts={{
                    heading: "Vil du slette kladden?",
                    body: draftTitle
                      ? `Kladden «${draftTitle}» vil bli slettet, og du kan ikke angre denne handlingen.`
                      : "Kladden vil bli slettet, og du kan ikke angre denne handlingen.",
                    buttonYes: "Ja, slett kladden",
                    buttonNo: "Nei, behold kladden",
                  }}
                  onSlettSuccess={() =>
                    navigate({
                      to: "/saksnummer/$saksId/brevvelger",
                      params: { saksId },
                      search: { enhetsId, vedtaksId: resolvedVedtaksId },
                    })
                  }
                  sakId={saksId}
                />
              )}
              <Button
                onClick={() =>
                  navigate({
                    to: "/saksnummer/$saksId/brevvelger/kladd/$kladdId",
                    params: { saksId, kladdId: brevId },
                    search: { enhetsId, vedtaksId: resolvedVedtaksId },
                  })
                }
                size="small"
                variant="secondary"
              >
                Gå til brevvelger
              </Button>
              <Button
                onClick={() =>
                  navigate({
                    to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
                    params: { saksId, brevId },
                    search: { enhetsId, vedtaksId: resolvedVedtaksId },
                  })
                }
                size="small"
                variant="secondary"
              >
                Gå til brevbehandler
              </Button>
            </BrevfeilHandlinger>
          </VStack>
        );
      }
      if (errorStatus === 500) {
        return (
          <VStack align="center" flexGrow="1" gap="space-8" padding="space-24">
            <ApiError error={error} title="En feil skjedde ved henting av brev" />
            <HStack gap="space-8">
              <Button
                onClick={() =>
                  navigate({
                    to: "/saksnummer/$saksId/brevvelger/kladd/$kladdId",
                    params: { saksId, kladdId: brevId },
                    search: { enhetsId, vedtaksId },
                  })
                }
                size="small"
                variant="secondary"
              >
                Gå til brevvelger
              </Button>
              <Button
                onClick={() =>
                  navigate({
                    to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
                    params: { saksId, brevId },
                    search: { enhetsId, vedtaksId },
                  })
                }
                size="small"
                variant="secondary"
              >
                Gå til brevbehandler
              </Button>
            </HStack>
          </VStack>
        );
      }
      return <ApiError error={error} title="En feil skjedde ved henting av brev" />;
    },
    success: (brev) => (
      <RedigeringsflateProvider redigeringsflate="saksbehandler-redigering">
        <ManagedLetterEditorContextProvider brev={brev}>
          <RedigerBrev brev={brev} doReload={brevQuery.refetch} saksId={saksId} vedtaksId={vedtaksId} />
        </ManagedLetterEditorContextProvider>
      </RedigeringsflateProvider>
    ),
  });
}

function RedigerBrev({
  brev,
  doReload,
  saksId,
  vedtaksId,
}: {
  brev: BrevResponse;
  doReload: () => void;
  saksId: string;
  vedtaksId: string | undefined;
}) {
  const navigate = useNavigate({ from: Route.fullPath });
  const { enhetsId } = Route.useSearch();
  const activeVedlegg = useParams({
    from: "/saksnummer_/$saksId/brev/$brevId/vedlegg/$vedleggId",
    shouldThrow: false,
    select: (params) => params.vedleggId,
  });
  const editorStartTime = useRef(Date.now());
  const currentUser = useUserInfo();

  const navigateToDocument = useCallback(
    (vedleggId: string | undefined) =>
      vedleggId === undefined
        ? navigate({ to: Route.fullPath, search: (prev) => ({ ...prev, vedlegg: undefined }), replace: true })
        : navigate({
            to: "/saksnummer/$saksId/brev/$brevId/vedlegg/$vedleggId",
            params: (params) => ({ ...params, vedleggId }),
            search: (prev) => ({ ...prev, vedlegg: undefined }),
            replace: true,
          }),
    [navigate],
  );
  const documentCoordinator = useActiveDocumentCoordinator({
    saksId,
    brevId: brev.info.id,
    activeVedleggId: activeVedlegg,
    redigeringsflate: "saksbehandler-redigering",
    navigateToDocument,
  });

  const {
    editorState,
    redigertBrev,
    setEditorState,
    awaitingValgMerge,
    resetting,
    registerSaveErrorReset,
    savePendingChangesAndGetState,
  } = useManagedLetterEditorContext();

  const { highlightedIds, beforeTekstvalgChange } = useTekstvalgInsertHighlight({
    lagretRedigertBrev: brev.redigertBrev,
    editorState,
    setEditorState,
  });

  const navigateToBrevbehandler = () =>
    navigate({
      to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
      params: { saksId, brevId: brev.info.id },
      search: { enhetsId, vedtaksId },
    });

  const navigateToBrevvelger = async () => {
    if (!(await documentCoordinator.savePendingDocuments())) return;

    await navigate({
      to: "/saksnummer/$saksId/brevvelger/kladd/$kladdId",
      params: { saksId, kladdId: brev.info.id },
      search: (search) => ({ ...search, vedlegg: undefined }),
    });
  };

  const brevmal = useQuery({
    ...getBrevmetadata,
    select: (data) => data.find((brevmal) => brevmal.id === brev.info.brevkode),
  });

  const showDebug = useSearch({
    strict: false,
    select: (search: Record<string, unknown>) => search?.debug === "true" || search?.debug === true,
  });

  const { oppdaterBrevMutation } = useOppdaterBrevMutation(saksId);
  const [finalizing, setFinalizing] = useState(false);
  const finalizingRef = useRef(false);
  const restoreFocusFromOutside = useRef(false);

  const { fields: saksbehandlerValgFields } = useEditableModelSpecification(
    brev.info.brevkode,
    brev.propertyUsage ?? undefined,
  );
  const { form, onValgChange, flushPendingChange } = useSaksbehandlerValgForm({
    numberFields: saksbehandlerValgFields
      .filter(([, field]) => field.type === "scalar" && field.kind === "NUMBER")
      .map(([name]) => name),
    isLocked: () => finalizingRef.current,
    onBeforeChange: (valg) => {
      beforeTekstvalgChange(valg, redigertBrev);
      oppdaterBrevMutation.reset();
    },
  });

  const queryClient = useQueryClient();
  const { getWarning: getWarningForDocument, findMissingSaksbehandlerValg } = useBrevEditorWarnings({
    getMissingInRenderedVedleggCount: documentCoordinator.getMissingInRenderedCount,
    brevkode: brev.info.brevkode,
    form,
    redigertBrev: editorState.redigertBrev,
    propertyUsage: brev.propertyUsage ?? undefined,
  });

  const stopFinalizing = () => {
    finalizingRef.current = false;
    setFinalizing(false);
  };

  const preparedSubmitRef = useRef(false);
  const warningDocumentRef = useRef(editorState.redigertBrev);
  // The save response resets the form before unset fields re-register, so check the submitted choices instead.
  const warningValgRef = useRef<SaksbehandlerValgFormData["saksbehandlerValg"] | undefined>(undefined);
  // The pending save can make more tekstvalg relevant before the new propertyUsage has re-rendered.
  const warningPropertyUsageRef = useRef<PropertyUsage[] | undefined>(undefined);

  const prepareForWarning = async (values: SaksbehandlerValgFormData) => {
    if (finalizingRef.current || !flushPendingChange(values.saksbehandlerValg)) return false;

    finalizingRef.current = true;
    setFinalizing(true);
    try {
      const state = await savePendingChangesAndGetState();
      warningDocumentRef.current = state.redigertBrev;
      warningValgRef.current = values.saksbehandlerValg;
      warningPropertyUsageRef.current =
        queryClient.getQueryData<BrevResponse>(getBrev.queryKey(brev.info.id))?.propertyUsage ?? undefined;
      return true;
    } catch (error) {
      stopFinalizing();
      throw error;
    }
  };

  const getWarning = async (missingEnumErrors: boolean) => {
    try {
      const missingValg = findMissingSaksbehandlerValg(warningValgRef.current, warningPropertyUsageRef.current);
      for (const key of missingValg) {
        form.setError(`saksbehandlerValg.${key}`, { type: missingEnum, message: missingEnumMessage });
      }
      let warning = await getWarningForDocument(
        warningDocumentRef.current,
        warningValgRef.current,
        warningPropertyUsageRef.current,
      );
      if (missingEnumErrors && warningPropertyUsageRef.current === undefined) {
        if (warning?.kind === "fritekst") {
          warning = { kind: "fritekstOgTekstValg", count: warning.count };
        } else if (!warning || warning.kind === "avsnittIkkeIMal") {
          warning = { kind: "tekstValg" };
        }
      }
      if (warning) {
        stopFinalizing();
      } else {
        preparedSubmitRef.current = true;
      }
      return warning;
    } catch (error) {
      stopFinalizing();
      throw error;
    }
  };

  const onSubmit = async (values: SaksbehandlerValgFormData, navigateDone?: () => void) => {
    const alreadyPrepared = preparedSubmitRef.current;
    preparedSubmitRef.current = false;
    if (finalizingRef.current && !alreadyPrepared) return;
    const submitVisit = captureInnblikkVisit();
    if (!alreadyPrepared) {
      finalizingRef.current = true;
      setFinalizing(true);
    }

    // An attachment is saved through its own endpoint, so it must be persisted while the reservation is
    // still held. The final submit releases the reservation, so a failed attachment save must stop it.
    if (activeVedlegg !== undefined) {
      try {
        if (!(await documentCoordinator.savePendingDocuments())) {
          stopFinalizing();
          return;
        }
      } catch (error) {
        stopFinalizing();
        throw error;
      }
    }

    oppdaterBrevMutation.reset();
    oppdaterBrevMutation.mutate(
      {
        saksbehandlerValg: values.saksbehandlerValg,
        frigiReservasjon: true,
      },
      {
        onSuccess: () => {
          stopFinalizing();
          const varighetSekunder = Math.round((Date.now() - editorStartTime.current) / 1000);
          trackEvent(
            "tid brukt i editor",
            {
              brevId: brev.info.id,
              brevkode: brev.info.brevkode,
              spraak: brev.info.spraak,
              varighetSekunder,
              varighetMinutter: Math.round(varighetSekunder / 60),
            },
            submitVisit,
          );
          navigateDone?.();
        },
        onError: stopFinalizing,
      },
    );
  };

  const { guardedSubmit, warnModalProps } = useGuardedFormSubmit({
    form,
    getWarning,
    beforeGetWarning: prepareForWarning,
    canSubmitWithErrors: hasOnlyMissingEnums,
    onConfirmedSubmit: (values) => onSubmit(values, navigateToBrevbehandler),
    // Validation errors are rendered in the brevmal panel, which is hidden while the sidepanel shows
    // the vedlegg tab. Switch back to the letter so the user can see why the submit was rejected.
    onInvalidSubmit: () => void documentCoordinator.selectDocument(undefined),
    onWarnModalClosed: (warn) => {
      if (warn?.kind === "fritekst" || warn?.kind === "fritekstOgTekstValg") {
        const focus = findFirstUneditedFritekstFocus(editorState.redigertBrev);
        if (focus) {
          setEditorState((s) => ({ ...s, focus }));
        }
      }
    },
  });

  const reservasjonQuery = useQuery({
    queryKey: getBrevReservasjon.querykey(brev.info.id),
    queryFn: () => getBrevReservasjon.queryFn(brev.info.id),
    refetchInterval: 10_000,
  });

  useReleaseReservationOnPageExit({
    enabled: reservasjonQuery.isSuccess,
    brevId: brev.info.id,
    beforeRelease: documentCoordinator.savePendingDocuments,
    currentUserNavIdent: currentUser?.navident,
    reservationOwnerNavIdent: reservasjonQuery.data?.reservertAv.id,
  });

  const saving = finalizing || oppdaterBrevMutation.isPending;
  const freeze = saving || awaitingValgMerge;
  const error = oppdaterBrevMutation.isError;
  const hasUnsavedValg = form.formState.isDirty;

  useEffect(() => {
    // Saving text cannot resolve a failure to save values that still only exist in the form.
    registerSaveErrorReset(hasUnsavedValg ? null : oppdaterBrevMutation.reset);
    return () => registerSaveErrorReset(null);
  }, [hasUnsavedValg, oppdaterBrevMutation.reset, registerSaveErrorReset]);

  return (
    <FormProvider {...form}>
      <Box asChild background="default" maxWidth="1106px" minWidth="945px">
        <VStack asChild height="100%" marginInline="auto">
          <form
            onKeyDownCapture={() => {
              restoreFocusFromOutside.current = false;
            }}
            onPointerDownCapture={() => {
              restoreFocusFromOutside.current = false;
            }}
            onSubmit={guardedSubmit}
          >
            <WarnModal {...warnModalProps} />
            <ReservertBrevError
              doRetry={doReload}
              onNeiClick={() => navigate({ to: BrevvelgerRoute.fullPath, search: { enhetsId, vedtaksId } })}
              reservasjon={reservasjonQuery.data}
            />
            <ActiveDocumentProvider
              activeVedleggId={documentCoordinator.activeVedleggId}
              onSelectDocument={documentCoordinator.selectDocument}
              redigeringsflate="saksbehandler-redigering"
              registerVedleggMissingInRendered={documentCoordinator.registerVedleggMissingInRendered}
              registerVedleggSave={documentCoordinator.registerVedleggSave}
            >
              <ThreeSectionLayout
                bottom={
                  <HStack justify="space-between" width="100%">
                    <Button
                      disabled={documentCoordinator.savingPendingDocuments}
                      onClick={navigateToBrevvelger}
                      size="small"
                      type="button"
                      variant="tertiary"
                    >
                      Tilbake til brevvelger
                    </Button>
                    <Button loading={saving || documentCoordinator.savingPendingDocuments} size="small" type="submit">
                      <HStack align="center" gap="space-8">
                        <Label size="small">Fortsett</Label>
                      </HStack>
                    </Button>
                  </HStack>
                }
                bottomJustify="space-between"
                left={
                  <BrevOgVedleggEditorSidepanel
                    brevId={brev.info.id}
                    brevmalPanel={
                      <VStack gap="space-12" paddingBlock="space-16 space-0">
                        <Heading level="2" size="small" spacing>
                          {brevmal.data?.name}
                        </Heading>
                        <div
                          onClickCapture={(event) => {
                            restoreFocusFromOutside.current =
                              event.detail > 0 &&
                              event.target instanceof HTMLInputElement &&
                              (event.target.type === "checkbox" || event.target.type === "radio");
                          }}
                        >
                          <BrevmalAlternativer
                            brevkode={brev.info.brevkode}
                            propertyUsage={brev.propertyUsage ?? undefined}
                            readOnly={finalizing || oppdaterBrevMutation.isPending || resetting}
                            submitOnChange={onValgChange}
                          />
                        </div>
                        <UnderskriftTextField
                          of="Saksbehandler"
                          readOnly={finalizing || oppdaterBrevMutation.isPending || resetting}
                        />
                      </VStack>
                    }
                    saksId={saksId}
                  />
                }
                right={
                  <BrevOgVedleggEditor
                    brev={brev}
                    freeze={oppdaterBrevMutation.isPending || awaitingValgMerge}
                    renderBrev={() => (
                      <InsertedTekstValgHighlightProvider ids={highlightedIds}>
                        <ManagedLetterEditor
                          canReset
                          error={error}
                          freeze={freeze}
                          restoreFocusFromOutside={restoreFocusFromOutside}
                          showDebug={showDebug}
                        />
                      </InsertedTekstValgHighlightProvider>
                    )}
                    saksId={saksId}
                  />
                }
                rightColumnWidth="minmax(640px, 694px)"
              />
            </ActiveDocumentProvider>
          </form>
        </VStack>
      </Box>
    </FormProvider>
  );
}
