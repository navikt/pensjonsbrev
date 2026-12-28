import { zodResolver } from "@hookform/resolvers/zod";
import { ArrowRightIcon } from "@navikt/aksel-icons";
import {
  Alert,
  BodyLong,
  BodyShort,
  Box,
  Button,
  Checkbox,
  CheckboxGroup,
  HStack,
  Label,
  List,
  Modal,
  VStack,
} from "@navikt/ds-react";
import { matchQuery, useIsFetching, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "@tanstack/react-router";
import { type AxiosError } from "axios";
import { isEqual, partition } from "lodash";
import { type FormEvent, useEffect, useMemo, useState } from "react";
import { Controller, useForm } from "react-hook-form";
import { z } from "zod";

import { hentAlleBrevInfoForSak, hentPdfForBrev, kontrollerTekstvalg, sendBrev } from "~/api/sak-api-endpoints";
import { ApiError } from "~/components/ApiError";
import { useModalSendLock } from "~/hooks/useModalSendLock";
import { type BestillBrevError, type BestillBrevResponse, type BrevInfo } from "~/types/brev";
import { erBrevArkivert, erBrevKlar, erBrevKlarTilAttestering } from "~/utils/brevUtils";
import { queryFold } from "~/utils/tanstackUtils";

import { useBrevInfoKlarTilAttestering } from "../../kvittering/-components/KlarTilAttesteringContext";
import { useSendtBrev } from "../../kvittering/-components/SendtBrevContext";
import { sortBrev } from "../-BrevbehandlerUtils";
import { Route } from "../route";

export const FerdigstillOgSendBrevButton = (properties: {
  sakId: string;
  valgtBrevId?: number;
  brevInfo: BrevInfo[];
  åpneFerdigstillModal: () => void;
}) => {
  const antallBrevSomErKlarTilSending = properties.brevInfo.filter((b) => erBrevKlar(b) || erBrevArkivert(b)).length;
  if (properties.valgtBrevId) {
    const valgtBrev = properties.brevInfo.find((brev) => brev.id === properties.valgtBrevId);

    //safe-guard i det tilfellet bogus id er sendt
    if (!valgtBrev) {
      return <BodyShort>Fant ikke brev med id {properties.valgtBrevId}</BodyShort>;
    }

    return (
      <FerdigstillValgtBrev
        antallBrevKlarTilSending={antallBrevSomErKlarTilSending}
        brevInfo={properties.brevInfo}
        sakId={properties.sakId}
        åpneFerdigstillModal={properties.åpneFerdigstillModal}
      />
    );
  }

  //hvis ingen spesifikke brev er valgt, og noen er klar for å sendes, vis knapp for å sende
  if (!properties.valgtBrevId && properties.brevInfo.some((b) => erBrevKlar(b) || erBrevArkivert(b))) {
    return (
      <Button onClick={properties.åpneFerdigstillModal} size="small" type="button">
        <HStack gap="space-8">
          {antallBrevSomErKlarTilSending === 1 ? (
            <Label>Send 1 ferdigstilt brev</Label>
          ) : (
            <Label>Send {antallBrevSomErKlarTilSending} ferdigstilte brev</Label>
          )}
          <ArrowRightIcon fontSize="1.5rem" title="pil-høyre" />
        </HStack>
      </Button>
    );
  }

  //hvis ingen brev er klare til å sendes, og ingen spesifikk brev er valgt, vis ingenting
  return null;
};

const FerdigstillValgtBrev = (properties: {
  sakId: string;
  åpneFerdigstillModal: () => void;
  antallBrevKlarTilSending: number;
  brevInfo: BrevInfo[];
}) => {
  const harLaasteBrev = properties.brevInfo.some((b) => erBrevKlar(b) || erBrevArkivert(b));
  const harKlarTilAttesteringBrev = properties.brevInfo.some((b) => erBrevKlarTilAttestering(b));

  const navigate = useNavigate({ from: Route.fullPath });
  const { enhetsId, vedtaksId } = Route.useSearch();
  const { setBrevListKlarTilAttestering } = useBrevInfoKlarTilAttestering();

  if (harLaasteBrev && harKlarTilAttesteringBrev) {
    return (
      <Button
        onClick={() => {
          properties.åpneFerdigstillModal();
        }}
        size="small"
        type="button"
      >
        <HStack gap="space-8">
          <Label>Fortsett / Send {properties.antallBrevKlarTilSending} brev</Label>
          <ArrowRightIcon fontSize="1.5rem" title="pil-høyre" />
        </HStack>
      </Button>
    );
  } else if (harLaasteBrev) {
    return (
      <Button
        onClick={() => {
          properties.åpneFerdigstillModal();
        }}
        size="small"
        type="button"
      >
        <HStack gap="space-8">
          <Label>Send {properties.antallBrevKlarTilSending} brev</Label>
          <ArrowRightIcon fontSize="1.5rem" title="pil-høyre" />
        </HStack>
      </Button>
    );
  } else if (harKlarTilAttesteringBrev) {
    return (
      <Button
        onClick={() => {
          const brevListeKlarTilAttestering = properties.brevInfo.filter((brev) => erBrevKlarTilAttestering(brev));
          setBrevListKlarTilAttestering(brevListeKlarTilAttestering);
          navigate({
            to: "/saksnummer/$saksId/kvittering",
            params: { saksId: properties.sakId },
            search: { enhetsId, vedtaksId },
          });
        }}
        size="small"
        type="button"
      >
        <HStack gap="space-8">
          <Label>Fortsett</Label>
          <ArrowRightIcon fontSize="1.5rem" title="pil-høyre" />
        </HStack>
      </Button>
    );
  } else {
    // no button
    return null;
  }
};

const validationSchema = z.object({
  valgteBrevSomSkalSendes: z.array(z.number()).min(1, "Du må velge minst ett brev å sende"),
});

type BrevMedUbesvarteTekstvalg = Pick<BrevInfo, "id" | "brevtittel"> & { ubesvarteTekstvalg: string[] };

export const FerdigstillOgSendBrevModal = (properties: { sakId: string; åpen: boolean; onClose: () => void }) => {
  const queryClient = useQueryClient();
  const navigate = useNavigate({ from: Route.fullPath });
  const { enhetsId, vedtaksId } = Route.useSearch();

  const { setBrevResult, sendteBrev } = useSendtBrev();
  const { setBrevListKlarTilAttestering } = useBrevInfoKlarTilAttestering();
  const [sendError, setSendError] = useState<string | BrevMedUbesvarteTekstvalg[]>();
  const { sending, run, modalProps } = useModalSendLock();

  const alleBrevResult = useQuery({
    queryKey: hentAlleBrevInfoForSak.queryKey(properties.sakId),
    queryFn: () => hentAlleBrevInfoForSak.queryFn(properties.sakId),
    select: (data) => data.filter((brev) => erBrevKlar(brev) || erBrevArkivert(brev) || erBrevKlarTilAttestering(brev)),
  });

  const [brevAttestering, brevSending] = useMemo(() => {
    const alle = sortBrev(alleBrevResult.data ?? []);
    return partition(alle, (brev) => erBrevKlarTilAttestering(brev));
  }, [alleBrevResult.data]);

  const sendBrevMutation = useMutation<BestillBrevResponse, AxiosError, number>({
    mutationFn: (brevId) => sendBrev(properties.sakId, brevId),
  });

  const form = useForm<z.infer<typeof validationSchema>>({
    defaultValues: { valgteBrevSomSkalSendes: [] },
    resolver: zodResolver(validationSchema),
  });

  const valgteBrev = form.watch("valgteBrevSomSkalSendes");
  const antallPdfSomHentes = useIsFetching({
    predicate: (query) => valgteBrev.some((brevId) => matchQuery({ queryKey: hentPdfForBrev.queryKey(brevId) }, query)),
  });

  useEffect(() => {
    setBrevListKlarTilAttestering(brevAttestering);
  }, [brevAttestering, setBrevListKlarTilAttestering]);

  useEffect(() => {
    form.setValue(
      "valgteBrevSomSkalSendes",
      brevSending.map((brev) => brev.id),
    );
  }, [brevSending, form]);

  const onSendValgteBrev = async (values: { valgteBrevSomSkalSendes: number[] }) => {
    if (
      values.valgteBrevSomSkalSendes.some(
        (brevId) => queryClient.isFetching({ queryKey: hentPdfForBrev.queryKey(brevId) }) > 0,
      )
    ) {
      return;
    }

    const toSend = brevSending.filter((brev) => values.valgteBrevSomSkalSendes.includes(brev.id));
    if (toSend.length !== values.valgteBrevSomSkalSendes.length) return;
    setSendError(undefined);
    try {
      const kontroller = await Promise.all(
        toSend
          .filter((brev) => !erBrevArkivert(brev))
          .map(async ({ id, brevtittel }) => {
            const { ubesvarteTekstvalg } = await kontrollerTekstvalg(properties.sakId, id);
            return { id, brevtittel, ubesvarteTekstvalg };
          }),
      );
      const brevMedUbesvarteTekstvalg = kontroller.filter(({ ubesvarteTekstvalg }) => ubesvarteTekstvalg.length > 0);
      if (brevMedUbesvarteTekstvalg.length > 0) {
        setSendError(brevMedUbesvarteTekstvalg);
        return;
      }
    } catch {
      setSendError("Kunne ikke kontrollere tekstvalgene. Prøv igjen.");
      return;
    }

    if (!isEqual(values.valgteBrevSomSkalSendes, form.getValues("valgteBrevSomSkalSendes"))) {
      setSendError("Brevutvalget ble endret. Kontroller hvilke brev du vil sende og prøv igjen.");
      return;
    }

    await Promise.all(
      toSend.map(async (brevInfo) => {
        try {
          const response = await sendBrevMutation.mutateAsync(brevInfo.id);
          if (response.error) {
            setBrevResult(String(brevInfo.id), {
              status: "error",
              brevInfo,
              error: response.error,
            });
          } else {
            setBrevResult(String(brevInfo.id), {
              status: "success",
              brevInfo,
              response,
            });
          }
        } catch (error) {
          setBrevResult(String(brevInfo.id), {
            status: "error",
            brevInfo,
            error: error as AxiosError | BestillBrevError,
          });
        }
      }),
    );

    const sentIds = new Set<number>(
      Object.entries(sendteBrev)
        .filter(([, result]) => result.status === "success")
        .map(([id]) => Number(id)),
    );

    queryClient.setQueryData(hentAlleBrevInfoForSak.queryKey(properties.sakId), (current: BrevInfo[] = []) =>
      current.filter((b) => !sentIds.has(b.id)),
    );

    navigate({
      to: "/saksnummer/$saksId/kvittering",
      params: { saksId: properties.sakId },
      search: { enhetsId, vedtaksId },
    });
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void run(() => form.handleSubmit(onSendValgteBrev)(event));
  };

  return (
    <Modal
      header={{
        heading: "Vil du ferdigstille, og sende disse brevene?",
        size: "small",
        closeButton: !sending,
      }}
      {...modalProps}
      onClose={properties.onClose}
      open={properties.åpen}
      portal
      size="small"
      width={600}
    >
      <form onSubmit={onSubmit}>
        <Modal.Body>
          <Box marginBlock="space-0 space-16">
            {queryFold({
              query: alleBrevResult,
              initial: () => null,
              pending: () => <Label>Henter alle ferdigstilte brev...</Label>,
              error: (error) => <ApiError error={error} title="Klarte ikke å hente alle ferdigstilte for saken" />,
              success: () => (
                <VStack gap="space-24">
                  {brevSending.length > 0 && (
                    <VStack gap="space-4">
                      <BodyLong>
                        Valgte brev du ferdigstiller og sender vil bli lagt til i brukers dokumentoversikt. Du kan ikke
                        angre denne handlingen.
                      </BodyLong>
                      <Controller
                        control={form.control}
                        name="valgteBrevSomSkalSendes"
                        render={({ field, fieldState }) => (
                          <CheckboxGroup
                            data-testid="ferdigstillbrev-valgte-brev"
                            disabled={sending}
                            error={fieldState.error?.message}
                            hideLegend
                            legend="Velg brev som skal sendes"
                            onChange={field.onChange}
                            value={field.value}
                          >
                            {brevSending.map((brev) => (
                              <Checkbox key={brev.id} value={brev.id}>
                                {brev.brevtittel}
                              </Checkbox>
                            ))}
                          </CheckboxGroup>
                        )}
                      />
                    </VStack>
                  )}

                  {brevAttestering.length > 0 && (
                    <VStack>
                      <BodyLong>Vedtaksbrev sendes av attestant etter at attestering er gjennomført.</BodyLong>
                      {brevAttestering.map((brev) => (
                        <div key={brev.id}>
                          <Box asChild marginBlock="space-16">
                            <List data-aksel-migrated-v8>
                              <List.Item>{brev.brevtittel}</List.Item>
                            </List>
                          </Box>
                        </div>
                      ))}
                    </VStack>
                  )}
                </VStack>
              ),
            })}
          </Box>
          {sendError && (
            <Alert size="small" variant="error">
              {typeof sendError === "string" ? (
                sendError
              ) : (
                <>
                  <BodyShort size="small">Du må svare på alle tekstvalg før brevene kan sendes.</BodyShort>
                  <List size="small">
                    {sendError.map(({ id, brevtittel, ubesvarteTekstvalg }) => (
                      <List.Item key={id} title={brevtittel}>
                        <List size="small">
                          {ubesvarteTekstvalg.map((tekstvalg) => (
                            <List.Item key={tekstvalg}>{tekstvalg}</List.Item>
                          ))}
                        </List>
                      </List.Item>
                    ))}
                  </List>
                </>
              )}
            </Alert>
          )}
        </Modal.Body>
        <Modal.Footer>
          <HStack gap="space-16">
            <Button disabled={sending} onClick={properties.onClose} size="small" type="button" variant="tertiary">
              Avbryt
            </Button>

            <Button loading={antallPdfSomHentes > 0 || sending} size="small" type="submit">
              Ja, send valgte brev
            </Button>
          </HStack>
        </Modal.Footer>
      </form>
    </Modal>
  );
};
