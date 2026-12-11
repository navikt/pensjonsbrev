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

## Malverkstedet

Maloversikten lenker til `/arbeidsutkast`. Innloggede brukere kan lese utkast;
redigering krever backendens editorrolle. `/opprett` oppretter en ny mal eller
et utkast fra en støttet katalogkilde. `/arbeidsutkast/$draftId` viser editoren.
Wonderwall-innlogging starter ved inngang til verkstedet, ikke ved forhåndslasting
av lenker. De gamle malsidene og Word-eksporten krever fortsatt ikke innlogging.

Typene i `src/verksted` avledes fra genererte
`api-types.ts`; normaliseringen fyller inn serverens standardverdier uten å
kreve tekst på språk som mangler. Skriving bruker samme-origin JSON uten egen
CSRF-tokenflyt. Lagring er eksplisitt og bevarer lokalt arbeid ved konflikt,
sesjonsutløp og redigering mens en forespørsel pågår.

Editoroperasjoner, språk-/scopehjelpere, klientvalidering og diffberegning er
rene funksjoner i samme mappe. Klientvalideringen erstatter ikke serverens
kontroller. Lange tekster får en grovere, tapsfri diff med avgrenset minnebruk.

Editoren støtter språk, datafelt og valg, innhold, gjennomgang, scenarier og
versjonerte vedleggskopier. Importerte kildeprofiler tillater bare tekst og
oversettelser; strukturen er låst og scenariodata støttes ikke. HTML-visningen
evaluerer ikke original Kotlin og er ikke en garanti for endelig PDF-layout.
Grunnlinje, status og levering krever et lagret utkast. KI og PR-oppretting er
bare tilgjengelige når backendens capabilities bekrefter at de er konfigurert.
KI-forslag godtas alltid eksplisitt; PR-er blir ikke automatisk merget.

Ved sesjonsutløp åpnes ny innlogging i en separat fane uten å fjerne lokalt arbeid.
Ved revisjonskonflikt kan lokale endringer lastes ned som JSON; serverversjonen
erstatter dem bare etter eksplisitt bekreftelse. Navigasjon bort fra ulagret arbeid
krever også bekreftelse. Feilede bakgrunnskall unmount-er ikke editoren.

For innlogget lokal kjøring brukes den dedikerte stacken beskrevet i
[`brevoppskrift-backend/README.md`](../../brevoppskrift-backend/README.md).
Frontendens interaksjoner testes med `npm test`. Manuell verifisering i et
fungerende nettlesermiljø må dekke anonym lesing/Word, login/roller,
oppretting/import, lagring/gjenåpning, konflikt, sesjonsutløp og smal skjerm
før verkstedet åpnes i dev.
