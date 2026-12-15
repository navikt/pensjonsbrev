import { zodResolver } from "@hookform/resolvers/zod";
import { BodyLong, Button, Modal, TextField } from "@navikt/ds-react";
import { useMutation } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";
import { type AxiosError } from "axios";
import { useEffect, useState } from "react";
import { FormProvider, useForm } from "react-hook-form";
import { type z } from "zod";

import { orderExstreamAutobrev, orderLetterKeys } from "~/api/skribenten-api-endpoints";
import { Divider } from "~/components/Divider";
import { useSendtBrev } from "~/routes/saksnummer_/$saksId/kvittering/-components/SendtBrevContext";
import { type LetterMetadata, type OrderExstreamLetterRequest, type SpraakKode } from "~/types/apiTypes";
import { type Nullable } from "~/types/Nullable";
import { getClickTrackingAttributes } from "~/utils/clickTracking";
import { trackEvent } from "~/utils/innblikk";

import { Route } from "../../route";
import { useFooterSubmitForm } from "../BrevvelgerContext";
import EndreMottaker from "../endreMottaker/EndreMottaker";
import BrevmalFormWrapper from "./components/BrevmalFormWrapper";
import LetterTemplateHeading from "./components/LetterTemplate";
import SelectEnhet from "./components/SelectEnhet";
import SelectLanguage from "./components/SelectLanguage";
import { byggExstreamOnSubmitRequest, createValidationSchema } from "./TemplateUtils";

export default function BrevmalDelautomatisk({
  letterTemplate,
  preferredLanguage,
  displayLanguages,
  defaultValues,
  saksId,
}: {
  letterTemplate: LetterMetadata;
  preferredLanguage: Nullable<SpraakKode>;
  displayLanguages: SpraakKode[];
  defaultValues: {
    brevtittel: string;
    spraak: SpraakKode;
    enhetsId: string;
  };
  saksId: string;
}) {
  const { enhetsId: urlEnhetsId, vedtaksId, idTSSEkstern } = Route.useSearch();
  const navigate = useNavigate({ from: Route.fullPath });
  const { addDelautomatiskBrevResult } = useSendtBrev();
  const formRef = useFooterSubmitForm("Bestill og send brev");
  const [orderAwaitingConfirmation, setOrderAwaitingConfirmation] =
    useState<Nullable<OrderExstreamLetterRequest>>(null);

  const navigateToKvittering = () =>
    navigate({
      to: "/saksnummer/$saksId/kvittering",
      params: { saksId },
      search: { enhetsId: urlEnhetsId, vedtaksId },
    });

  const orderLetterMutation = useMutation<Nullable<number>, AxiosError<Error> | Error, OrderExstreamLetterRequest>({
    mutationFn: (payload) => orderExstreamAutobrev(saksId, payload),
    onSuccess: (journalpostId, variables) => {
      trackEvent("brev sendt", {
        brevkode: letterTemplate.id,
        spraak: variables.spraak,
        brevtittel: letterTemplate.name,
        brevsystem: "delautomatisk",
        dokumentkategori: letterTemplate.dokumentkategoriCode || undefined,
      });
      addDelautomatiskBrevResult({
        status: "success",
        brevtittel: letterTemplate.name,
        idTSSEkstern: variables.idTSSEkstern ?? null,
        journalpostId,
        error: null,
      });
      navigateToKvittering();
    },
    onError: (error, variables) => {
      addDelautomatiskBrevResult({
        status: "error",
        brevtittel: letterTemplate.name,
        idTSSEkstern: variables.idTSSEkstern ?? null,
        journalpostId: null,
        error,
      });
      navigateToKvittering();
    },
    mutationKey: orderLetterKeys.brevsystem("delautomatisk"),
  });

  const validationSchema = createValidationSchema(letterTemplate);

  type FormIn = z.input<typeof validationSchema>;
  type FormOut = z.output<typeof validationSchema>;

  const methods = useForm<FormIn, unknown, FormOut>({
    defaultValues,
    resolver: zodResolver(validationSchema),
  });

  const { getValues, setValue } = methods;

  useEffect(() => {
    const enhetsId = urlEnhetsId ?? "";

    if (getValues("enhetsId") !== enhetsId) {
      setValue("enhetsId", enhetsId);
    }
  }, [urlEnhetsId, getValues, setValue]);

  return (
    <>
      <LetterTemplateHeading letterTemplate={letterTemplate} />
      <Divider />
      <FormProvider {...methods}>
        <BrevmalFormWrapper
          formRef={formRef}
          onSubmit={methods.handleSubmit((submittedValues) => {
            const parsedVedtaksId = Number.parseInt(vedtaksId ?? "", 10);

            setOrderAwaitingConfirmation(
              byggExstreamOnSubmitRequest({
                template: letterTemplate,
                idTSSEkstern: idTSSEkstern ?? null,
                vedtaksId: Number.isNaN(parsedVedtaksId) ? null : parsedVedtaksId,
                formValues: {
                  enhetsId: submittedValues.enhetsId,
                  spraak: submittedValues.spraak ?? null,
                  brevtittel: submittedValues.brevtittel ?? null,
                },
              }),
            );
          })}
        >
          <EndreMottaker saksId={saksId} />
          <SelectEnhet />
          {letterTemplate.redigerbarBrevtittel && (
            <TextField
              {...methods.register("brevtittel")}
              autoComplete="on"
              data-testid="brev-title-textfield"
              description="Gi brevet en kort og forklarende tittel."
              error={methods.formState.errors.brevtittel?.message}
              label="Endre tittel"
              size="small"
            />
          )}
          <SelectLanguage preferredLanguage={preferredLanguage} sorterteSpråk={displayLanguages} />
        </BrevmalFormWrapper>
      </FormProvider>

      {orderAwaitingConfirmation && (
        <BekreftBestillingModal
          onClose={() => setOrderAwaitingConfirmation(null)}
          onConfirm={() => {
            orderLetterMutation.mutate(orderAwaitingConfirmation);
            setOrderAwaitingConfirmation(null);
          }}
        />
      )}
    </>
  );
}

const BekreftBestillingModal = (props: { onConfirm: () => void; onClose: () => void }) => {
  return (
    <Modal
      data-testid="confirm-delautomatisk-brev-modal"
      header={{ heading: "Vil du bestille og sende brevet?", closeButton: false, size: "small" }}
      onClose={props.onClose}
      open
      portal
      size="small"
      width="small"
    >
      <Modal.Body>
        <BodyLong>
          Brevet blir sendt til angitt mottaker, og lagt til i dokumentoversikten. Du kan ikke angre denne handlingen.
        </BodyLong>
      </Modal.Body>
      <Modal.Footer>
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Ja, bestill og send brevet", komponent: "bestill brev" })}
          data-testid="send-delautomatisk-brev"
          onClick={props.onConfirm}
          size="small"
          type="button"
        >
          Ja, bestill og send brevet
        </Button>
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Nei", komponent: "bestill brev" })}
          onClick={props.onClose}
          size="small"
          type="button"
          variant="secondary"
        >
          Nei
        </Button>
      </Modal.Footer>
    </Modal>
  );
};
