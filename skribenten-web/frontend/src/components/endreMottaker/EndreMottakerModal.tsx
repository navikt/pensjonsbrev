import { zodResolver } from "@hookform/resolvers/zod";
import { BodyShort, Box, Button, HStack, Modal, Tabs, VStack } from "@navikt/ds-react";
import { type UseMutationResult, useMutation, useQuery } from "@tanstack/react-query";
import { type FormEventHandler, useCallback, useState } from "react";
import { type Control, FormProvider, useForm } from "react-hook-form";

import { finnSamhandler, getFeatureToggle } from "~/api/skribenten-api-endpoints";
import { ApiError } from "~/components/ApiError";
import { type FinnSamhandlerRequestDto, type FinnSamhandlerResponseDto } from "~/types/apiTypes";
import { ManueltAdressertTil } from "~/types/brev";
import { type Nullable } from "~/types/Nullable";
import { type EndreMottakerValg } from "~/utils/AdresseUtils";

import BekreftAvbrytelse from "./BekreftAvbrytelse";
import {
  type CombinedFormData,
  createSamhandlerValidationSchema,
  type EndreMottakerModalTabs,
  type FinnSamhandlerFormData,
  InnOgUtland,
  type ManuellAdresseUtfyllingFormData,
  Søketype,
} from "./EndreMottakerUtils";
import SøkOgVelgEnhetForm from "./SøkOgVelgEnhetForm";
import SøkOgVelgSamhandlerForm from "./SøkOgVelgSamhandlerForm";
import UtfyllingAvManuellAdresseForm from "./UtfyllingAvManuellAdresseForm";

export const EndreMottakerModal = (properties: {
  åpen: boolean;
  onBekreftNyMottaker: (valg: EndreMottakerValg) => void;
  resetOnBekreftState: () => void;
  error: Nullable<Error>;
  isPending: Nullable<boolean>;
  onClose: () => void;
  skalKunOppdatereSamhandler?: boolean;
}) => {
  const [tab, setTab] = useState<EndreMottakerModalTabs>("samhandler");
  const [vilAvbryte, setVilAvbryte] = useState<boolean>(false);

  const finnSamhandlerMutation = useMutation({ mutationFn: finnSamhandler });
  const bryter = useQuery({
    ...getFeatureToggle("brukEnhetsregisteret"),
    enabled: properties.åpen && !properties.skalKunOppdatereSamhandler,
    staleTime: 0,
    retry: false,
  });
  const brukEnhetsregisteret = !properties.skalKunOppdatereSamhandler && bryter.data?.enabled === true;

  const onFinnsamhandlerSubmit = (values: FinnSamhandlerFormData) => {
    switch (values.søketype) {
      case null: {
        throw new Error("Teknisk feil - Fikk case 'null' ved søk for samhandler");
      }
      case Søketype.DIREKTE_OPPSLAG: {
        return finnSamhandlerMutation.mutate({
          type: Søketype.DIREKTE_OPPSLAG,
          samhandlerType: values.samhandlerType!,
          identtype: values.direkteOppslag.identtype!,
          id: values.direkteOppslag.id!,
        });
      }
      case Søketype.ORGANISASJONSNAVN: {
        return finnSamhandlerMutation.mutate({
          type: Søketype.ORGANISASJONSNAVN,
          samhandlerType: values.samhandlerType!,
          innlandUtland: values.organisasjonsnavn.innOgUtland!,
          navn: values.organisasjonsnavn.navn!,
        });
      }
      case Søketype.PERSONNAVN: {
        return finnSamhandlerMutation.mutate({
          type: Søketype.PERSONNAVN,
          samhandlerType: values.samhandlerType!,
          fornavn: values.personnavn.fornavn!,
          etternavn: values.personnavn.etternavn!,
        });
      }
    }
  };

  const defaultManuellAdresse: ManuellAdresseUtfyllingFormData = {
    adresse: {
      navn: "",
      linje1: "",
      linje2: "",
      linje3: "",
      /*
      Standard er ANNEN fordi saksbehandler nesten alltid skal sende til noen andre enn bruker når de
      først overstyrer adressen. Normaltilfellet krever da ingen avkryssing. Krysser de av, er bruker
      selv mottaker - bare på en annen adresse enn den registrerte.
      */
      manueltAdressertTil: ManueltAdressertTil.ANNEN,
      postnr: null,
      poststed: null,
      //land er gating-feltet: ingenting kan fylles ut før saksbehandler har valgt land
      land: null,
    },
  };
  const defaultFinnSamhandler = {
    søketype: null,
    samhandlerType: null,
    direkteOppslag: { identtype: null, id: "" },
    organisasjonsnavn: { innOgUtland: InnOgUtland.ALLE, navn: "" },
    personnavn: { fornavn: "", etternavn: "" },
  };

  const form = useForm<CombinedFormData>({
    defaultValues: {
      manuellAdresse: defaultManuellAdresse,
      finnSamhandler: defaultFinnSamhandler,
    },
    resolver: zodResolver(createSamhandlerValidationSchema(tab)),
  });

  const onAvbrytClick = useCallback(() => {
    setVilAvbryte(true);
    if (!form.formState.isDirty) {
      properties.onClose();
    }
  }, [form.formState.isDirty, properties]);

  const sendSkjema: FormEventHandler<HTMLFormElement> = (event) => {
    event.stopPropagation();
    form.handleSubmit((values) => {
      if (tab === "samhandler") {
        onFinnsamhandlerSubmit(values.finnSamhandler);
      } else {
        properties.resetOnBekreftState();
        properties.onBekreftNyMottaker({ type: "ManuellAdresse", adresse: values.manuellAdresse.adresse });
      }
      form.reset(values);
    })(event);
  };

  return (
    <Modal
      data-testid="endre-mottaker-modal"
      header={{
        closeButton: false,
        size: "small",
        heading:
          vilAvbryte && form.formState.dirtyFields.manuellAdresse
            ? "Vil du avbryte endring av mottaker?"
            : "Endre mottaker",
      }}
      onBeforeClose={() => {
        if (form.formState.dirtyFields.manuellAdresse) {
          setVilAvbryte(true);
          return false;
        }
        return true;
      }}
      onClose={properties.onClose}
      open={properties.åpen}
      /*
      ved å ha modalen som en portal vil ikke browseren klage på at vi kommer til å ha en form inni en annen form.
      vi vil likevel få litt andre tekniske problemer som event propagation. Denne kan vi likevel bare stoppe..
      */
      portal
      size="small"
      width={vilAvbryte && form.formState.dirtyFields.manuellAdresse ? 480 : 700}
    >
      <Modal.Body>
        <FormProvider {...form}>
          {vilAvbryte && form.formState.dirtyFields.manuellAdresse ? (
            <BekreftAvbrytelse onBekreftAvbryt={properties.onClose} onIkkeAvbryt={() => setVilAvbryte(false)} />
          ) : (
            <ModalTabs
              avklarerEnhetsregisteret={bryter.isLoading}
              brukEnhetsregisteret={brukEnhetsregisteret}
              control={form.control}
              error={properties.error}
              isPending={properties.isPending}
              onAvbrytClick={onAvbrytClick}
              onBekreftNyMottaker={properties.onBekreftNyMottaker}
              onClose={properties.onClose}
              onFinnSamhandlerSubmit={finnSamhandlerMutation}
              onSubmit={sendSkjema}
              resetOnBekreftState={properties.resetOnBekreftState}
              skalKunOppdatereSamhandler={properties.skalKunOppdatereSamhandler}
              tab={{ tab, setTab }}
            />
          )}
        </FormProvider>
      </Modal.Body>
    </Modal>
  );
};

const ModalTabs = (properties: {
  tab: {
    tab: EndreMottakerModalTabs;
    setTab: (tab: EndreMottakerModalTabs) => void;
  };
  control: Control<CombinedFormData>;
  onAvbrytClick: () => void;
  onClose: () => void;
  onFinnSamhandlerSubmit: UseMutationResult<FinnSamhandlerResponseDto, Error, FinnSamhandlerRequestDto, unknown>;
  onBekreftNyMottaker: (valg: EndreMottakerValg) => void;
  onSubmit: FormEventHandler<HTMLFormElement>;
  resetOnBekreftState: () => void;
  error: Nullable<Error>;
  isPending: Nullable<boolean>;
  skalKunOppdatereSamhandler?: boolean;
  brukEnhetsregisteret: boolean;
  avklarerEnhetsregisteret: boolean;
}) => {
  const [selectedSamhandler, setSelectedSamhandler] = useState<Nullable<string>>(null);
  const visSamhandler = !properties.brukEnhetsregisteret && !properties.avklarerEnhetsregisteret;

  return (
    <VStack gap="space-16">
      <Tabs
        onChange={(s) => {
          setSelectedSamhandler(null);
          properties.tab.setTab(s as EndreMottakerModalTabs);
        }}
        size="small"
        value={properties.tab.tab}
      >
        <Tabs.List>
          <Tabs.Tab
            label={
              properties.avklarerEnhetsregisteret
                ? "Finn mottaker"
                : properties.brukEnhetsregisteret
                  ? "Finn organisasjon"
                  : "Finn samhandler"
            }
            value="samhandler"
          />
          {properties.skalKunOppdatereSamhandler ? null : <Tabs.Tab label="Legg til manuelt" value="manuellAdresse" />}
        </Tabs.List>
        <Box marginBlock="space-16 space-0">
          <Tabs.Panel value="samhandler">
            {properties.avklarerEnhetsregisteret && <BodyShort size="small">Henter mottakeralternativer …</BodyShort>}
            {properties.brukEnhetsregisteret && properties.tab.tab === "samhandler" && (
              <SøkOgVelgEnhetForm
                error={properties.error}
                isPending={properties.isPending ?? false}
                onAvbryt={properties.onAvbrytClick}
                onBekreft={properties.onBekreftNyMottaker}
                resetLagring={properties.resetOnBekreftState}
              />
            )}
            {visSamhandler && (
              <form onSubmit={properties.onSubmit}>
                <SøkOgVelgSamhandlerForm
                  control={properties.control}
                  onFinnSamhandlerSubmit={properties.onFinnSamhandlerSubmit}
                  onSelectedChange={(id) => {
                    properties.resetOnBekreftState();
                    setSelectedSamhandler(id);
                  }}
                  selectedSamhandler={selectedSamhandler}
                />
              </form>
            )}
          </Tabs.Panel>
          <Tabs.Panel value="manuellAdresse">
            <form onSubmit={properties.onSubmit}>
              <UtfyllingAvManuellAdresseForm
                control={properties.control}
                error={properties.error}
                isPending={properties.isPending}
                onCloseIntent={properties.onAvbrytClick}
              />
            </form>
          </Tabs.Panel>
        </Box>
      </Tabs>

      {visSamhandler && properties.tab.tab === "samhandler" && (
        <HStack justify="space-between">
          <Button onClick={properties.onClose} size="small" type="button" variant="tertiary">
            Avbryt
          </Button>
          <Button
            data-testid="lagre-samhandler"
            disabled={!selectedSamhandler}
            loading={properties.isPending ?? false}
            onClick={() => {
              if (selectedSamhandler) {
                properties.onBekreftNyMottaker({ type: "Samhandler", tssId: selectedSamhandler });
              }
            }}
            size="small"
            type="button"
          >
            Lagre og lukk
          </Button>
        </HStack>
      )}
      {visSamhandler && properties.error && properties.tab.tab === "samhandler" && (
        <ApiError error={properties.error} title="En feil skjedde" />
      )}
    </VStack>
  );
};
