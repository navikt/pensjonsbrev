# Brevoppskriften - Autodokumentasjon for Brevbaker brev

For å bruke npm trenger du ha `node` installert.
Vi anbefaler at du bruker [asdf](https://asdf-vm.com/) slik at du automatisk kjører nødvendige pakker på støttet versjon.
`asdf` vil sette riktige versjoner for diverse pakker som trengs i dette repoet. Se `.tool-versions` i rot-folderen.

Etter at Node er installert kjører du følgende kommandoer for å starte:

```bash
npm i
npm run dev
```

Da vil Vite sin dev-server kjøre på `localhost:5173`.
For at API-kall skal fungere lokalt, anbefaler vi at du kjører via BFF.

Kjør docker compose med brevoppskrift-profilen for å kjøre opp BFF:

```bash
docker compose --profile brevoppskrift up -d --build
```

Åpne http://localhost:8088/vite-on

## Kjøre lokal frontend mot dev-miljøet

Start dev-serveren lokalt (`npm run dev`) og gå deretter til
https://pensjon-brevoppskrift.intern.dev.nav.no/vite-on

## Klientgrunnlag for malverkstedet

`src/verksted` har en API-klient og lokal lagringstilstand, men ingen registrerte
verkstedruter eller innganger fra lesesidene. Typene avledes fra genererte
`api-types.ts`; normaliseringen fyller inn serverens standardverdier uten å
kreve tekst på språk som mangler. Skriving bruker samme-origin JSON uten egen
CSRF-tokenflyt. Lagring er eksplisitt og bevarer lokalt arbeid ved konflikt,
sesjonsutløp og redigering mens en forespørsel pågår.

Editoroperasjoner, språk-/scopehjelpere, klientvalidering og diffberegning er
rene funksjoner i samme mappe. Klientvalideringen erstatter ikke serverens
kontroller. Lange tekster får en grovere, tapsfri diff med avgrenset minnebruk.
