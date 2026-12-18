import { Box, Button, HStack } from "@navikt/ds-react";
import { useMutationState } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";

import { type Nullable } from "~/types/Nullable";
import { getClickTrackingAttributes } from "~/utils/clickTracking";

import { Route } from "../route";
import { type SubmitTemplateOptions } from "./BrevvelgerContext";

const BrevvelgerFooter = (props: {
  saksId: string;
  antallBrevKlarTilSending: number;
  onSubmitClick: Nullable<SubmitTemplateOptions>;
}) => {
  const navigate = useNavigate({ from: Route.fullPath });
  const { enhetsId, vedtaksId } = Route.useSearch();
  const harBrevKlarTilSending = props.antallBrevKlarTilSending > 0;
  //henter mutations som er pending for å vise loading på knapp - vi har kun en mutation som kan være pending
  const mutationState = useMutationState({ filters: { status: "pending" } });

  return (
    <Box asChild borderColor="neutral-subtle" borderWidth="1 0 0 0" height="var(--nav-bar-height)">
      <HStack gap="space-8" justify="end" paddingBlock="space-8" paddingInline="space-16">
        <Button
          {...getClickTrackingAttributes({
            lenketekst: "Gå til brevbehandler",
            komponent: "brevvelger",
            destinasjon: "/saksnummer/:saksId/brevbehandler",
          })}
          onClick={() =>
            navigate({
              to: "/saksnummer/$saksId/brevbehandler",
              params: { saksId: props.saksId.toString() },
              search: { enhetsId, vedtaksId },
            })
          }
          size="small"
          type="button"
          variant="tertiary"
        >
          {harBrevKlarTilSending
            ? `Du har ${props.antallBrevKlarTilSending} brev klar for sending. Gå til brevbehandler`
            : "Gå til brevbehandler"}
        </Button>
        {props.onSubmitClick && (
          <Button
            {...getClickTrackingAttributes({
              lenketekst: props.onSubmitClick.label ?? "Fortsett",
              komponent: "brevvelger",
            })}
            data-testid="order-letter"
            loading={mutationState.at(-1)?.status === "pending"}
            onClick={props.onSubmitClick.onClick}
            size="small"
            variant="primary"
          >
            {props.onSubmitClick.label ?? "Fortsett"}
          </Button>
        )}
      </HStack>
    </Box>
  );
};

export default BrevvelgerFooter;
