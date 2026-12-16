import { TrashIcon } from "@navikt/aksel-icons";
import { BodyLong, Button, ErrorMessage, HStack, Modal } from "@navikt/ds-react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";

import { hentAlleBrevInfoForSak, slettBrev } from "~/api/sak-api-endpoints";
import { type BrevInfo } from "~/types/brev";

export const SlettBrev = (properties: {
  sakId: string;
  brevId: number;
  buttonText: string;
  onSlettSuccess: () => void;
  alignEnd?: boolean;
  modalTexts?: {
    heading?: string;
    body?: string;
    buttonYes?: string;
    buttonNo?: string;
  };
}) => {
  const [vilSletteBrev, setVilSletteBrev] = useState(false);

  const content = (
    <>
      {vilSletteBrev && (
        <SlettBrevModal
          brevId={properties.brevId}
          onClose={() => setVilSletteBrev(false)}
          onSlettSuccess={properties.onSlettSuccess}
          sakId={properties.sakId}
          texts={properties.modalTexts}
          åpen={vilSletteBrev}
        />
      )}
      <Button data-color="danger" onClick={() => setVilSletteBrev(true)} size="small" type="button" variant="primary">
        <HStack align="center" gap="space-4">
          <TrashIcon fontSize="1.5rem" title="slett-ikon" /> {properties.buttonText}
        </HStack>
      </Button>
    </>
  );

  if (properties.alignEnd === false) {
    return content;
  }

  return (
    <HStack flexGrow="1" justify="end">
      {content}
    </HStack>
  );
};

const SlettBrevModal = (properties: {
  sakId: string;
  brevId: number;
  åpen: boolean;
  onClose: () => void;
  onSlettSuccess: () => void;
  texts?: {
    heading?: string;
    body?: string;
    buttonYes?: string;
    buttonNo?: string;
  };
}) => {
  const queryClient = useQueryClient();

  const slett = useMutation({
    mutationFn: () => slettBrev(properties.sakId, properties.brevId),
    onSuccess: () => {
      queryClient.setQueryData(hentAlleBrevInfoForSak.queryKey(properties.sakId), (currentBrevInfo: BrevInfo[]) =>
        currentBrevInfo?.filter((brev) => brev.id !== properties.brevId),
      );
      properties.onClose();
      properties.onSlettSuccess();
    },
  });

  return (
    <Modal
      header={{
        closeButton: false,
        size: "small",
        heading: properties.texts?.heading ?? "Vil du slette brevet?",
      }}
      onClose={properties.onClose}
      open={properties.åpen}
      portal
      size="small"
      width={450}
    >
      <Modal.Body>
        <BodyLong>
          {properties.texts?.body ?? "Brevet vil bli slettet, og du kan ikke angre denne handlingen."}
        </BodyLong>
        {slett.isError && <ErrorMessage>Kunne ikke slette brev {properties.brevId}. Vil du prøve igjen?</ErrorMessage>}
      </Modal.Body>
      <Modal.Footer>
        <HStack gap="space-16">
          <Button
            disabled={slett.isPending}
            onClick={properties.onClose}
            size="small"
            type="button"
            variant="secondary"
          >
            {properties.texts?.buttonNo ?? "Nei, behold brevet"}
          </Button>
          <Button
            data-color="danger"
            loading={slett.isPending}
            onClick={() => slett.mutate()}
            size="small"
            type="button"
            variant="primary"
          >
            {properties.texts?.buttonYes ?? "Ja, slett brevet"}
          </Button>
        </HStack>
      </Modal.Footer>
    </Modal>
  );
};
