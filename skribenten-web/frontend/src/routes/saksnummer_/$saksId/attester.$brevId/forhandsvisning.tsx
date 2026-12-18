import { ArrowLeftIcon, ArrowRightIcon } from "@navikt/aksel-icons";
import { Alert, BodyShort, Box, Button, Heading, HStack, Label, Modal, Skeleton, VStack } from "@navikt/ds-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createFileRoute, useNavigate } from "@tanstack/react-router";
import { type AxiosError } from "axios";
import { useState } from "react";

import { attesteringBrevKeys, getBrevAttestering } from "~/api/brev-queries";
import { hentPdfForAttestering, sendBrev } from "~/api/sak-api-endpoints";
import { SOFT_HYPHEN } from "~/Brevredigering/LetterEditor/model/utils";
import { ApiError } from "~/components/ApiError";
import { distribusjonstypeTilText } from "~/components/kvitterteBrev/KvitterteBrevUtils";
import OppsummeringAvMottaker from "~/components/OppsummeringAvMottaker";
import ThreeSectionLayout from "~/components/ThreeSectionLayout";
import { useModalSendLock } from "~/hooks/useModalSendLock";
import { type BestillBrevResponse, type BrevResponse } from "~/types/brev";
import { trackEvent } from "~/utils/innblikk";

import BrevForhåndsvisning from "../brevbehandler/-components/BrevForhåndsvisning";
import { useSendtBrev } from "../kvittering/-components/SendtBrevContext";

export const Route = createFileRoute("/saksnummer_/$saksId/attester/$brevId/forhandsvisning")({
  component: () => <VedtakForhåndsvisningWrapper />,
});

const VedtakForhåndsvisningWrapper = () => {
  const { saksId, brevId } = Route.useParams();
  const hentBrevQuery = useQuery(getBrevAttestering(saksId, Number(brevId)));

  if (hentBrevQuery.isError) {
    return <ApiError error={hentBrevQuery.error} title="En feil skjedde ved henting av vedtaksbrev" />;
  }

  return (
    <VedtaksForhåndsvisning brev={hentBrevQuery.data} isBrevFresh={hentBrevQuery.isFetchedAfterMount} saksId={saksId} />
  );
};

type PdfStatus = "ready" | "fetching" | "unavailable";

const VedtaksForhåndsvisning = (props: { saksId: string; brev?: BrevResponse; isBrevFresh: boolean }) => {
  const { brevId } = Route.useParams();
  const navigate = useNavigate({ from: Route.fullPath });
  const [vilSendeBrev, setVilSendeBrev] = useState(false);

  // Brevet hentes alltid på nytt ved mount, og vi venter på det ferske svaret før pdf-en hentes,
  // slik at pdf-en alltid samsvarer med gjeldende redigertBrevHash.
  //
  // Dette hviler på at spørringen bruker standard staleTime (0): dataen er stale med én gang, og
  // React Querys standard refetchOnMount henter derfor på nytt ved hver mount. staleTime løses per
  // observer, så `staleTime: Number.POSITIVE_INFINITY` i redigering.tsx - som deler queryKey med
  // denne - påvirker oss ikke her.
  //
  // ADVARSEL: setter noen en staleTime for brevspørringen (i getBrevAttestering,
  // queryClient.setQueryDefaults eller defaultOptions.queries på klienten i main.tsx), slutter
  // refetchOnMount å utløses. Da kan isBrevFresh bli true på cachet data, og vi risikerer å vise
  // en pdf som hører til en utdatert redigertBrevHash. Backend avviser sending hvis grunnlaget for
  // den lagrede pdf-en ikke samsvarer med grunnlaget for forhåndsvisningen.
  const isBrevReady = props.brev !== undefined && props.isBrevFresh;
  const hentPdfQuery = useQuery({
    queryKey: hentPdfForAttestering.queryKey(Number(brevId), props.brev?.redigertBrevHash),
    queryFn: () => hentPdfForAttestering.queryFn(props.saksId, Number(brevId)),
    enabled: isBrevReady,
    refetchOnWindowFocus: false,
  });

  // !isBrevReady må sjekkes aller først. Uten hash blir nøkkelen ["hentPdfForAttestering", brevId], og
  // det kan allerede ligge en pdf i cachen der fra et tidligere besøk på denne siden.
  // `enabled: false` hindrer at vi henter, men ikke at hentPdfQuery.data leser den cachede verdien.
  // Deretter "fetching": ved en bakgrunns-refetch ligger forrige pdf fortsatt i data.
  // isSuccess trengs i tillegg til null-sjekken, fordi React Query beholder forrige data når en
  // refetch feiler (status blir "error") - da viser forhåndsvisningen feil, og vi skal ikke kunne
  // sende.
  // data === null betyr at brevet ikke har noen pdf (queryFn gir null ved 404).
  const pdfStatus: PdfStatus =
    !isBrevReady || hentPdfQuery.isFetching
      ? "fetching"
      : hentPdfQuery.isSuccess && hentPdfQuery.data !== null
        ? "ready"
        : "unavailable";

  return (
    <VStack height="100%">
      {vilSendeBrev && props.brev && (
        <SendBrevModal
          brevId={props.brev.info.id.toString()}
          dokumentrevisjon={pdfStatus === "ready" ? hentPdfQuery.data?.dokumentrevisjon : undefined}
          onClose={() => setVilSendeBrev(false)}
          pdfStatus={pdfStatus}
          saksId={props.saksId}
          åpen={vilSendeBrev}
        />
      )}
      <ThreeSectionLayout
        bottom={
          <HStack gap="space-20">
            <Button
              disabled={props.brev === undefined}
              icon={<ArrowLeftIcon />}
              onClick={() => {
                if (!props.brev) return;
                navigate({
                  to: "/saksnummer/$saksId/attester/$brevId/redigering",
                  params: {
                    saksId: props.saksId,
                    brevId: props.brev.info.id.toString(),
                  },
                  search: {
                    vedtaksId: props.brev.info.vedtaksId?.toString() ?? undefined,
                    enhetsId: props.brev.info.avsenderEnhet.enhetNr.toString(),
                  },
                });
              }}
              size="small"
              type="button"
              variant="secondary"
            >
              Tilbake til redigering
            </Button>
            <Button
              disabled={pdfStatus !== "ready"}
              icon={<ArrowRightIcon />}
              iconPosition="right"
              // Kun spinner når pdf-en faktisk hentes. pdfStatus er "fetching" allerede fra første
              // paint mens brevet lastes, og da ville knappen snurret gjennom hele innlastingen.
              loading={isBrevReady && hentPdfQuery.isFetching}
              onClick={() => setVilSendeBrev(true)}
              size="small"
              type="button"
            >
              Send brev
            </Button>
          </HStack>
        }
        left={
          // Aksel-Skeleton setter aria-hidden internt, så venstre kolonne er usynlig for skjermlesere
          // mens den laster. aria-busy + status-regionen under gir den en stemme. Regionen må rendres
          // i begge tilstander, ellers finnes den ikke i DOM-en når teksten endres og annonseres ikke.
          // Paddingen ligger på ytre Box og deles av skeleton- og innholds-grenen, slik at den ikke
          // hopper når brevet blir klart.
          <Box
            aria-busy={!isBrevReady}
            paddingBlock={{ xs: "space-12", lg: "space-16" }}
            paddingInline={{ xs: "space-12", lg: "space-24" }}
          >
            <span className="aksel-sr-only" role="status">
              {isBrevReady ? "Brevinformasjon lastet" : "Henter brevinformasjon…"}
            </span>
            {!isBrevReady || props.brev === undefined ? (
              <VStack gap="space-12">
                <Skeleton height={28} variant="rectangle" width="80%" />
                <VStack gap="space-16">
                  <Skeleton height={96} variant="rectangle" width="100%" />
                  <VStack gap="space-4">
                    <Skeleton height={20} variant="rectangle" width="50%" />
                    <Skeleton height={20} variant="rectangle" width="70%" />
                  </VStack>
                </VStack>
              </VStack>
            ) : (
              <VStack gap="space-12">
                <Heading size="small">{props.brev.info.brevtittel}</Heading>
                <VStack gap="space-16">
                  <OppsummeringAvMottaker mottaker={props.brev.info.mottaker ?? null} saksId={props.saksId} withTitle />
                  <VStack gap="space-4">
                    <Label size="small">Distribusjonstype</Label>
                    <BodyShort size="small">{distribusjonstypeTilText(props.brev.info.distribusjonstype)}</BodyShort>
                    {props.brev.info.distribusjonstype === "LOKALPRINT" && (
                      <Alert size="small" variant="warning">
                        Du må åpne PDF og skrive ut brevet etter du har trykket på send brev.
                      </Alert>
                    )}
                  </VStack>
                </VStack>
              </VStack>
            )}
          </Box>
        }
        right={
          <BrevForhåndsvisning
            brevId={Number(brevId)}
            pdfKilde="attestering"
            redigertBrevHash={props.brev?.redigertBrevHash}
            saksId={props.saksId}
            waitingForFreshBrev={!isBrevReady}
          />
        }
      />
    </VStack>
  );
};

type Sendefeil = { tittel: string; melding: string };

// 409 means the letter or its PDF changed after it was previewed; 422 that it isn't ready to send, e.g. because
// a newer template uses an unanswered tekstvalg. Both are shown in the modal instead of on the receipt page.
const sendefeilIModal = (error: AxiosError): Sendefeil | undefined => {
  const status = error.response?.status;
  if (status !== 409 && status !== 422) return undefined;

  const data = error.response?.data as Partial<Sendefeil> | undefined;
  if (status === 409) {
    return {
      tittel: data?.tittel ?? "Brevet er endret",
      melding: data?.melding ?? "Kontroller forhåndsvisningen og prøv igjen.",
    };
  }
  return {
    tittel: data?.tittel ?? "Brevet kan ikke sendes",
    melding: [data?.melding, "Be saksbehandler om å åpne brevet for redigering igjen og rette det."]
      .filter(Boolean)
      .join(" "),
  };
};

const SendBrevModal = (props: {
  saksId: string;
  brevId: string;
  dokumentrevisjon?: string;
  pdfStatus: PdfStatus;
  åpen: boolean;
  onClose: () => void;
}) => {
  const { setBrevResult } = useSendtBrev();
  const navigate = useNavigate({ from: Route.fullPath });

  const queryClient = useQueryClient();
  const [sendError, setSendError] = useState<Sendefeil>();
  const { sending, run, modalProps } = useModalSendLock();

  const cachedBrevData = queryClient.getQueryData<BrevResponse>(attesteringBrevKeys.id(Number(props.brevId)));

  const navigateToKvittering = () =>
    navigate({
      to: "/saksnummer/$saksId/attester/$brevId/kvittering",
      params: { saksId: props.saksId, brevId: props.brevId },
      search: {
        vedtaksId: cachedBrevData!.info.vedtaksId?.toString() ?? undefined,
        enhetsId: cachedBrevData!.info.avsenderEnhet.enhetNr.toString(),
      },
    });

  const sendBrevMutation = useMutation<BestillBrevResponse, AxiosError, string>({
    mutationFn: (dokumentrevisjon) => sendBrev(props.saksId, props.brevId, dokumentrevisjon),
    onSuccess: (response) => {
      trackEvent("brev sendt", {
        brevId: Number(props.brevId),
        brevkode: cachedBrevData?.info.brevkode,
        spraak: cachedBrevData?.info.spraak,
        type: "attestering",
      });

      setBrevResult(props.brevId, {
        status: "success",
        brevInfo: cachedBrevData!.info,
        response,
      });
      props.onClose();
      navigateToKvittering();
    },
    onError: async (error) => {
      const feil = sendefeilIModal(error);
      if (feil) {
        setSendError(feil);
        if (error.response?.status === 409) {
          await Promise.all([
            queryClient.invalidateQueries({ queryKey: attesteringBrevKeys.id(Number(props.brevId)), exact: true }),
            queryClient.invalidateQueries({ queryKey: hentPdfForAttestering.queryKey(Number(props.brevId)) }),
          ]);
        }
        return;
      }
      setBrevResult(props.brevId, {
        status: "error",
        brevInfo: cachedBrevData!.info,
        error,
      });
      props.onClose();
      navigateToKvittering();
    },
  });
  const onSend = () =>
    run(async () => {
      if (!cachedBrevData || props.pdfStatus !== "ready" || !props.dokumentrevisjon) return;
      setSendError(undefined);
      await sendBrevMutation.mutateAsync(props.dokumentrevisjon).catch(() => undefined);
    });
  if (!cachedBrevData) {
    return (
      <Modal
        header={{ heading: "Vil du sende brevet?", size: "small" }}
        onClose={props.onClose}
        open={props.åpen}
        portal
        size="small"
        width={450}
      >
        <Modal.Body>
          <BodyShort>Klarte ikke å hente brev{SOFT_HYPHEN}informasjon - prøv på nytt senere.</BodyShort>
        </Modal.Body>
        <Modal.Footer>
          <Button onClick={props.onClose} size="small">
            Lukk
          </Button>
        </Modal.Footer>
      </Modal>
    );
  }
  return (
    <Modal
      header={{
        heading: "Vil du sende brevet?",
        size: "small",
        closeButton: !sending,
      }}
      {...modalProps}
      onClose={props.onClose}
      open={props.åpen}
      portal
      size="small"
      width={450}
    >
      <Modal.Body>
        <BodyShort>Du kan ikke angre denne handlingen.</BodyShort>
        {sendError && (
          <Alert size="small" variant="error">
            <Heading level="2" size="xsmall" spacing>
              {sendError.tittel}
            </Heading>
            {sendError.melding}
          </Alert>
        )}
      </Modal.Body>
      <Modal.Footer>
        <HStack gap="space-16">
          <Button disabled={sending} onClick={props.onClose} size="small" type="button" variant="tertiary">
            Avbryt
          </Button>
          <Button
            disabled={props.pdfStatus !== "ready"}
            loading={sending || props.pdfStatus === "fetching"}
            onClick={onSend}
            size="small"
            type="button"
          >
            Ja, send brevet
          </Button>
        </HStack>
      </Modal.Footer>
    </Modal>
  );
};
