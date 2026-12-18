import { BodyLong, Button, HStack, Modal } from "@navikt/ds-react";
import { useMutation } from "@tanstack/react-query";

import { getClickTrackingAttributes } from "~/utils/clickTracking";

const TilbakestillMalModal = (props: { åpen: boolean; onClose: () => void; resetLetter: () => Promise<void> }) => {
  const tilbakestillMutation = useMutation<void, Error>({
    mutationFn: props.resetLetter,
    onSuccess: props.onClose,
  });

  return (
    <Modal
      header={{
        heading: "Vil du tilbakestille brevmalen?",
        size: "small",
      }}
      onClose={props.onClose}
      open={props.åpen}
      portal
      size="small"
      width={600}
    >
      <Modal.Body>
        <BodyLong>Innholdet du har endret eller lagt til i brevet vil bli slettet.</BodyLong>
        <BodyLong>Du kan ikke angre denne handlingen.</BodyLong>
      </Modal.Body>
      <Modal.Footer>
        <HStack gap="space-16">
          <Button
            {...getClickTrackingAttributes({ lenketekst: "Nei, behold brevet", komponent: "tilbakestill mal" })}
            onClick={props.onClose}
            size="small"
            type="button"
            variant="tertiary"
          >
            Nei, behold brevet
          </Button>

          <Button
            {...getClickTrackingAttributes({ lenketekst: "Ja, tilbakestill malen", komponent: "tilbakestill mal" })}
            data-color="danger"
            loading={tilbakestillMutation.isPending}
            onClick={() => tilbakestillMutation.mutate()}
            size="small"
            type="button"
            variant="primary"
          >
            Ja, tilbakestill malen
          </Button>
        </HStack>
      </Modal.Footer>
    </Modal>
  );
};

export default TilbakestillMalModal;
