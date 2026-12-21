# Pensjonsbrev

This is a mono-repo for the microservices that together form the new letter ordering system.

## Dokumentasjon

Dokumentasjonen fra `docs`-mappa i dette repoet blir automatisk publisert til https://navikt.github.io/pensjonsbrev/

## Lokal kjøring av brevbaker og pdf-bygger

For å kjøre løsningen lokalt må man ha docker og docker compose installert.
Bygging av brevbakeren krever at du har konfigurert gradle med packages.read token for å hente pakker.
Se [seksjonen under for oppsett av read token i gradle](#for-gradle).

Docker-imagene bygges på Chainguard-baseimages fra `europe-north1-docker.pkg.dev/cgr-nav`, som krever innlogging.
Du må derfor ha gcloud cli installert, og logge inn og konfigurere docker én gang:

```bash
gcloud auth login
gcloud auth configure-docker europe-north1-docker.pkg.dev
```

Bruk følgende for å bygge og kjøre:

```bash
./gradlew :pensjon:brevbaker:build :brevbaker:pdf-bygger:build
```

Dersom du kun skal kjøre brevbaker og pdf-bygger og ikke skribenten må du fortsatt pga en bug i docker-compose generere tomme env files for skribenten:

```bash
(mkdir -p - skribenten-backend/secrets skribenten-web/bff)
(touch skribenten-backend/secrets/azuread.env skribenten-backend/secrets/unleash.env skribenten-web/bff/.env)
```

```bash
docker compose up -d --build
```

Compose bruker det faste prosjektnavnet `pensjonsbrev`, også fra git worktrees.
Brevbaker og PDF-bygger starter alltid; profiler legger til tjenester:

```bash
docker compose --profile skribenten up -d --build
docker compose --profile brevoppskrift up -d --build
docker compose --profile skribenten --profile brevoppskrift up -d --build
docker compose --profile locust up -d --build
```

Locust brukes til ytelsestesting. Bruk eksplisitte profiler til vanlig;
`--profile "*"` inkluderer også Locust.
Ved bytte av worktree eller oppsett kan du først stoppe alle tjenester i prosjektet:

```bash
docker compose --profile "*" stop
```

Start deretter ønsket oppsett med `up -d --build` fra det nye worktreet.
En mindre profilkombinasjon stopper ikke tjenester som allerede kjører.
Prosjekter med andre navn må stoppes separat; finn dem med `docker compose ls --all`.
`-p` og `COMPOSE_PROJECT_NAME` overstyrer det faste prosjektnavnet.

### Lokal kjøring av skribenten backend/front-end og brevbaker/pdf-bygger

1. For å hente alle secrets må du ha installert:
   - gcloud cli
   - kjørende docker/colima
   - naisdevice med standard dev-miljø tilganger
   - nais-cli (cli.nais.io)
2. Hent alle secrets:
   ```bash
   ./fetch-secrets.sh
   ```
3. Sett opp tokens for npm og gradle [se oppsett av packages.read token](#oppsett-av-packagesread-token)
4. Kjør følgende for å bygge alle applikasjonene og publisere docker images til lokalt registry:

   ```bash
   (cd skribenten-web/bff && npm ci && npm run build)
   (cd skribenten-web/frontend && npm ci)
   ./gradlew build -x test
   ```

5. Kjør alle backend-tjenester
   ```bash
   docker compose --profile skribenten up -d --build
   ```
6. Kjør front-end. Applikasjonen krever at du logger på med en @trygdeetaten.no test bruker med saksbehandler tilganger.
   ```bash
   npm run dev --prefix skribenten-web/frontend
   ```
7. Åpne http://localhost:8083/vite-on for å koble front-enden opp mot bff(backend for front-end).

### Lokal kjøring av brevoppskrift

Brevoppskrift bruker profilen `brevoppskrift` i `docker-compose.yml`,
med Brevbaker og PDF-bygger som felles tjenester. Se
[lokal stack og dev-utrulling](brevoppskrift-backend/README.md#lokal-stack)
for Azure-oppsett, bygg og oppstart. Eksisterende mallesing er anonym;
workshopproxy og verkstedruter er ennå ikke koblet inn.

### Debugge tjenester i docker

Ulike docker-tjenester har eksponerte porter som du kan koble en remote debugger på.

I [docker-compose.yml](docker-compose.yml) finner du de ulike portene som mappes til remote debug for de ulike tjenestene.
F.eks her hvor remote agent kjører i containeren på port 5008 og mappes ut til 5018 som du kan bruke til å koble til remote-debugger.

```yaml
ports:
  - "5018:5008"
environment:
  - JAVA_TOOL_OPTIONS=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5008
```

#### Kjøre PEN lokalt utenfor docker compose

Vi har ikke noe bra oppsett for dette, men her er en oppskrift på hvordan man kan løse det.

1. Endre PEN_URL environment variable i docker-compose.yaml for skribenten-backend til `http://host.docker.internal:8089/pen/api/`

Om du får ConnectTimeoutException på kall til PEN fra skribenten, så betyr det mest sannsynlig at du har en brannmur som blokkerer. Følgende oppskrift er for linux.

1. Kjør `docker network ls` og merk deg NETWORK ID for "pensjon-local"
2. Sjekk at du har et network interface med navnet `br-<NETWORK ID>` ved å kjøre `ip link show`
3. Legg til en (midlertidig) regel for å tillate tilkobling til host fra docker compose med `sudo iptables -I INPUT 1 -i br-<NETWORK ID> -j ACCEPT`

### Oppsett av packages.read token

For å hente enkelte avhengigheter under byggene må du [lage ett github token](https://github.com/settings/tokens/new) med packages.read tilgang.

#### For gradle

legg tokenet og gir brukernavn i gradle.properties filen `$HOME/.gradle/gradle.properties`:

```
gpr.user=<github brukernavn>
gpr.token=<packages.read token>
```

#### For npm

For å hente npm pakker ved å legge inn brukernavn og samme token som passord med følgende kommando:

```bash
npm login --registry=https://npm.pkg.github.com --auth-type=legacy
```

### Endringer i biblioteks-koden

Vi bruker Kotlin Gradle-pluginens innebygde ABI-validering (`abiValidation`) for å se etter endringer i koden i modulene som inngår i biblioteket (per nå `brevbaker:brevdata`, `brevbaker:brevbaker-api`, `brevbaker:markup-model`, `brevbaker:markup-dsl`, `brevbaker:dsl` og `brevbaker:core`). Denne holder oversikt representert i .api-filer i disse modulene.

Ved endringer av public-kode i disse modulene - inkludert sletting av metoder eller nye metoder - må du huske å kjøre `gradle updateKotlinAbi` og sjekke inn de oppdaterte .api-filene. Glemmer du dette vil bygget feile - det kjører automatisk `gradle checkKotlinAbi`-kommandoen.

Mer om dette på https://kotlinlang.org/docs/api-guidelines-backward-compatibility.html

### Utvikle brevmaler og selectors

Når du endrer en dataklasse eller brevmal, kan Gradle kjøre KSP på nytt hver gang du
lagrer. IntelliJ må deretter lese de genererte selectorene fra disk.

1. Sett opp [lokale modellavhengigheter](#lokale-modellavhengigheter) én gang hvis du
   skal endre en modell i `alder`, `pensjon` eller `ufoere`.
2. Start KSP for modulen du jobber i, og la kommandoen kjøre. For `alder`:

   ```bash
   ./gradlew :alder:maler:kspKotlin --continuous
   ```

3. Endre og lagre dataklassen eller brevmalen. Vent til Gradle viser `BUILD SUCCESSFUL`.
4. Hvis IntelliJ fortsatt ikke finner den nye selectoren, velg **File → Reload All from Disk**.
   Med standard tasteoppsett er snarveien **⌘⌥Y** på macOS og **Ctrl+Alt+Y** på Windows/Linux.
   Bruk **Settings → Keymap** hvis du vil sjekke eller endre snarveien.

#### Lokale modellavhengigheter

For å bruke lokale endringer i `pensjon-api-model`, `alder-api-model` og `ufoere-api-model`
uten å publisere til Maven Local, legg dette i `~/.gradle/gradle.properties`:

```properties
localTemplateModels=true
```

Innstillingen brukes av både terminalen og IDE-en, på tvers av worktrees som bruker samme
Gradle-brukermappe. Synkroniser Gradle-prosjektet i IDE-en etterpå. Ikke legg innstillingen
i repoets innsjekkede `gradle.properties`.

Bruk `-PlocalTemplateModels=false` for å bygge mot publiserte modellversjoner i én kjøring.
Uten innstillingen bruker Gradle publiserte modeller som standard. Da kan du velge lokale
modeller for én kjøring med `-PlocalTemplateModels=true`.

#### KSP-kommandoer

Hvis du vil generere selectors én gang, kjør kommandoen uten `--continuous`:

```bash
./gradlew :alder:maler:kspKotlin
```

Bruk `:pensjon:maler:kspKotlin` eller `:ufoere:maler:kspKotlin` for de andre domenene.
`:etterlattemaler:kspKotlin` og `:planlegge-pensjon-maler:kspKotlin` kan også kjøres med
`--continuous`. De har modellene i malmodulen og trenger ikke `localTemplateModels`.
KSP bygger nødvendige avhengigheter, men kompilerer ikke selve malmodulen eller kjører tester.

Trykk Ctrl+D i terminalen (på Windows også Enter), eller stopp prosessen for å avslutte
`--continuous`. Start prosessen på nytt etter endringer i byggfiler, avhengigheter eller
Gradle-innstillinger.

Vanlig kompilering, tester og releasebygg kjøres separat. Lokal modellmodus erstatter ikke
kravene til versjonsendring og kompatibilitet når du publiserer API-endringer. Publiserte
fellesbiblioteker må fortsatt være tilgjengelige.

#### Hvis en selector mangler

- Hvis IntelliJ ikke finner selve DTO-en, sjekk `localTemplateModels` og at du har synkronisert
  Gradle-prosjektet etter at du slo på innstillingen.
- Hvis bare selectoren mangler etter **Reload All from Disk**, sjekk at KSP-kjøringen lyktes,
  og at malen har `@TemplateModelHelpers`. Du finner de genererte filene under modulens
  `build/generated/ksp`. Ikke rediger dem.
- Hvis du mistenker problemer med inkrementell KSP, prøv kommandoen med `-Pksp.incremental=false`.

### Låsing av avhengigheter i biblioteksmodulene

De samme modulene (`brevbaker:brevdata`, `brevbaker:brevbaker-api`, `brevbaker:markup-model`, `brevbaker:markup-dsl`, `brevbaker:dsl` og `brevbaker:core`) bruker Gradles innebygde dependency locking (`dependencyLocking { lockAllConfigurations() }`) for å liste opp avhengigheter i hver sin `gradle.lockfile`.

Bygget feiler ved avvik fra det som er låst i `gradle.lockfile`. Endrer du en avhengighet i en av disse modulene (f.eks. ved å bumpe en versjon i `gradle/libs.versions.toml`) må du regenerere lockfilen for den aktuelle modulen og sjekke inn den oppdaterte filen:

```bash
./gradlew :brevbaker:brevdata:dependencies --write-locks
```

For Dependabot-PR-er gjøres dette automatisk av `.github/workflows/dependabot-gradle-lockfiles.yml`, som committer oppdaterte lockfiler til PR-en. Commits fra `GITHUB_TOKEN` starter ikke nye workflow-kjøringer, så du må trigge CI på nytt (f.eks. lukke og gjenåpne PR-en) før merge.

### Ytelsestesting med locust

Ytelsestesten er i utgangspunktet satt opp til å teste vedtaksbrevet UNG_UFOER_AUTO.

1. Evt. rediger `brevbaker/locust/autobrev_request.json` om du ønsker å teste et annet brev.
2. Kjør `.brevbaker/locust/fetch-secrets.sh`
3. Start docker compose med locust profil `docker compose --profile locust up`
4. Gå inn på locust grensesnittet via http://localhost:8089/ og skriv inn url til endepunktet du ønsker å ytelses-teste.
   [Se dokumentasjon fra locust for mer info om bruk.](http://docs.locust.io/en/stable/quickstart.html#locust-s-web-interface)

## Miljøvariabler for integrasjonstester

Følgende miljøvariabler kan settes for å styre oppførselen til `PDFByggerTestContainer` under kjøring av integrasjonstester:

| Miljøvariabel                 | Beskrivelse |
|-------------------------------|-------------|
| `BRUK_LOKAL_PDF_BYGGER`       | Sett til `true` for å kjøre integrasjonstestene mot din lokalt bygde pdf-bygger (`pensjonsbrev-pdf-bygger:latest`) i stedet for å hente imaget fra GitHub Container Registry. |
| `TESTCONTAINERS_REUSE_ENABLE` | Sett til `true` for å gjenbruke pdf-bygger-containeren mellom kjøringer, noe som kan redusere oppstartstid ved lokal utvikling. Husk å stoppe den kjørende testcontaineren manuelt dersom du ønsker å oppdatere docker-imaget. |

### Bygge nytt lokalt pdf-bygger image

Bygg først jar-filen og deretter docker-imaget. Docker må være [konfigurert mot Chainguard-registryet](#lokal-kjøring-av-brevbaker-og-pdf-bygger) for å hente baseimaget.

```bash
./gradlew :brevbaker:pdf-bygger:installDist
docker build brevbaker/pdf-bygger
```

### Eksempel på lokal kjøring av integrasjonstester med lokal pdf-bygger

```bash
BRUK_LOKAL_PDF_BYGGER=true ./gradlew integrationTest
```

For å gjenbruke test-containeren mellom ulike tester og moduler:

```bash
BRUK_LOKAL_PDF_BYGGER=true TESTCONTAINERS_REUSE_ENABLE=true ./gradlew integrationTest
```

> **Merk:** Når du bruker `TESTCONTAINERS_REUSE_ENABLE=true` vil containeren fortsette å kjøre mellom test-kjøringer. Husk å stoppe den manuelt (f.eks. med `docker stop <container-id>`) dersom du har bygget et nytt pdf-bygger image og ønsker at testene skal bruke det oppdaterte imaget.

## Endring av obligatoriske felter i API-model

Brevbakeren bruker pensjon-api-model, alder-api-model og ufoere-api-model for bestilling av brev.
Api modellen eksporteres som artifakt og brukes av eksterne systemer for å fylle ut informasjon som kreves ved bestilling av brev.

Vi må kunne endre på obligatoriske felter i api modellen uten å ødelegge pågående brevbestillinger i produksjon.
For å oppnå dette må man ha en overgangsperiode hvor brevbakeren er kompatibel med gammel og ny versjon av api modellen.
Vi kan ikke bytte direkte over til ny versjon uten å gjøre avsender inkompatibel med mottaker(brevbaker), noe som vil kreve nedetid.

### Lage duplikate felter i en overgangsperiode

La oss si at vi skal erstatte ett felt annetBeloep med barnetillegg:

```
// før
data class PensjonsBrevDto(
    val annetBeloep: Int,
)

// etter
data class PensjonsBrevDto(
    val barnetillegg: Kroner,
)
```

En strategi for overgangen kan se slik ut:

1. Påkrev begge versjoner av feltene samtidig og bruk denne modellen på avsender-siden.
   Brevbakeren er satt opp til å ignorere ukjente felter(fail on unknown properties=false), så den vil fortsette å lese annetBeloep i dette tilfellet.
   ```
   // overgangsperiode
   data class PensjonsBrevDto(
       val barnetillegg: Kroner,
       val annetBeloep: Int,
   )
   ```
2. Ta i bruk de nye feltene i Brevbakeren. Nå vil brevbakeren ignorere det gamle feltet og bruke det nye:
   ```
   //
   data class PensjonsBrevDto(
       val barnetillegg: Kroner,
   )
   ```
3. Ta i bruk den nye versjonen i avsender systemet.

# Oppdatere LaTeX mal/avhengigheter

## Iterere på endringer

For å fort kunne oppdatere latex filene i pdf-byggeren under kjøring, anbefales det å kjøre følgende kommando som before launch for LatexVisualITest.

```bash
docker exec -u 0 -it pensjonsbrev-pdf-bygger-1 rm -rf /app/pensjonsbrev_latex && docker cp .brevbaker/pdf-bygger/containerFiles/latex pensjonsbrev-pdf-bygger-1:/app/pensjonsbrev_latex/
```

Da vil du kunne se på pensjon/brevbaker/build/test_visual/pdf resultatet av endringen fort.

## Se forskjell mellom endringer og gammel versjon

For å se at du kun har endret det du skal, så kan du kjøre følgende script etterpå:

```bash
folder=.brevbaker/pdf-bygger/build/test_visual
original_files=$folder/image_old
compare_to_folder=$folder/pdf
mogrify_folder=$folder/image_new
output_folder=$folder/out
mkdir -p $output_folder
mkdir -p $mogrify_folder
magick mogrify -path $mogrify_folder -format png -background white -alpha remove -alpha off -density 200 -quality 85 $compare_to_folder/*.pdf
for absolutefilename in $original_files/*.png; do
      filename=$(basename "$absolutefilename")
      echo -e "\n-------------------------------"
      echo comparing $filename
      magick compare -metric MAE -density 150 -compose multiply $original_files/$filename $mogrify_folder/$filename $output_folder/$filename
      echo -e "\n-------------------------------"
done
```

Først en gang for å lage bilder i image_new, så kan du kopiere bildene til image_old for å få ett sammenligningsgrunnlag.
Deretter kan du kjøre scriptet på nytt og få vite hvor ulike de er, samt en diff mellom bildene i out mappen.

Du vil også kunne se disse endringene med reg-suit ved å lage en pull-request.

## Oppdatere latex biblioteker

Ved først bygge brevbaker/pdf-bygger/latex.Dockerfile, så sette "from" i brevbaker/pdf-bygger/Dockerfile, kan du iterere over det å oppdatere latex imaget/pakker.
Når du er ferdig med det, så kan du kjøre github action workflowen "update-latex-image" på branchen, så vil den publisere ett nytt dato-stemplet image som kan tas i bruk i pdf-bygger/Dockerfile.

Vær obs på at pdf-bygger kjører med en egendefinert Java Runtime, bygd opp i pdf-bygger sin Dockerfile, som kun har med modulene fra Java vi bruker. Dermed får vi en så liten runtime som mulig. Ulempa med dette er at vi må passe på litt ekstra ved endringer. For eksempel er `localedata`-modulen viktig for å få norsk dato formatert riktig. Sjekk reg-suit eller ny opp mot gammel pdf fra lokal generering ved endringer i latex-delen, eller tekniske endringer som for eksempel Java-oppgradering, av pdf-bygger for å se at ting ser likt ut.

# Kode generert av GitHub Copilot

Dette repoet inneholder forekomster av kode generert av GitHub Copilot.

## Troubleshooting

#### Error når jeg prøver å koble meg til kubernetes cluster

```
ERROR: Cannot connect to kubernetes cluster dev-gcp:  getting credentials
Have you remembered to connect naisdevice? (see https://doc.nais.io/basics/access/)
```

- Hvis du har tidligere fulgt setupen, kan du prøve å verifiser at du er autensitert i gcloud, og potensielt oppdatere credentials ved å kjøre `gcloud auth login --update-adc`, så kan du prøve igjen.

#### Får ikke kjørt jq etter å ha lastet den ned

- Prøv `brew install jq`.
