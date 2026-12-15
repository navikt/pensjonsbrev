import { Box, Button, Label, VStack } from "@navikt/ds-react";

import { getClickTrackingAttributes } from "~/utils/clickTracking";

const ArkivertBrev = (props: { onGaTilBrevbehandler: () => void }) => {
  return (
    <Box background="default" flexGrow="1" padding="space-24">
      <VStack align="start" gap="space-8">
        <Label size="small">Brevet er arkivert, og kan derfor ikke redigeres.</Label>
        <Button
          {...getClickTrackingAttributes({
            lenketekst: "Gå til brevbehandler",
            komponent: "arkivert brev",
            destinasjon: "/saksnummer/:saksId/brevbehandler",
          })}
          onClick={props.onGaTilBrevbehandler}
          size="small"
          variant="secondary"
        >
          Gå til brevbehandler
        </Button>
      </VStack>
    </Box>
  );
};

export default ArkivertBrev;
