import { Alert, BodyShort, Box, Button, HStack, Radio, RadioGroup, Search, Table, VStack } from "@navikt/ds-react";
import { useMutation } from "@tanstack/react-query";
import { isAxiosError } from "axios";
import { useState } from "react";

import { søkEtterOrganisasjon } from "~/api/skribenten-api-endpoints";
import AdresseVisning from "~/components/AdresseVisning";
import { type Registerenhet } from "~/types/skribenten-api";
import { type EndreMottakerValg } from "~/utils/AdresseUtils";
import { trackEvent } from "~/utils/innblikk";

type Organisasjonsvalg = Extract<EndreMottakerValg, { type: "Organisasjon" }>;

export function OrganisasjonsmottakerFeil({ error }: { error: unknown }) {
  const status = isAxiosError(error) ? error.response?.status : undefined;
  return (
    <Alert size="small" variant="error">
      {status === 404
        ? "Kunne ikke lagre mottakeren. Last siden på nytt, eller legg til mottakeren manuelt."
        : status === 422
          ? "Organisasjonen finnes ikke lenger i Enhetsregisteret. Velg en annen mottaker eller legg til manuelt."
          : "Kunne ikke lagre mottakeren. Prøv igjen, eller legg til mottakeren manuelt."}
    </Alert>
  );
}

export default function SøkOgVelgEnhetForm({
  error,
  isPending,
  onAvbryt,
  onBekreft,
  resetLagring,
}: {
  error: Error | null | undefined;
  isPending: boolean;
  onAvbryt: () => void;
  onBekreft: (valg: Organisasjonsvalg) => void;
  resetLagring: () => void;
}) {
  const [søketekst, setSøketekst] = useState("");
  const [valgtOrgnr, setValgtOrgnr] = useState("");
  const [feltfeil, setFeltfeil] = useState<string>();
  const søk = useMutation({ mutationFn: søkEtterOrganisasjon, gcTime: 0 });
  const valgtEnhet = søk.data?.enheter.find((enhet) => enhet.organisasjonsnummer === valgtOrgnr);
  const adresse = valgtEnhet && enhetsadresse(valgtEnhet);

  return (
    <VStack gap="space-16">
      <search aria-label="Søk i Enhetsregisteret">
        <form
          onSubmit={(event) => {
            event.preventDefault();
            event.stopPropagation();
            if (isPending || søk.isPending) return;
            const tekst = søketekst.trim();
            setValgtOrgnr("");
            resetLagring();
            if (/[0-9](?:[\p{Zs}.-]*[0-9]){10}/u.test(tekst)) {
              setFeltfeil("Ikke skriv inn fødselsnummer. Søk på navn eller organisasjonsnummer.");
            } else if (tekst.length < 2 || tekst.length > 128) {
              setFeltfeil("Skriv inn et navn på 2–128 tegn eller et organisasjonsnummer.");
            } else {
              setFeltfeil(undefined);
              søk.mutate({ soeketekst: tekst });
            }
          }}
        >
          <Search
            autoComplete="off"
            disabled={isPending}
            error={feltfeil}
            hideLabel={false}
            label="Navn eller organisasjonsnummer"
            maxLength={128}
            onChange={(tekst) => {
              setSøketekst(tekst);
              setFeltfeil(undefined);
              setValgtOrgnr("");
              søk.reset();
              resetLagring();
            }}
            size="small"
            value={søketekst}
          >
            <Search.Button loading={søk.isPending}>Søk</Search.Button>
          </Search>
        </form>
      </search>

      <div aria-live="polite">
        {søk.isPending && <BodyShort size="small">Søker i Enhetsregisteret …</BodyShort>}
        {søk.data && (
          <BodyShort size="small">
            {søk.data.totaltAntall === 0
              ? "Ingen treff. Prøv et annet søk, eller velg «Legg til manuelt»."
              : søk.data.totaltAntall > søk.data.enheter.length
                ? `Viser ${søk.data.enheter.length} av ${søk.data.totaltAntall} treff. Avgrens søket for å se færre treff.`
                : `${søk.data.totaltAntall} treff`}
          </BodyShort>
        )}
      </div>
      {søk.isError && (
        <Alert size="small" variant="error">
          {isAxiosError(søk.error) && søk.error.response?.status === 404
            ? "Søket er ikke tilgjengelig. Last siden på nytt, eller velg «Legg til manuelt»."
            : isAxiosError(søk.error) && søk.error.response?.status === 400
              ? "Skriv inn et organisasjonsnavn eller et gyldig organisasjonsnummer."
              : "Kunne ikke søke i Enhetsregisteret. Prøv igjen, eller velg «Legg til manuelt»."}
        </Alert>
      )}
      {søk.data && søk.data.enheter.length > 0 && (
        <RadioGroup
          disabled={isPending}
          legend="Velg organisasjon"
          onChange={(orgnr: string) => {
            resetLagring();
            setValgtOrgnr(orgnr);
            trackEvent("organisasjon valgt", { method: "radio" });
          }}
          size="small"
          value={valgtOrgnr}
        >
          <Box css={{ maxHeight: "24rem", overflow: "auto" }}>
            <Table size="small">
              <Table.Header>
                <Table.Row>
                  <Table.HeaderCell scope="col">Organisasjon</Table.HeaderCell>
                  <Table.HeaderCell scope="col">Organisasjonsnummer</Table.HeaderCell>
                  <Table.HeaderCell scope="col">Poststed</Table.HeaderCell>
                  <Table.HeaderCell scope="col">Type og status</Table.HeaderCell>
                </Table.Row>
              </Table.Header>
              <Table.Body>
                {søk.data.enheter.map((enhet) => (
                  <Table.Row key={enhet.organisasjonsnummer} selected={enhet.organisasjonsnummer === valgtOrgnr}>
                    <Table.DataCell>
                      <Radio value={enhet.organisasjonsnummer}>{enhet.navn}</Radio>
                    </Table.DataCell>
                    <Table.DataCell>{enhet.organisasjonsnummer}</Table.DataCell>
                    <Table.DataCell>{enhetsadresse(enhet)?.poststed ?? "–"}</Table.DataCell>
                    <Table.DataCell>
                      {[
                        enhet.overordnetEnhet ? "Underenhet" : "Hovedenhet",
                        enhet.organisasjonsform.kode === "ENK" ? "Enkeltpersonforetak" : null,
                        enhet.konkurs ? "Konkurs" : null,
                        enhet.underAvvikling ? "Under avvikling" : null,
                      ]
                        .filter(Boolean)
                        .join(", ")}
                    </Table.DataCell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table>
          </Box>
        </RadioGroup>
      )}
      {adresse && valgtEnhet && (
        <VStack gap="space-4">
          <BodyShort size="small" weight="semibold">
            Adresse i Enhetsregisteret
          </BodyShort>
          <AdresseVisning
            adresselinjer={[...adresse.adresse, [adresse.postnummer, adresse.poststed].filter(Boolean).join(" ")]}
            navn={valgtEnhet.navn}
          />
        </VStack>
      )}
      <HStack justify="space-between">
        <Button onClick={onAvbryt} size="small" type="button" variant="tertiary">
          Avbryt
        </Button>
        <Button
          disabled={!valgtEnhet}
          loading={isPending}
          onClick={() => {
            if (valgtEnhet) {
              onBekreft({
                type: "Organisasjon",
                organisasjonsnummer: valgtEnhet.organisasjonsnummer,
                navn: valgtEnhet.navn,
              });
            }
          }}
          size="small"
          type="button"
        >
          Lagre og lukk
        </Button>
      </HStack>
      {!!error && <OrganisasjonsmottakerFeil error={error} />}
    </VStack>
  );
}

function enhetsadresse(enhet: Registerenhet) {
  return enhet.postadresse ?? enhet.forretningsadresse ?? enhet.beliggenhetsadresse;
}
