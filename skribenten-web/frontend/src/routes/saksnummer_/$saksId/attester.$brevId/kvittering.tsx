import { BodyShort, Box, Button, Heading, HGrid, HStack, VStack } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";
import { createFileRoute, Link } from "@tanstack/react-router";

import { getBaseUrls } from "~/api/bff-endpoints";
import { VerticalDivider } from "~/components/Divider";
import KvitterteBrev from "~/components/kvitterteBrev/KvitterteBrev";
import { toKvittertBrev } from "~/components/kvitterteBrev/KvitterteBrevUtils";
import { trackClick } from "~/utils/clickTracking";

import { useSendtBrev } from "../kvittering/-components/SendtBrevContext";
import { Route as SakRoute } from "../route";

export const Route = createFileRoute("/saksnummer_/$saksId/attester/$brevId/kvittering")({
  component: () => <Kvittering />,
});

const Kvittering = () => {
  const { saksId, brevId } = Route.useParams();
  const { vedtaksId, enhetsId } = Route.useSearch();
  const sakContext = SakRoute.useLoaderData();

  const { sendteBrev } = useSendtBrev();
  const { data: baseUrls, isLoading, error } = useQuery(getBaseUrls);

  const penny = baseUrls?.penny;
  const urlReady = !isLoading && !error && !!penny;

  const sendteBrevLista = Object.values(sendteBrev).map((brevResult) =>
    toKvittertBrev({
      status: brevResult.status,
      context: "sendBrev",
      brevFørHandling: brevResult.brevInfo,
      bestillBrevResponse: brevResult.status === "success" ? brevResult.response! : null,
      bestillBrevError: brevResult.status === "error" ? (brevResult.error ?? null) : null,
      attesterResponse: null,
    }),
  );

  if (sendteBrevLista.length === 0) {
    return (
      <Box asChild background="default" height="100%" marginInline="auto" width="fit-content">
        <HGrid columns="minmax(304px, 384px) 1px minmax(640px, 720px)">
          <HStack justify="start" overflow="auto" paddingBlock="space-20" paddingInline="space-16">
            <VStack>
              <BodyShort>Ingen informasjon om brevsending</BodyShort>
              <Link
                onClick={() =>
                  trackClick({
                    lenketekst: "Tilbake til forhåndsvisning",
                    komponent: "attestering kvittering",
                    destinasjon: "/saksnummer/:saksId/attester/:brevId/forhandsvisning",
                  })
                }
                params={{ saksId, brevId }}
                search={{ vedtaksId, enhetsId }}
                to="/saksnummer/$saksId/attester/$brevId/forhandsvisning"
              >
                Tilbake til forhåndsvisning
              </Link>
            </VStack>
          </HStack>
          <VerticalDivider />
          {urlReady && (
            <HStack justify="center" overflow="auto" paddingBlock="space-20" paddingInline="space-0">
              <VStack gap="space-8" marginInline="auto">
                <Heading size="medium">Hva vil du gjøre nå?</Heading>
                <NavButtons enhetsId={enhetsId} penny={penny} pid={sakContext.sak.pid} saksId={saksId} />
              </VStack>
            </HStack>
          )}
        </HGrid>
      </Box>
    );
  }

  return (
    <Box asChild background="default" height="100%" marginInline="auto" width="fit-content">
      <HGrid columns="minmax(304px, 384px) 1px minmax(640px, 720px)">
        <HStack justify="start" overflow="auto" paddingBlock="space-20" paddingInline="space-16">
          <VStack gap="space-20">
            <Heading size="medium">Kvittering</Heading>
            <KvitterteBrev kvitterteBrev={sendteBrevLista} sakId={saksId} />
          </VStack>
        </HStack>
        <VerticalDivider />
        {urlReady && (
          <HStack justify="center" overflow="auto" paddingBlock="space-20" paddingInline="space-0">
            <VStack gap="space-8" marginInline="auto">
              <Heading size="medium">Hva vil du gjøre nå?</Heading>
              <NavButtons enhetsId={enhetsId} penny={penny} pid={sakContext.sak.pid} saksId={saksId} />
            </VStack>
          </HStack>
        )}
      </HGrid>
    </Box>
  );
};

const NavButtons = ({
  pid,
  penny,
  saksId,
  enhetsId,
}: {
  pid: string;
  penny: string;
  saksId: string;
  enhetsId?: string;
}) => {
  const brukeroversiktParams = new URLSearchParams();
  if (enhetsId) brukeroversiktParams.set("saksbehandlerValgtEnhet", enhetsId);
  brukeroversiktParams.set("vmctx", "BRU1");

  const urls = {
    bruker: `${penny}/brukeroversikt/${encodeURIComponent(pid)}?${brukeroversiktParams}`,
    dokument: `${penny}/sak/${saksId}`,
  };

  return (
    <VStack align="start" gap="space-12">
      <ButtonLink as="a" href={urls.bruker} linkText="Gå til brukeroversikt">
        Gå til brukeroversikt
      </ButtonLink>
      <ButtonLink as="a" href={urls.dokument} linkText="Gå til dokumentoversikt">
        Gå til dokumentoversikt
      </ButtonLink>
    </VStack>
  );
};

const ButtonLink = ({ linkText, ...props }: React.ComponentPropsWithRef<typeof Button> & { linkText: string }) => {
  return (
    <Button
      size="small"
      variant="secondary"
      {...props}
      as="a"
      onClick={(event) => {
        trackClick({ lenketekst: linkText, komponent: "attestering kvittering" });
        props.onClick?.(event);
      }}
    />
  );
};
