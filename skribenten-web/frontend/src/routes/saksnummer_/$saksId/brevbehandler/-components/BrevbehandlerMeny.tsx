import { css } from "@emotion/react";
import { PencilIcon, QuestionmarkCircleIcon, XMarkIcon, XMarkOctagonFillIcon } from "@navikt/aksel-icons";
import {
  Alert,
  BodyShort,
  Box,
  Button,
  Detail,
  ExpansionCard,
  Heading,
  HStack,
  Loader,
  Popover,
  Radio,
  RadioGroup,
  Switch,
  Tag,
  VStack,
} from "@navikt/ds-react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useMemo, useRef, useState } from "react";

import { type UserInfo } from "~/api/bff-endpoints";
import { getBrev } from "~/api/brev-queries";
import {
  endreDistribusjonstype,
  hentAlleBrevInfoForSak,
  hentPdfForBrev,
  oppdaterFoersteside,
  veksleKlarStatus,
} from "~/api/sak-api-endpoints";
import { EndreMottakerModal } from "~/components/endreMottaker/EndreMottakerModal";
import OppsummeringAvMottaker from "~/components/OppsummeringAvMottaker";
import { useEndreMottaker } from "~/hooks/useEndreMottaker";
import { useUserInfo } from "~/hooks/useUserInfo";
import { type BrevInfo, type BrevStatus, Distribusjonstype } from "~/types/brev";
import { erBrevArkivert, erBrevKlar, erBrevLaastForRedigering, erVedtaksbrev } from "~/utils/brevUtils";
import { createOpenTrackingHandler, getClickTrackingAttributes } from "~/utils/clickTracking";
import { formatStringDate, formatStringDateWithTime, isDateToday } from "~/utils/dateUtils";
import { getErrorMessage } from "~/utils/errorUtils";
import { trackEvent } from "~/utils/innblikk";
import { trackMottakerClick } from "~/utils/mottakerTracking";

import { brevStatusTypeToTextAndTagVariant, forkortetSaksbehandlernavn, sortBrev } from "../-BrevbehandlerUtils";
import { Route } from "../route";
import { Vedlegg } from "./Vedlegg";

export default function BrevbehandlerMeny({
  saksId,
  brevInfo,
  valgtBrevId,
}: {
  saksId: string;
  brevInfo: BrevInfo[];
  valgtBrevId?: number;
}) {
  const navigate = Route.useNavigate();

  const toggleBrev = (brevId: number) => {
    if (brevId === valgtBrevId) {
      return navigate({
        to: "/saksnummer/$saksId/brevbehandler",
        params: { saksId },
        search: (s) => ({ ...s, brevId: undefined }),
        replace: true,
      });
    }
    return navigate({
      to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
      params: { saksId, brevId },
      search: (s) => ({ ...s, brevId: undefined }),
      replace: true,
    });
  };

  if (brevInfo.length === 0) {
    return <Alert variant="info">Fant ingen brev som er under behandling</Alert>;
  }

  return (
    <VStack gap="space-8">
      {sortBrev(brevInfo).map((brev) => (
        <BrevItem
          brev={brev}
          key={brev.id}
          onToggle={() => toggleBrev(brev.id)}
          open={valgtBrevId === brev.id}
          saksId={saksId}
        />
      ))}
    </VStack>
  );
}

const BrevItem = (properties: { saksId: string; brev: BrevInfo; open: boolean; onToggle: () => void }) => {
  const gjeldendeBruker = useUserInfo();
  const [cardEl, setCardEl] = useState<HTMLDivElement | null>(null);

  return (
    <ExpansionCard
      aria-label={properties.brev.brevtittel}
      onToggle={(open) => {
        createOpenTrackingHandler({ lenketekst: properties.brev.brevtittel, komponent: "brevbehandler" })(open);
        properties.onToggle();
      }}
      open={properties.open}
      ref={setCardEl}
      size="small"
    >
      <ExpansionCard.Header
        css={css`
          gap: var(--ax-space-6);
        `}
      >
        <Brevtilstand gjeldendeBruker={gjeldendeBruker} status={properties.brev.status} />
        <ExpansionCard.Title
          as="h4"
          css={css`
            font-size: var(--ax-font-size-heading-xsmall);
          `}
          size="small"
        >
          <VStack align="start" gap="space-8" justify="start">
            {properties.brev.brevtittel}
          </VStack>
        </ExpansionCard.Title>
      </ExpansionCard.Header>
      <ExpansionCard.Content>
        <VStack>
          {erBrevArkivert(properties.brev) ? (
            <ArkivertBrev brev={properties.brev} />
          ) : (
            <ActiveBrev brev={properties.brev} cardEl={cardEl} saksId={properties.saksId} />
          )}
          <div
            css={css`
              margin-top: var(--ax-space-20);
            `}
          >
            <Detail textColor="subtle">
              Sist endret:{" "}
              {isDateToday(properties.brev.sistredigert)
                ? formatStringDateWithTime(properties.brev.sistredigert)
                : formatStringDate(properties.brev.sistredigert)}{" "}
              av {forkortetSaksbehandlernavn(properties.brev.sistredigertAv, gjeldendeBruker)}
            </Detail>
            <Detail textColor="subtle">Brev opprettet: {formatStringDate(properties.brev.opprettet)}</Detail>
          </div>
        </VStack>
      </ExpansionCard.Content>
    </ExpansionCard>
  );
};

const ArkivertBrev = (props: { brev: BrevInfo }) => {
  const sakContext = Route.useLoaderData();

  return (
    <VStack>
      {/* TODO - copy-pasted fra <ÅpentBrev /> - Ha denne biten som en del av <OppsummeringAvMottaker /> */}
      <div>
        <Detail textColor="subtle">Mottaker</Detail>
        <OppsummeringAvMottaker
          mottaker={props.brev.mottaker ?? null}
          saksId={sakContext.sak.saksId.toString()}
          withTitle={false}
        />
      </div>

      <BodyShort size="small">
        Brevet er journalført med id {props.brev.journalpostId}. Brevet kan ikke endres.
      </BodyShort>
      <BodyShort size="small">Brevet har ikke blitt sendt. Du kan prøve å sende brevet på nytt.</BodyShort>
    </VStack>
  );
};

const ActiveBrev = (props: { saksId: string; brev: BrevInfo; cardEl: HTMLElement | null }) => {
  const queryClient = useQueryClient();
  const navigate = Route.useNavigate();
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
    fjernMottakerIsError,
  } = useEndreMottaker(props.saksId, props.brev.id);

  const laasForRedigeringMutation = useMutation<BrevInfo, Error, boolean, unknown>({
    mutationFn: (klar) => veksleKlarStatus(props.saksId, props.brev.id, { klar: klar }),
    onSuccess: (response, isKlar) => {
      const brevtype = erVedtaksbrev(response) ? "vedtaksbrev" : "informasjonsbrev";
      const klarStatus = isKlar
        ? erVedtaksbrev(response)
          ? "klart for attestering"
          : "klart for sending"
        : "ikke klar";
      trackEvent("brev klar status endret", {
        brevId: response.id,
        brevkode: response.brevkode,
        spraak: response.spraak,
        brevtype,
        klarStatus,
        erKlar: isKlar,
      });

      queryClient.setQueryData(hentAlleBrevInfoForSak.queryKey(props.saksId), (currentBrevInfo: BrevInfo[]) =>
        currentBrevInfo.map((brev) => (brev.id === response.id ? response : brev)),
      );
      queryClient.invalidateQueries({
        queryKey: getBrev.queryKey(props.brev.id),
      });
    },
  });

  const foerstesideMutation = useMutation<BrevInfo, Error, boolean, unknown>({
    mutationFn: (leggVedFoersteside) =>
      oppdaterFoersteside(props.saksId, props.brev.id, {
        leggVedFoersteside,
      }),
    onSuccess: (response) => {
      queryClient.setQueryData(hentAlleBrevInfoForSak.queryKey(props.saksId), (currentBrevInfo: BrevInfo[]) =>
        currentBrevInfo.map((brevInfo) => (brevInfo.id === response.id ? response : brevInfo)),
      );
      queryClient.invalidateQueries({
        queryKey: hentPdfForBrev.queryKey(props.brev.id),
      });
    },
  });

  const distribusjonstypeMutation = useMutation<BrevInfo, Error, Distribusjonstype, unknown>({
    mutationFn: (distribusjonstype) =>
      endreDistribusjonstype(props.saksId, props.brev.id, {
        distribusjon: distribusjonstype,
      }),
    onSuccess: (response, distribusjonstype) => {
      trackEvent("brev distribusjonstype endret", {
        brevId: response.id,
        brevkode: response.brevkode,
        spraak: response.spraak,
        distribusjonstype: distribusjonstype === Distribusjonstype.SENTRALPRINT ? "sentralprint" : "lokalprint",
      });
      queryClient.setQueryData(hentAlleBrevInfoForSak.queryKey(props.saksId), (currentBrevInfo: BrevInfo[]) =>
        currentBrevInfo.map((brevInfo) => (brevInfo.id === response.id ? response : brevInfo)),
      );
    },
  });

  const erLaast = useMemo(() => erBrevLaastForRedigering(props.brev), [props.brev]);

  return (
    <VStack gap="space-20">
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
      <VStack flexGrow="1" gap="space-8">
        <HStack justify="space-between" wrap={false}>
          <BodyShort size="small" weight="semibold">
            Mottaker
          </BodyShort>
          {!erLaast && (
            <Box asChild borderRadius="4">
              <Button
                {...getClickTrackingAttributes({ lenketekst: "Endre mottaker", komponent: "brevbehandler" })}
                aria-label="Endre mottaker"
                data-testid="toggle-endre-mottaker-modal"
                icon={<PencilIcon />}
                onClick={() => {
                  åpneModal();
                  void trackMottakerClick("endre mottaker klikket", "brevbehandler", props.saksId);
                }}
                size="xsmall"
                type="button"
                variant="tertiary"
              />
            </Box>
          )}
        </HStack>
        <OppsummeringAvMottaker mottaker={props.brev.mottaker ?? null} saksId={props.saksId} withTitle={false} />
      </VStack>
      {props.brev.mottaker && !erLaast && (
        <HStack>
          <Button
            {...getClickTrackingAttributes({ lenketekst: "Tilbakestill mottaker", komponent: "brevbehandler" })}
            css={{ margin: "0 calc(-1 * var(--ax-space-8))" }}
            loading={fjernMottakerIsPending}
            onClick={() => {
              fjernMottaker();
              void trackMottakerClick("tilbakestill mottaker klikket", "brevbehandler", props.saksId);
            }}
            size="xsmall"
            type="button"
            variant="tertiary"
          >
            Tilbakestill mottaker
          </Button>
          {fjernMottakerIsError && (
            <XMarkOctagonFillIcon
              css={{
                alignSelf: "center",
                color: "var(--ax-text-logo)",
              }}
              title="error"
            />
          )}
        </HStack>
      )}
      <Vedlegg brev={props.brev} erLaast={erLaast} saksId={props.saksId} />
      {
        <>
          <Switch
            checked={props.brev.leggVedFoersteside ?? false}
            disabled={erLaast}
            loading={foerstesideMutation.isPending}
            onChange={(event) => {
              foerstesideMutation.mutate(event.target.checked);
            }}
            size="small"
          >
            Førsteside
          </Switch>
          {foerstesideMutation.isError && (
            <Alert size="small" variant="error">
              {getErrorMessage(foerstesideMutation.error)}
            </Alert>
          )}
        </>
      }
      <Switch
        checked={erLaast}
        loading={laasForRedigeringMutation.isPending}
        onChange={(event) => {
          laasForRedigeringMutation.mutate(event.target.checked);
        }}
        size="small"
      >
        {erVedtaksbrev(props.brev) && !erBrevKlar(props.brev)
          ? "Brevet er klart for attestering"
          : "Brevet er klart for sending"}
      </Switch>
      {laasForRedigeringMutation.isError && (
        <Alert size="small" variant="error">
          {getErrorMessage(laasForRedigeringMutation.error)}
        </Alert>
      )}
      {!erLaast && (
        <VStack align="start">
          <Button
            {...getClickTrackingAttributes({
              lenketekst: "Fortsett redigering",
              komponent: "brevbehandler",
              destinasjon: "/saksnummer/:saksId/brev/:brevId",
            })}
            data-color="neutral"
            onClick={() =>
              navigate({
                to: "/saksnummer/$saksId/brev/$brevId",
                params: { brevId: props.brev.id, saksId: props.saksId },
                search: { enhetsId, vedtaksId },
              })
            }
            size="small"
            variant="secondary"
          >
            Fortsett redigering
          </Button>
        </VStack>
      )}
      {erLaast && (
        <UtsendingValg
          cardEl={props.cardEl}
          distribusjonstype={props.brev.distribusjonstype}
          isError={distribusjonstypeMutation.isError}
          isPending={distribusjonstypeMutation.isPending}
          onChange={(v) => {
            distribusjonstypeMutation.mutate(v);
          }}
        />
      )}
      {props.brev.distribusjonstype === Distribusjonstype.LOKALPRINT && erLaast && <LokalPrintInfoAlerts />}
    </VStack>
  );
};

const UtsendingValg = ({
  cardEl,
  distribusjonstype,
  isPending,
  isError,
  onChange,
}: {
  cardEl: HTMLElement | null;
  distribusjonstype: Distribusjonstype;
  isPending: boolean;
  isError: boolean;
  onChange: (distribusjonstype: Distribusjonstype) => void;
}) => {
  const [helpAnchor, setHelpAnchor] = useState<HTMLDivElement | null>(null);
  const [helpOpen, setHelpOpen] = useState(false);
  const helpButtonRef = useRef<HTMLButtonElement>(null);
  const helpPopoverRef = useRef<HTMLDivElement>(null);
  const labelId = useId();
  const helpId = useId();

  const closeHelp = (restoreFocus: boolean) => {
    setHelpOpen(false);
    if (restoreFocus) {
      helpButtonRef.current?.focus({ preventScroll: true });
    }
  };

  return (
    <VStack gap="space-8" ref={setHelpAnchor}>
      <HStack align="center" gap="space-4">
        <BodyShort id={labelId} size="small" weight="semibold">
          Utsending
        </BodyShort>
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Mer om utsending", komponent: "brevbehandler" })}
          aria-controls={helpOpen ? helpId : undefined}
          aria-expanded={helpOpen}
          data-color="accent"
          icon={<QuestionmarkCircleIcon title="Mer om utsending" />}
          onClick={() => setHelpOpen((open) => !open)}
          ref={helpButtonRef}
          size="xsmall"
          type="button"
          variant="tertiary"
        />
        {isPending && <Loader size="small" />}
        {isError && <XMarkOctagonFillIcon color="var(--ax-text-danger-decoration)" title="error" />}
      </HStack>
      <RadioGroup
        aria-labelledby={labelId}
        data-testid="brevbehandler-distribusjonstype"
        hideLegend
        legend="Velg utsending"
        onChange={onChange}
        size="small"
        value={distribusjonstype}
      >
        <Radio value={Distribusjonstype.SENTRALPRINT}>Automatisk</Radio>
        <Radio value={Distribusjonstype.LOKALPRINT}>Print og send selv</Radio>
      </RadioGroup>
      <Popover
        anchorEl={helpAnchor}
        id={helpId}
        onClose={() => closeHelp(helpPopoverRef.current?.contains(document.activeElement) ?? false)}
        open={helpOpen}
        placement="bottom"
        ref={helpPopoverRef}
        strategy="fixed"
        style={{ width: cardEl ? cardEl.offsetWidth - 16 : undefined }}
      >
        {helpOpen && (
          <Popover.Content>
            <VStack gap="space-16">
              <HStack align="center" gap="space-8" justify="space-between" wrap={false}>
                <Heading level="2" size="xsmall">
                  Utsending
                </Heading>
                <Button
                  {...getClickTrackingAttributes({
                    lenketekst: "Lukk utsendingsinformasjon",
                    komponent: "brevbehandler",
                  })}
                  data-color="neutral"
                  icon={<XMarkIcon title="Lukk" />}
                  onClick={() => closeHelp(true)}
                  size="xsmall"
                  type="button"
                  variant="tertiary"
                />
              </HStack>
              <BodyShort size="small">
                <strong>Automatisk</strong> velger du når brevet skal sendes automatisk digitalt eller per post basert
                på brukers opplysninger i kontakt- og reservasjonsregisteret.
              </BodyShort>
              <BodyShort size="small">
                <strong>Print og send selv</strong> velger du når du skal printe ut og sende brevet per post selv.
              </BodyShort>
            </VStack>
          </Popover.Content>
        )}
      </Popover>
    </VStack>
  );
};

const Brevtilstand = ({ status, gjeldendeBruker }: { status: BrevStatus; gjeldendeBruker?: UserInfo }) => {
  const { color, text } = brevStatusTypeToTextAndTagVariant(status, gjeldendeBruker);

  return (
    <Tag data-color={color} size="small" variant="moderate">
      {text}
    </Tag>
  );
};

const LokalPrintInfoAlerts = () => {
  return (
    <VStack gap="space-20">
      <Alert size="small" variant="warning">
        Husk å åpne PDF og skriv ut brevet.
      </Alert>
    </VStack>
  );
};
