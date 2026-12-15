import { PlusIcon } from "@navikt/aksel-icons";
import { Box, Button, Heading, HGrid, HStack, Label, Skeleton, VStack } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";
import { createFileRoute, Outlet, useNavigate, useParams } from "@tanstack/react-router";
import { useState } from "react";

import { hentAlleBrevInfoForSak } from "~/api/sak-api-endpoints";
import { getSakContext } from "~/api/skribenten-api-endpoints";
import { ApiError } from "~/components/ApiError";
import { getClickTrackingAttributes } from "~/utils/clickTracking";

import BrevbehandlerMeny from "./-components/BrevbehandlerMeny";
import { FerdigstillOgSendBrevButton, FerdigstillOgSendBrevModal } from "./-components/FerdigstillBrev";

export const Route = createFileRoute("/saksnummer_/$saksId/brevbehandler")({
  staticData: { durationEvent: "tid brukt i brevbehandler" },
  loaderDeps: ({ search }) => ({ vedtaksId: search.vedtaksId }),
  loader: async ({ context, params: { saksId }, deps: { vedtaksId } }) => {
    const getSakContextQueryOptions = getSakContext(saksId, vedtaksId);
    return await context.queryClient.query({ ...getSakContextQueryOptions, staleTime: "static" });
  },
  component: Brevbehandler,
});

function Brevbehandler() {
  const { saksId } = Route.useParams();
  const { enhetsId, vedtaksId } = Route.useSearch();
  const valgtBrevId = useParams({
    from: "/saksnummer_/$saksId/brevbehandler/brev/$brevId",
    shouldThrow: false,
    select: (params) => params.brevId,
  });
  const navigate = useNavigate({ from: Route.fullPath });
  const [modalÅpen, setModalÅpen] = useState<boolean>(false);

  //vi henter data her istedenfor i route-loaderen fordi vi vil vise stort sett lik skjermbilde
  //Vi kan muligens gjøre en load i route-loader slik at brevene laster litt fortere
  const alleBrevForSak = useQuery({
    queryKey: hentAlleBrevInfoForSak.queryKey(saksId),
    queryFn: () => hentAlleBrevInfoForSak.queryFn(saksId),
  });

  return (
    <Box asChild background="default" height="100%">
      <VStack marginInline="auto">
        {modalÅpen && (
          <FerdigstillOgSendBrevModal onClose={() => setModalÅpen(false)} sakId={saksId} åpen={modalÅpen} />
        )}
        <HGrid columns="minmax(304px, 384px) minmax(640px, 720px)" flexGrow="1" overflowY="hidden">
          {/* Meny */}
          <Box asChild borderColor="neutral-subtle" borderWidth="0 1 0 0" overflowY="auto" padding="space-24">
            <VStack gap="space-12">
              <Heading level="1" size="small">
                Brevbehandler
              </Heading>

              {alleBrevForSak.isPending && (
                <VStack padding="space-16">
                  <Skeleton height={80} variant="rectangle" width="100%" />
                </VStack>
              )}
              {alleBrevForSak.isError && (
                <ApiError error={alleBrevForSak.error} title="Klarte ikke å hente alle brev for saken" />
              )}
              {alleBrevForSak.isSuccess && (
                <BrevbehandlerMeny brevInfo={alleBrevForSak.data} saksId={saksId} valgtBrevId={valgtBrevId} />
              )}
            </VStack>
          </Box>

          {/* Pdf */}
          <Outlet />
        </HGrid>

        {/* Footer */}
        <Box
          asChild
          borderColor="neutral-subtle"
          borderWidth="1 0 0 0"
          height="var(--nav-bar-height)"
          paddingBlock="space-8"
          paddingInline="space-12"
        >
          <HStack gridColumn="footer" justify="space-between">
            <Button
              {...getClickTrackingAttributes({
                lenketekst: "Lag nytt brev",
                komponent: "brevbehandler",
                destinasjon: "/saksnummer/:saksId/brevvelger",
              })}
              onClick={() =>
                navigate({
                  to: "/saksnummer/$saksId/brevvelger",
                  params: { saksId: saksId },
                  search: { enhetsId, vedtaksId },
                })
              }
              size="small"
              type="button"
              variant="secondary"
            >
              <HStack>
                <PlusIcon fontSize="1.5rem" title="pluss-ikon" />
                <Label>Lag nytt brev</Label>
              </HStack>
            </Button>
            {alleBrevForSak.isSuccess && (
              <FerdigstillOgSendBrevButton
                brevInfo={alleBrevForSak.data}
                sakId={saksId}
                valgtBrevId={valgtBrevId}
                åpneFerdigstillModal={() => setModalÅpen(true)}
              />
            )}
          </HStack>
        </Box>
      </VStack>
    </Box>
  );
}
