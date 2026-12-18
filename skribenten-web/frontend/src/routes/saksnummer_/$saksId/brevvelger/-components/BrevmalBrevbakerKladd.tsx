import { ArrowCirclepathReverseIcon, PencilIcon } from "@navikt/aksel-icons";
import { BodyShort, Button, Heading, HStack, Label, Loader, Spacer, Tag, VStack } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";
import { useLayoutEffect } from "react";

import { hentAlleBrevInfoForSak } from "~/api/sak-api-endpoints";
import { ApiError } from "~/components/ApiError";
import { Divider } from "~/components/Divider";
import { EndreMottakerModal } from "~/components/endreMottaker/EndreMottakerModal";
import LetterTemplateTags from "~/components/LetterTemplateTags";
import OppsummeringAvMottaker from "~/components/OppsummeringAvMottaker";
import { SlettBrev } from "~/components/SlettBrev";
import { useEndreMottaker } from "~/hooks/useEndreMottaker";
import { type LetterMetadata } from "~/types/apiTypes";
import { type BrevInfo } from "~/types/brev";
import { SPRAAK_ENUM_TO_TEXT } from "~/types/nameMappings";
import { erBrevArkivert } from "~/utils/brevUtils";
import { getClickTrackingAttributes } from "~/utils/clickTracking";
import { trackMottakerClick } from "~/utils/mottakerTracking";

import Oppsummeringspar from "../../kvittering/-components/Oppsummeringspar";
import { Route } from "../route";
import { useBrevvelger } from "./BrevvelgerContext";

export const BrevmalBrevbakerKladd = (props: {
  saksId: string;
  brevId: number;
  brevmetadata: Record<string, LetterMetadata>;
}) => {
  const brevQuery = useQuery({
    queryKey: hentAlleBrevInfoForSak.queryKey(props.saksId.toString()),
    queryFn: () => hentAlleBrevInfoForSak.queryFn(props.saksId.toString()),
    select: (data) => data?.find((b) => b.id === props.brevId),
  });

  const brev = brevQuery.data;
  const brevExists = brev !== undefined;
  const letterMetadataForBrev = brevExists ? props.brevmetadata[brev.brevkode] : undefined;

  return (
    <>
      {brevQuery.isPending && <Loader />}
      {brevQuery.isError && <ApiError error={brevQuery.error} title="Klarte ikke hente brev" />}
      {brevQuery.isSuccess && !brevExists && <BrevIkkeFunnet brevId={props.brevId} />}
      {brevQuery.isSuccess && brevExists && (
        <Brevmal brev={brev} letterMetadata={letterMetadataForBrev} saksId={props.saksId} />
      )}
    </>
  );
};

const BrevIkkeFunnet = (props: { brevId: number }) => {
  return (
    <div>
      <BodyShort>Brev med id {props.brevId} ble ikke funnet</BodyShort>
    </div>
  );
};

const Brevmal = (props: { saksId: string; brev: BrevInfo; letterMetadata?: LetterMetadata }) => {
  const { saksId, brev } = props;
  const { registerSubmit } = useBrevvelger();
  const navigate = useNavigate({ from: Route.fullPath });
  const { enhetsId, vedtaksId } = Route.useSearch();

  const {
    modalÅpen,
    åpneModal,
    lukkModal,
    endreMottaker,
    resetEndreMottaker,
    endreMottakerError,
    endreMottakerIsPending,
    fjernMottaker,
    fjernMottakerIsPending,
  } = useEndreMottaker(props.saksId, props.brev.id);

  useLayoutEffect(() => {
    return registerSubmit({
      onClick: () => {
        if (erBrevArkivert(brev)) {
          return navigate({
            to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
            params: { saksId, brevId: brev.id },
            search: { enhetsId, vedtaksId },
          });
        } else {
          return navigate({
            to: "/saksnummer/$saksId/brev/$brevId",
            params: { saksId: saksId, brevId: brev.id },
            search: { enhetsId, vedtaksId },
          });
        }
      },
    });
  }, [registerSubmit, saksId, brev, navigate, enhetsId, vedtaksId]);

  return (
    <VStack flexGrow="1" gap="space-16">
      <VStack align="start" gap="space-16">
        {!erBrevArkivert(props.brev) && (
          <SlettBrev
            brevId={props.brev.id}
            buttonText="Slett kladd"
            modalTexts={{
              heading: "Vil du slette kladden?",
              body: "Kladden vil bli slettet, og du kan ikke angre denne handlingen.",
              buttonYes: "Ja, slett kladden",
              buttonNo: "Nei, behold kladden",
            }}
            onSlettSuccess={() =>
              navigate({
                to: "/saksnummer/$saksId/brevvelger",
                params: { saksId: props.saksId },
                search: { enhetsId, vedtaksId },
              })
            }
            sakId={props.saksId}
          />
        )}
        <VStack align="start" gap="space-8">
          <Heading size="small">{props.brev.brevtittel}</Heading>
          <HStack gap="space-8">
            {props.letterMetadata ? (
              <LetterTemplateTags letterTemplate={props.letterMetadata} />
            ) : (
              <BodyShort>Fant ikke brev-metadata for å finne brevsystem</BodyShort>
            )}
            {props.letterMetadata?.redigerbart && (
              <Tag data-color="neutral" size="small" variant="moderate">
                Redigerbar
              </Tag>
            )}
          </HStack>
        </VStack>
      </VStack>
      <Divider />
      <VStack gap="space-24">
        {erBrevArkivert(props.brev) ? (
          <OppsummeringAvMottaker mottaker={props.brev.mottaker ?? null} saksId={props.saksId} withTitle />
        ) : (
          <VStack gap="space-4">
            {modalÅpen && (
              <EndreMottakerModal
                error={endreMottakerError}
                isPending={endreMottakerIsPending}
                onBekreftNyMottaker={endreMottaker}
                onClose={lukkModal}
                resetOnBekreftState={resetEndreMottaker}
                åpen={modalÅpen}
              />
            )}
            <HStack align="center" css={{ "> button": { paddingBlock: "var(--ax-space-0)" } }}>
              <Label size="small">Mottaker</Label>
              <Spacer />
              {props.brev.mottaker !== null && (
                <Button
                  {...getClickTrackingAttributes({ lenketekst: "Tilbakestill mottaker", komponent: "kladd" })}
                  disabled={fjernMottakerIsPending}
                  icon={<ArrowCirclepathReverseIcon />}
                  iconPosition="right"
                  loading={fjernMottakerIsPending}
                  onClick={() => {
                    fjernMottaker();
                    void trackMottakerClick("tilbakestill mottaker klikket", "kladd", props.saksId);
                  }}
                  size="xsmall"
                  type="button"
                  variant="tertiary"
                >
                  Tilbakestill
                </Button>
              )}
              <Button
                {...getClickTrackingAttributes({ lenketekst: "Endre mottaker", komponent: "kladd" })}
                icon={<PencilIcon />}
                iconPosition="right"
                onClick={() => {
                  åpneModal();
                  void trackMottakerClick("endre mottaker klikket", "kladd", props.saksId);
                }}
                size="xsmall"
                type="button"
                variant="tertiary"
              >
                Endre
              </Button>
            </HStack>
            <OppsummeringAvMottaker mottaker={props.brev.mottaker ?? null} saksId={props.saksId} withTitle={false} />
          </VStack>
        )}
        <Oppsummeringspar boldedTitle size="small" tittel="Avsenderenhet" verdi={props.brev.avsenderEnhet.navn} />
        <Oppsummeringspar boldedTitle size="small" tittel="Språk" verdi={SPRAAK_ENUM_TO_TEXT[props.brev.spraak]} />
      </VStack>
    </VStack>
  );
};
