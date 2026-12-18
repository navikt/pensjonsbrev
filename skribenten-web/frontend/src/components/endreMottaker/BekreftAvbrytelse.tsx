import { BodyShort, Button, HStack, VStack } from "@navikt/ds-react";

import { getClickTrackingAttributes } from "~/utils/clickTracking";

const BekreftAvbrytelse = (properties: { onBekreftAvbryt: () => void; onIkkeAvbryt: () => void }) => {
  return (
    <VStack gap="space-20">
      <BodyShort size="medium">
        Infoen du har skrevet inn blir ikke lagret. Du kan ikke angre denne handlingen.{" "}
      </BodyShort>
      <HStack gap="space-16" justify="end">
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Nei, ikke avbryt", komponent: "endre mottaker" })}
          onClick={properties.onIkkeAvbryt}
          size="small"
          type="button"
          variant="secondary"
        >
          Nei, ikke avbryt
        </Button>
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Ja, avbryt", komponent: "endre mottaker" })}
          data-color="danger"
          onClick={properties.onBekreftAvbryt}
          size="small"
          type="button"
          variant="primary"
        >
          Ja, avbryt
        </Button>
      </HStack>
    </VStack>
  );
};

export default BekreftAvbrytelse;
