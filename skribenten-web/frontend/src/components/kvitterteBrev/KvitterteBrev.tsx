import { ExpansionCard, VStack } from "@navikt/ds-react";
import { useMutation } from "@tanstack/react-query";
import { type AxiosError } from "axios";
import { useState } from "react";

import { sendBrev } from "~/api/sak-api-endpoints";
import { useSendtBrev } from "~/routes/saksnummer_/$saksId/kvittering/-components/SendtBrevContext";
import { type BestillBrevError, type BestillBrevResponse, type BrevInfo, Distribusjonstype } from "~/types/brev";
import { type Nullable } from "~/types/Nullable";
import { sporÅpning } from "~/utils/klikksporing";

import KvittertBrevContent from "./KvittertBrevContent";
import KvittertBrevHeader from "./KvittertBrevHeader";
import { getPriorityKey, type KvittertBrev, kvitteringSorteringsPrioritet } from "./KvitterteBrevUtils";

const KvitterteBrev = (properties: { sakId: string; kvitterteBrev: KvittertBrev[] }) => {
  const sorted = properties.kvitterteBrev.toSorted(
    (a, b) =>
      kvitteringSorteringsPrioritet[getPriorityKey(a.apiStatus, a.context, a.brevFørHandling)] -
      kvitteringSorteringsPrioritet[getPriorityKey(b.apiStatus, b.context, b.brevFørHandling)],
  );

  return (
    <VStack gap="space-8">
      {sorted.map((kvittertBrev, index) => {
        return (
          <AccordionItem
            apiStatus={kvittertBrev.apiStatus}
            brevFørHandling={kvittertBrev.brevFørHandling}
            context={kvittertBrev.context}
            journalpostId={kvittertBrev.sendtBrevResponse?.journalpostId ?? null}
            key={`resultat-${index}`}
            saksId={properties.sakId}
            sendtBrevError={kvittertBrev.sendtBrevError}
          />
        );
      })}
    </VStack>
  );
};

export default KvitterteBrev;

/**
 * Ikke så veldig glad i at vi må skille både mellom api status og context...
 * ulik handling basert på context, og response fra backend er heller ikke det samme
 * dette vil skalere veldig dårlig dersom kvitteringen skal måtte håndtere et nytt endepunkt, med ny response type
 */
const AccordionItem = (props: {
  saksId: string;
  brevFørHandling: BrevInfo;
  apiStatus: "error" | "success";
  context: "sendBrev" | "attestering";
  journalpostId: Nullable<number>;
  sendtBrevError: Nullable<AxiosError | BestillBrevError>;
}) => {
  const { setBrevResult } = useSendtBrev();
  const key = String(props.brevFørHandling.id);

  const sendBrevMutation = useMutation<BestillBrevResponse, AxiosError>({
    mutationFn: () => sendBrev(props.saksId, props.brevFørHandling.id),
    onSuccess: (response) => {
      setBrevResult(key, {
        status: "success",
        brevInfo: props.brevFørHandling,
        response,
      });
    },
    onError: (error) => {
      setBrevResult(key, {
        status: "error",
        brevInfo: props.brevFørHandling,
        error,
      });
    },
  });

  const isDefaultOpen =
    (props.brevFørHandling.distribusjonstype === Distribusjonstype.LOKALPRINT &&
      props.brevFørHandling.status.type !== "Attestering") ||
    props.apiStatus === "error";

  const [open, setOpen] = useState(isDefaultOpen);

  return (
    <ExpansionCard
      aria-label={props.brevFørHandling.brevtittel}
      onToggle={(open) => {
        sporKvittertBrevÅpnet(open);
        setOpen(open);
      }}
      open={open}
    >
      <KvittertBrevHeader apiStatus={props.apiStatus} brevInfo={props.brevFørHandling} context={props.context} />
      <KvittertBrevContent
        apiStatus={props.apiStatus}
        brev={props.brevFørHandling}
        isPending={sendBrevMutation.isPending}
        journalpostId={props.journalpostId}
        onRetry={() => sendBrevMutation.mutate()}
        saksId={props.saksId}
        sendtBrevError={props.sendtBrevError}
      />
    </ExpansionCard>
  );
};

const sporKvittertBrevÅpnet = sporÅpning({ lenketekst: "Kvittert brev", komponent: "kvittering" });
