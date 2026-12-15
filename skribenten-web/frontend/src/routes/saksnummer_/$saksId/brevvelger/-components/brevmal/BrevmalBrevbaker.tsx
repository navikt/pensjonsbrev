import { ArrowCirclepathReverseIcon, PencilIcon } from "@navikt/aksel-icons";
import { BodyShort, Button, HStack, Label, Modal, Spacer, VStack } from "@navikt/ds-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";
import { memo, useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { FormProvider, useForm, useWatch } from "react-hook-form";

import { createBrev, getBrev } from "~/api/brev-queries";
import { hentAlleBrevInfoForSak } from "~/api/sak-api-endpoints";
import { ApiError } from "~/components/ApiError";
import BrevmalAlternativer from "~/components/brevmalAlternativer/BrevmalAlternativer";
import { Divider } from "~/components/Divider";
import { EndreMottakerModal } from "~/components/endreMottaker/EndreMottakerModal";
import OppsummeringAvMottaker from "~/components/OppsummeringAvMottaker";
import { type LetterMetadata, type SpraakKode } from "~/types/apiTypes";
import { type BrevInfo, type BrevResponse, type Mottaker, type SaksbehandlerValg } from "~/types/brev";
import { type Nullable } from "~/types/Nullable";
import { mapEndreMottakerValueTilMottaker } from "~/utils/AdresseUtils";
import { getClickTrackingAttributes } from "~/utils/clickTracking";
import { trackEvent } from "~/utils/innblikk";
import { trackMottakerClick } from "~/utils/mottakerTracking";

import { Route } from "../../route";
import { useBrevvelger } from "../BrevvelgerContext";
import BrevmalFormWrapper from "./components/BrevmalFormWrapper";
import LetterTemplateHeading from "./components/LetterTemplate";
import SelectEnhet from "./components/SelectEnhet";
import SelectLanguage from "./components/SelectLanguage";

interface BrevbakerFormData {
  enhetsId: string;
  spraak: SpraakKode;
  saksbehandlerValg: SaksbehandlerValg;
  mottaker: Nullable<Mottaker>;
}

const EksisterendeKladdModal = (props: {
  åpen: boolean;
  onClose: () => void;
  onFormSubmit: () => void;
  sisteEksisterendeKladdId: number;
}) => {
  const navigate = useNavigate({ from: Route.fullPath });
  const { enhetsId, vedtaksId } = Route.useSearch();
  return (
    <Modal
      header={{ closeButton: false, heading: "Vil du bruke eksisterende kladd?", size: "small" }}
      onClose={props.onClose}
      open={props.åpen}
      portal
      size="small"
      width={500}
    >
      <Modal.Body>
        <BodyShort>Du har en eksisterende kladd basert på samme brevmal.</BodyShort>
      </Modal.Body>
      <Modal.Footer>
        <HStack gap="space-16">
          <Button
            {...getClickTrackingAttributes({ lenketekst: "Nei, lag nytt brev", komponent: "eksisterende kladd" })}
            onClick={props.onFormSubmit}
            size="small"
            type="button"
            variant="secondary"
          >
            Nei, lag nytt brev
          </Button>
          <Button
            {...getClickTrackingAttributes({
              lenketekst: "Ja, bruk eksisterende kladd",
              komponent: "eksisterende kladd",
              destinasjon: "/saksnummer/:saksId/brev/:brevId",
            })}
            onClick={() =>
              navigate({
                to: "/saksnummer/$saksId/brev/$brevId",
                params: { brevId: props.sisteEksisterendeKladdId },
                search: { enhetsId, vedtaksId },
              })
            }
            size="small"
            type="button"
            variant="primary"
          >
            Ja, bruk eksisterende kladd
          </Button>
        </HStack>
      </Modal.Footer>
    </Modal>
  );
};

const BrevmalBrevbaker = (props: {
  letterTemplate: LetterMetadata;
  preferredLanguage: SpraakKode | null;
  displayLanguages: SpraakKode[];
  defaultValues: {
    spraak: SpraakKode;
    enhetsId: string;
  };
  saksId: string;
}) => {
  const queryClient = useQueryClient();
  const navigate = useNavigate({ from: Route.fullPath });
  const [modalÅpen, setModalÅpen] = useState<boolean>(false);
  const formRef = useRef<HTMLFormElement>(null);
  const [åpnerNyttBrevOgHarKladd, setÅpnerNyttBrevOgHarKladd] = useState<boolean>(false);
  const { enhetsId, vedtaksId } = Route.useSearch();

  const alleSaksbrevQuery = useQuery({
    queryKey: hentAlleBrevInfoForSak.queryKey(props.saksId.toString()),
    queryFn: () => hentAlleBrevInfoForSak.queryFn(props.saksId.toString()),
  });

  const sistOpprettetKladd = useMemo(() => {
    return alleSaksbrevQuery.data
      ?.filter((brev: BrevInfo) => brev.brevkode === props.letterTemplate.id)
      .toSorted((a, b) => {
        return new Date(a.opprettet).getTime() - new Date(b.opprettet).getTime();
      })
      .at(-1);
  }, [alleSaksbrevQuery.data, props.letterTemplate.id]);
  const harEksisterendeKladd = !!sistOpprettetKladd;

  const opprettBrevMutation = useMutation<BrevResponse, Error, BrevbakerFormData>({
    mutationFn: async (values) =>
      createBrev(props.saksId, {
        brevkode: props.letterTemplate.id,
        spraak: values.spraak,
        avsenderEnhetsId: values.enhetsId,
        saksbehandlerValg: values.saksbehandlerValg,
        mottaker: values.mottaker,
        vedtaksId: vedtaksId ? Number.parseInt(vedtaksId, 10) : null,
      }),

    onSuccess: async (response) => {
      trackEvent("brev opprettet", {
        brevkode: props.letterTemplate.id,
        spraak: response.info.spraak,
        brevtittel: props.letterTemplate.name,
        brevsystem: "brevbaker",
        brevtype: response.info.brevtype,
      });
      queryClient.setQueryData(getBrev.queryKey(response.info.id), response);
      return navigate({
        to: "/saksnummer/$saksId/brev/$brevId",
        params: { brevId: response.info.id },
        search: { enhetsId: response.info.avsenderEnhet.enhetNr, vedtaksId },
      });
    },
  });

  const form = useForm<BrevbakerFormData>({
    defaultValues: {
      enhetsId: props.defaultValues.enhetsId,
      spraak: props.defaultValues.spraak,
      mottaker: null,
      saksbehandlerValg: {},
    },
  });

  const mottaker = useWatch({ control: form.control, name: "mottaker" });

  useEffect(() => {
    if (enhetsId && enhetsId !== form.getValues("enhetsId")) {
      form.setValue("enhetsId", enhetsId);
    }
  }, [enhetsId, form]);

  const handleFormSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    form.handleSubmit((values) => {
      opprettBrevMutation.mutate(values);
    })(event);
  };

  const { registerSubmit } = useBrevvelger();
  useLayoutEffect(() => {
    if (harEksisterendeKladd) {
      return registerSubmit({
        onClick: () => {
          form.trigger().then((isValid) => {
            if (isValid) {
              setÅpnerNyttBrevOgHarKladd(true);
            }
          });
        },
      });
    }
    return registerSubmit({ onClick: () => formRef.current?.requestSubmit() });
  }, [registerSubmit, harEksisterendeKladd, form]);

  return (
    <VStack flexGrow="1" gap="space-16">
      {åpnerNyttBrevOgHarKladd && (
        <EksisterendeKladdModal
          onClose={() => setÅpnerNyttBrevOgHarKladd(false)}
          onFormSubmit={() => {
            formRef.current?.requestSubmit();
            setÅpnerNyttBrevOgHarKladd(false);
          }}
          sisteEksisterendeKladdId={sistOpprettetKladd!.id}
          åpen={åpnerNyttBrevOgHarKladd}
        />
      )}
      <LetterTemplateHeading letterTemplate={props.letterTemplate} />
      <Divider />
      <FormProvider {...form}>
        <BrevmalFormWrapper formRef={formRef} onSubmit={handleFormSubmit}>
          <VStack flexGrow="1" gap="space-24">
            <VStack gap="space-4">
              <HStack align="center" css={{ "> button": { paddingBlock: "var(--ax-space-0)" } }}>
                <Label size="small">Mottaker</Label>
                <Spacer />
                {mottaker !== null && (
                  <Button
                    {...getClickTrackingAttributes({ lenketekst: "Tilbakestill mottaker", komponent: "brevmal" })}
                    icon={<ArrowCirclepathReverseIcon />}
                    iconPosition="right"
                    onClick={() => {
                      form.setValue("mottaker", null);
                      void trackMottakerClick("tilbakestill mottaker klikket", "brevbaker mal", props.saksId);
                    }}
                    size="xsmall"
                    type="button"
                    variant="tertiary"
                  >
                    Tilbakestill
                  </Button>
                )}
                <Button
                  {...getClickTrackingAttributes({ lenketekst: "Endre mottaker", komponent: "brevmal" })}
                  data-testid="toggle-endre-mottaker-modal"
                  icon={<PencilIcon />}
                  iconPosition="right"
                  onClick={() => {
                    setModalÅpen(true);
                    void trackMottakerClick("endre mottaker klikket", "brevbaker mal", props.saksId);
                  }}
                  size="xsmall"
                  type="button"
                  variant="tertiary"
                >
                  Endre
                </Button>
              </HStack>

              <OppsummeringAvMottaker mottaker={mottaker} saksId={props.saksId} withTitle={false} />
              {modalÅpen && (
                <EndreMottakerModal
                  error={null}
                  isPending={null}
                  onBekreftNyMottaker={(mottaker) => {
                    form.setValue("mottaker", mapEndreMottakerValueTilMottaker(mottaker));
                    setModalÅpen(false);
                  }}
                  onClose={() => setModalÅpen(false)}
                  resetOnBekreftState={() => form.setValue("mottaker", null)}
                  åpen={modalÅpen}
                />
              )}
            </VStack>
            <SelectEnhet />
            <SelectLanguage preferredLanguage={props.preferredLanguage} sorterteSpråk={props.displayLanguages} />
            <BrevmalAlternativer brevkode={props.letterTemplate.id} onlyShowRequired />
          </VStack>
        </BrevmalFormWrapper>

        <Spacer />
        {opprettBrevMutation.isError && <ApiError error={opprettBrevMutation.error} title="Bestilling feilet" />}
      </FormProvider>
    </VStack>
  );
};

export default memo(BrevmalBrevbaker);
