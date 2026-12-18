import { BodyLong, Button, Modal } from "@navikt/ds-react";

import { type ReservasjonResponse } from "~/types/brev";
import { getClickTrackingAttributes } from "~/utils/clickTracking";

const ReservertBrevError = ({
  reservasjon,
  doRetry,
  onNeiClick,
}: {
  reservasjon?: ReservasjonResponse;
  doRetry: () => void;
  onNeiClick: () => void;
}) => {
  if (reservasjon) {
    return (
      <Modal
        header={{ heading: "Brevet redigeres av noen andre", closeButton: false, size: "small" }}
        onClose={() => {}}
        open={!reservasjon.vellykket}
        size="small"
        width={478}
      >
        <Modal.Body>
          <BodyLong>
            Brevet er utilgjengelig for deg fordi{" "}
            {reservasjon.reservertAv?.navn || reservasjon.reservertAv?.id || "noen andre"} har brevet åpent. Ønsker du å
            forsøke å åpne brevet på nytt?
          </BodyLong>
        </Modal.Body>
        <Modal.Footer>
          <Button
            {...getClickTrackingAttributes({ lenketekst: "Ja, åpne på nytt", komponent: "brev reservert" })}
            onClick={doRetry}
            size="small"
            type="button"
          >
            Ja, åpne på nytt
          </Button>
          <Button
            {...getClickTrackingAttributes({
              lenketekst: "Nei, gå til brevbehandler",
              komponent: "brev reservert",
              destinasjon: "/saksnummer/:saksId/brevbehandler",
            })}
            onClick={onNeiClick}
            size="small"
            type="button"
            variant="tertiary"
          >
            Nei, gå til brevbehandler
          </Button>
        </Modal.Footer>
      </Modal>
    );
  }
};

export default ReservertBrevError;
