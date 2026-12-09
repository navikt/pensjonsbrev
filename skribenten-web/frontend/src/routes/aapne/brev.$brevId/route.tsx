import { Alert, Heading, VStack } from "@navikt/ds-react";
import { createFileRoute, redirect } from "@tanstack/react-router";
import { type AxiosError } from "axios";

import { getUserInfo } from "~/api/bff-endpoints";
import { getBrevInfo } from "~/api/brev-queries";
import { ApiError } from "~/components/ApiError";
import AttestForbiddenModal from "~/components/AttestForbiddenModal";
import { queryClient } from "~/routes/__root";
import { type BrevInfo } from "~/types/brev";
import { erVedtaksbrev } from "~/utils/brevUtils";
import { captureInnblikkVisit, trackEvent } from "~/utils/innblikk";
import { type AttestForbiddenReason } from "~/utils/parseAttest403";

export const Route = createFileRoute("/aapne/brev/$brevId")({
  loader: async ({ location, params: { brevId } }) => {
    const loaderVisit = captureInnblikkVisit(location.pathname);
    const brevIdNum = Number(brevId);

    if (Number.isNaN(brevIdNum) || !Number.isInteger(brevIdNum) || brevIdNum <= 0) {
      trackEvent("pesys feil", { feiltype: "ugyldig brev-id", brevId }, loaderVisit);
      throw new Error("Ugyldig brev-ID mottatt fra Pesys. Gå tilbake til Pesys og prøv igjen.");
    }

    let brevInfo: BrevInfo;
    try {
      brevInfo = await queryClient.query({ ...getBrevInfo(brevIdNum), staleTime: "static" });
    } catch (error) {
      const axiosError = error as AxiosError & {
        forbidReason?: AttestForbiddenReason;
      };

      if (axiosError.response?.status === 403 && axiosError.forbidReason) {
        trackEvent("pesys feil", { feiltype: "403 forbidden", grunn: axiosError.forbidReason }, loaderVisit);
        return { reason: axiosError.forbidReason };
      }
      throw error;
    }

    const currentUser = await queryClient.query({ ...getUserInfo, staleTime: "static" });
    const isOriginalCreator = currentUser.navident === brevInfo.opprettetAv.id;

    const trackRedirect = (destinasjon: string, rolle?: string) =>
      trackEvent(
        "pesys omdirigering",
        {
          brevStatus: brevInfo.status.type,
          destinasjon,
          erForfatter: isOriginalCreator,
          ...(rolle ? { rolle } : {}),
          brevkode: brevInfo.brevkode,
          spraak: brevInfo.spraak,
        },
        loaderVisit,
      );

    switch (brevInfo.status.type) {
      case "Kladd":
      case "UnderRedigering": {
        if (!isOriginalCreator && currentUser.erAttestant && erVedtaksbrev(brevInfo)) {
          trackRedirect("attestering", "attestant");
          throw redirect({
            to: "/saksnummer/$saksId/attester/$brevId/redigering",
            params: {
              saksId: String(brevInfo.saksId),
              brevId: String(brevIdNum),
            },
          });
        }

        trackRedirect("brev-redigering");
        throw redirect({
          to: "/saksnummer/$saksId/brev/$brevId",
          params: { saksId: String(brevInfo.saksId), brevId: brevIdNum },
        });
      }

      case "Attestering": {
        if (isOriginalCreator) {
          trackRedirect("brevbehandler", "forfatter");
          throw redirect({
            to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
            params: { saksId: String(brevInfo.saksId), brevId: brevIdNum },
          });
        }
        trackRedirect("attestering", "attestant");
        throw redirect({
          to: "/saksnummer/$saksId/attester/$brevId/redigering",
          params: {
            saksId: String(brevInfo.saksId),
            brevId: String(brevIdNum),
          },
        });
      }

      case "Klar":
      case "Arkivert":
        trackRedirect("brevbehandler");
        throw redirect({
          to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
          params: { saksId: String(brevInfo.saksId), brevId: brevIdNum },
        });
    }
  },

  component: () => {
    return <AttestGuard />;
  },

  errorComponent: BrevOpenError,
});

function AttestGuard() {
  const data = Route.useLoaderData() as {
    reason?: AttestForbiddenReason;
    saksId?: string;
  };

  if (!data?.reason) return null;

  return <AttestForbiddenModal onClose={() => null} reason={data.reason} />;
}

function BrevOpenError({ error }: { error: unknown }) {
  const { brevId } = Route.useParams();

  if (error instanceof Error && error.message.includes("Ugyldig brev-ID")) {
    return (
      <VStack align="center" marginBlock="space-12">
        <Alert css={{ width: "100%", maxWidth: "512px" }} size="medium" variant="error">
          <Heading level="2" size="small" spacing>
            Ugyldig lenke fra Pesys
          </Heading>
          <p>{error.message}</p>
          <p>Brev-ID som ble mottatt: {brevId}</p>
        </Alert>
      </VStack>
    );
  }

  return <ApiError error={error as AxiosError} title={`Kunne ikke åpne brev ${brevId}`} />;
}
