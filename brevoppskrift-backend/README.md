# Brevoppskrift-backend

Modulen inneholder den versjonerte utkastmodellen, dokumentvalidering,
serverstempling av gjennomgang og JSON-serialisering.

Lagringslaget bruker PostgreSQL, Exposed, HikariCP og Flyway. Utkast lagres
som JSONB med revisjonskontroll, unik aktiv kilde og arkivering.
`openDatabase` kjører migreringene i `src/main/resources/db/migration`
før tilkoblingspoolen returneres. Ktor-applikasjonen bruker det samme
lagringslaget og pakker katalog, generator og forhåndsvisning.
Backend har container- og dev-oppsett, men deploy krever en separat
operatørhandling. BFF har Entra-identitet og Wonderwall uten automatisk
innlogging. BFF kobler inn autentisert workshopproxy på `/api`, men
verkstedrutene i frontend er ikke åpnet. Gammel mallesing og Word-eksport
er fortsatt anonyme.

Bygg og test:

```shell
./gradlew :brevoppskrift-backend:build
```

Lagringstestene krever Docker og starter en isolert PostgreSQL-container.

## API og autentisering

`/api/v1` krever et gyldig Entra-token fra en forhåndsautorisert klient
med Nav-brukerkontekst. Lesere kan hente katalog, utkast, generert Kotlin
og forhåndsvisning. Endringer krever den konfigurerte editorgruppen.
Lagring bruker revisjonskontroll og serverstemplet gjennomgang.
Feil returneres som `application/problem+json`, og request-body har en
størrelsesgrense på 5 MiB, eller 200 KiB for KI-forslag.

Helseendepunktene `/isAlive` og `/isReady`, samt `/metrics`, er offentlige
i backend. Readiness krever fungerende database. KI og varsling er valgfrie;
capabilities oppgir om de er konfigurert. KI-rutene returnerer 503 uten tjeneste.
PR-ruter finnes, men innsending gir 503 uten konfigurert PR-tjeneste.
GitHub, KI og Slack kan aktiveres uavhengig.

### BFF-proxy

Wonderwall håndterer innlogging, mens BFF bruker `@navikt/oasis` til å
validere brukerens Entra-token mot JWKS og utveksle det til backendens
scope med OBO gjennom Texas. `/api` gir 401 uten gyldig brukertoken med
Nav-brukerkontekst, uten login-redirect eller
HTML. Backend beholder ansvaret for leser-/editorrettigheter.
Cookies og interne token-/CSRF-headere videresendes ikke til backend.
Alle API-svar har `Cache-Control: no-store`.

Skrivekall krever eksakt godkjent `Origin` og `Content-Type: application/json`;
`Sec-Fetch-Site: cross-site` avvises også. Manglende, `null` og ukjent origin
gir 403; skjematyper og manglende JSON-innholdstype gir 415.
Kontrollen kjøres før OBO og videresending. Begge dev-ingressene er godkjent,
uten CSRF-token, egen CSRF-cookie eller tokenendepunkt. API-et åpner ikke for
cross-origin-tilgang med CORS. `/brevbaker`, statiske filer og gamle malsider forblir
anonyme; legacy-proxyen fjerner cookies og Authorization.

BFF krever `BREVOPPSKRIFT_BACKEND_URL`, `BREVOPPSKRIFT_BACKEND_SCOPE`,
`PUBLIC_ORIGINS`, `AZURE_OPENID_CONFIG_ISSUER`, `AZURE_OPENID_CONFIG_JWKS_URI`,
`AZURE_APP_CLIENT_ID` og alle tre Texas-endepunktene `NAIS_TOKEN_ENDPOINT`,
`NAIS_TOKEN_INTROSPECTION_ENDPOINT` og `NAIS_TOKEN_EXCHANGE_ENDPOINT`
ved oppstart. `PUBLIC_ORIGINS` er en kommaseparert, ikke-tom liste med
godkjente origins. Nais injiserer auth-konfigurasjonen; Compose laster
BFF-ens dev-miljøfil og setter Texas-endepunktene eksplisitt.
Oasis håndterer signatur, issuer, audience, utløp, JWKS- og OBO-cache;
transportpolicyen følger biblioteket og Texas-konfigurasjonen.
BFF bruker ikke klienthemmeligheten selv. OBO- og backendtilkoblingsfeil
gir en trygg 503.

Morgan logger tidspunkt, metode, fast ruteetikett (`/api` eller `/brevbaker`),
status og responstid, også ved auth-/CSRF-avvisning. Helseendepunkter,
rå URL-er, query-parametere, headere og request-body logges ikke.
Legacy-proxyen logger transportfeilkoder separat.

```shell
npm test --prefix brevoppskrift-web/bff
```

`application.conf` leser Entra- og databasekonfigurasjon fra miljøet.
Klientlisten kommer fra `AZURE_APP_PRE_AUTHORIZED_APPS`, og
`EDITOR_GROUP_ID` bestemmer skrivetilgang. `installDist` lager
applikasjonen under `build/install/brevoppskrift-backend`.
Git og Kotlin-kompilatoren trengs ikke i runtime.

## PR-jobber

`POST /api/v1/utkast/{id}/pr` krever editorrettighet, gjeldende revisjon
og et READY-utkast som består genereringskontrollen. Jobben lagrer et
uforanderlig revisjonssnapshot i PostgreSQL og returnerer 202. Gjentatt
innsending av samme revisjon returnerer samme jobb.

`GET /api/v1/utkast/{id}/pr` gir siste jobbstatus og eventuell PR-lenke
eller feilkode. Interne leases og dokumentinnhold returneres ikke.

Workeren starter med applikasjonen og krever en PR-tjeneste. Den bruker
tre-minutters leases, 150 sekunders operasjonsgrense og maksimalt tre
forsøk. Midlertidige feil prøves igjen etter 30 sekunder. Ved avslutning
avbrytes pågående transport; en ny worker kan overta etter lease-utløp.

`pullRequests` er true når GitHub-adapteren er konfigurert. Testene bruker
fake transport mot en isolert PostgreSQL-database, uten reelle GitHub-kall.

## GitHub

Adapteren bruker bare `api.github.com` og `navikt/pensjonsbrev`.
En GitHub App konfigureres med `GITHUB_APP_ID`,
`GITHUB_APP_INSTALLATION_ID` og `GITHUB_APP_PRIVATE_KEY`. Nøkkelen må være
ukryptert RSA PEM i PKCS#1- eller PKCS#8-format, med minst 2048 bits.
PEM leses med Bouncy Castle; signering bruker JCA og Auth0 JWT.
Appen må være installert på repositoryet med `Contents: write` og
`Pull requests: write`. Hvert installation-token begrenses til dette
repositoryet og disse rettighetene.

Delvis eller ugyldig konfigurasjon avvises ved oppstart. Credentials skal
komme fra secret-konfigurasjon; ingen integrasjon aktiveres i Nais her.

Nye maler baseres på aktuell main, også med importerte vedlegg.
Importerte utkast beholder den betrodde
opprinnelige kildecommitten; vedlegg fra andre commits krever at deres
kildefiler er identiske i valgt base. Rekursive treoppslag avvises ved
avkorting og begrenses til 8 MiB før parsing. Øvrige svar begrenses til
1 MiB. PR-en skriver bare til avgrensede Kotlin-stier i målmodulene og
utviklersjekklister. Uendrede delte avhengigheter utenfor disse stiene
utelates bare når innholdshashen matcher den betrodde importen.
Importerte malers hjelpetester og sjekklister får kildecommit i navnet,
slik at gjenimport ikke overskriver eksisterende hjelpefiler.
Eksisterende filer utenfor importgrunnlaget overskrives ikke.

Branchen er stabil per utkast/revisjon. En eksisterende branch må ha
samme eksportinnhold uten andre filendringer; referanser force-oppdateres
eller slettes aldri. Tapt PR-svar og opprettingsrace kan gjenopptas uten
en ny PR. PR-en opprettes som utkast mot main; utvikleren håndterer
registrering, tester, API-kompatibilitet og eventuelle mergekonflikter.
Adapteren merger ikke.

## KI og Slack

Vertex aktiveres når `VERTEX_PROJECT_ID`, `VERTEX_LOCATION` og
`VERTEX_MODEL` er satt. Delvis eller ugyldig konfigurasjon avvises ved
oppstart. Adapteren henter token fra Google metadata-tjenesten med
`Metadata-Flavor: Google` og bruker `aiplatform.eu.rep.googleapis.com`.
Google Workload Identity og nettverkstilgang må være konfigurert i
kjøremiljøet; ingen credentials hentes ved applikasjonsoppstart.

KI-forslag krever editorrettighet og lagres ikke automatisk. Maksimalt
to forslag behandles samtidig, med 30 sekunders samlet tidsgrense.
Teksten kan ha inntil 100 000 tegn og instruksjonen 1 000 tegn.
Svar må bevare plassholdere og balansert `<b>`/`<i>`-markering; annen
HTML avvises. Tokenresponser begrenses til 16 KiB og modellresponser
til 1 MiB før JSON-parsing. Forslag er ikke faglig godkjenning.

Slack aktiveres uavhengig med `SLACK_WEBHOOK_URL`, som må være en
HTTPS-webhook under `hooks.slack.com/services/`. Webhooken skal komme
fra secret-konfigurasjon, ikke kildekode. Varsler inneholder hendelsestype,
antall og eventuell verkstedlenke, ikke utkastnavn eller dokumenttekst.
Varslingsfeil hindrer ikke lagring av utkast.

HTTP-klientene følger ikke redirects og prøver ikke kall automatisk på nytt.
Vertex har 20 sekunders request-/socketgrense, GitHub 10 sekunder, Slack 3 sekunder og
tilkoblinger 5 sekunder. Metrikker bruker faste tjeneste-/operasjonsnavn
uten URL-er, webhooker, token eller brevtekst. Adapterne deler en
applikasjonseid engine og lukkes ved avslutning; fake engines i tester
beholder sitt eksterne eierskap.

## Generert API-kontrakt

OpenAPI-spesifikasjonen på `/swagger-internal/documentation.json` bygges
fra de reelle Ktor-rutene, kodeinferens og Jackson-modellen.
`RequestBodyLimit` avgrenser innlesingen før `receive<T>()` deserialiserer.
Body- og svartypene infereres fra rutene. Felles feilresponser og krav om
request-body legges til via Ktors stabile OpenAPI-modell.
Tester kontrollerer konvolutter, feilformat, skalartyper, defaultverdier,
diskriminatorer, nullbarhet, maps og rekursive referanser.

```shell
./gradlew :brevoppskrift-backend:generateApiTypes
```

Oppgaven starter testapplikasjonen med en syntetisk PostgreSQL-database,
eksporterer `build/openapi-spec.json` og bruker `openapi-typescript` til
å generere `brevoppskrift-web/frontend/src/verksted/api-types.ts`.
CI regenererer og kontrollerer kontraktdrift. Filen skal ikke håndredigeres.

Npm-verktøyene ligger separat i `openapi/`: generatoren trenger
TypeScripts JavaScript-kompilator-API, ikke frontendens native kompilator.

## Kildekatalog

`generateSourceCatalogue` leser registrerte maler og tilhørende Kotlin-kilder
fra én Git-commit (`HEAD`), ikke fra arbeidskopien. Oppgaven kjøres før
`processResources` og pakker katalogen i biblioteket. Importverktøyets
Kotlin-kompilator/PSI ligger i `authoringTools`, ikke på runtime-classpath.
Oppgaven kjøres også når bare committen har endret seg.

Bygget bruker `/usr/bin/git` uten PATH-oppslag. En annen installasjon kan
angis med `-PauthoringGitExecutable=/absolutt/sti/til/git`; relative stier
og filer som ikke er kjørbare, avvises.

Katalogen oppgir hvilke maler som kan importeres, med diagnostikk for
profiler som ikke støttes. Importerte maler tillater bare tekstendringer;
struktur, metadata, felt og kildeidentitet er låst.

`BuildSourceCatalogue.persistent` beholder betrodde, redigerbare
kildeversjoner i PostgreSQL før katalogen tas i bruk. Tidligere utkast kan
dermed valideres selv om malen er endret eller fjernet fra neste bygg.
Historiske oppslag krever eksakt kilde-ID, commit og filhash-er.
Ved validering av endringer brukes `checkSource(draft, expected)` med
lagret utkast som forventet opphav. Repositoryet avviser også endret
opphav for roten og eksisterende vedleggskopier innenfor skrivetransaksjonen.

## Kotlin-generering

`KotlinDraftGenerator` lager mal, DTO, syntetiske rendringstester og en
utviklersjekkliste for nye autobrev, redigerbare brev og vedlegg.
Målmodulene er uføre, pensjon, alder og planlegge-pensjon.
Profiler som ikke støttes, avvises med diagnostikk uten genererte filer.

For importerte maler patches bare endrede tekstliteraler i den betrodde
kildeversjonen. Uendret kilde og tilhørende DTO beholdes byte for byte,
inkludert kommentarer, formatering og språkorden. Generering krever ikke
Git eller et kildecheckout ved kjøring.

Generatoren returnerer filer som data uten å skrive dem inn i
målmodulene eller registrere nye maler. GitHub-adapteren kan bruke
eksporten til å opprette en branch og utkast-PR.
Utvikleren må kontrollere blant annet brevkode, registrering,
feature-toggle og eventuell publisering av API-modeller før innføring.

Kontroller kompilering, HTML-rendring og DTO-JSON mot de faktiske
målmodulene og Brevbakers Jackson-oppsett:

```shell
./gradlew :brevbaker:brevdata:publishToMavenLocal :brevbaker:markup-model:publishToMavenLocal :brevbaker:markup-dsl:publishToMavenLocal :brevbaker:brevbaker-api:publishToMavenLocal
./gradlew :brevoppskrift-backend:verifyGeneratedTemplates --no-configuration-cache
```

Kontrollen bruker syntetiske autobrev, redigerbare brev og vedlegg i alle
fire målmoduler, på bokmål, nynorsk og engelsk. Prøvekildene og resultatene
ligger under modulens `build/`; målmodulenes kildefiler endres ikke.
Denne kontrollen krever deaktivert configuration cache. Vanlig modulbygg
kan fortsatt bruke configuration cache.

## HTML-forhåndsvisning

`HtmlDraftPreview` validerer utkastet og viser strukturerte tekstnoder,
felt, vilkår, gjentakelser og vedlegg på valgt språk og med valgt scenario.
Tekst og scenarioverdier HTML-escapes. Manglende verdier, låst kildeinnhold
og avkorting gir eksplisitte advarsler.

Forhåndsvisningen tolker bare utkastmodellen. Den kjører ikke Kotlin,
frasekall eller skjult logikk fra originalmalen. For kildeimporterte
utkast vises denne begrensningen i resultatets advarsler.

HTML er ikke en garanti for ferdig PDF-layout eller full semantikk i
originalmalen. Faktisk rendring må fortsatt kontrolleres med målmodulens
tester. Forhåndsvisningen er en ren transformasjon uten HTTP-server,
nettverkskall eller lagringsendringer.

## Lokal stack

Bruk Docker Compose 2.24.4 eller nyere, med Buildx/BuildKit og
[packages.read-oppsett for npm og Gradle](../README.md#oppsett-av-packagesread-token).
Oppsettet bruker profilen `brevoppskrift` i `docker-compose.yml`, med
felles nettverk, Brevbaker og PDF-bygger, og en egen vedvarende PostgreSQL 18-
database. Brevoppskrifts publiserte porter bindes til loopback.
Prosjektnavnet er `pensjonsbrev` på tvers av worktrees; kontroller at
portene ikke er opptatt av et annet prosjekt før oppstart.

Etter merge av B-stacken bruker lokal kjøring Entra-identitetene til
`brevoppskrift-backend` og `brevoppskrift-web` i `dev-gcp`. Begge dev-
applikasjonene må være deployet med Azure-konfigurasjon først; det
opprettes ingen egne lokale Entra-registreringer. BFF-manifestet inkluderer
`http://localhost:8088/oauth2/callback` for lokal Wonderwall.

Fetch-scriptene finner gjeldende Azure-secret via dev-applikasjonens
miljøkonfigurasjon, etter samme mønster som Skribenten. Hent denne og
Brevbakers Unleash-konfigurasjon med Nais-tilgang. Kommandoene henter
secrets; ikke logg eller commit innholdet.

```shell
./brevoppskrift-backend/fetch-secrets.sh
./brevoppskrift-web/bff/fetch-secrets.sh
(cd pensjon/brevbaker && ./fetch-secrets.sh)
./gradlew :brevoppskrift-backend:build :pensjon:brevbaker:build :brevbaker:pdf-bygger:build
npm ci --prefix brevoppskrift-web/bff
npm ci --prefix brevoppskrift-web/frontend
npm run build --prefix brevoppskrift-web/bff
docker compose --profile brevoppskrift up -d --build
npm run dev --prefix brevoppskrift-web/frontend
```

Åpne `http://localhost:8088/vite-on`. Wonderwall videresender anonym
mallesing til BFF; BFF videresender `/brevbaker` til lokal Brevbaker.
Backend kan kontrolleres direkte på `http://localhost:8087/isReady`;
`/api/v1/meg` skal gi 401 uten token både direkte og gjennom BFF.
Workshopproxyen bruker lokal Texas og backend, men frontendens
verkstedruter er ennå ikke åpnet.
Ingen KI-, Slack- eller GitHub-konfigurasjon lastes av Compose-oppsettet.

Azure-filer og midlertidige fetch-filer er ignorert av Git. Backendens
Docker-kontekst inneholder bare installerte biblioteker; BFF-konteksten
inneholder bare runtime-pakken, dependencies og offentlig frontend, ikke
`.env`, kildekode eller tester. Nye lokale credentials skal aldri bakes inn i image.

```shell
docker compose --profile brevoppskrift stop
```

Dette stopper Brevoppskrift og de felles tjenestene, men beholder containere og data.
Ikke bruk `down -v` hvis lokale utkast skal beholdes.
Ved overgang fra prosjektnavnet `brevoppskrift` må eksisterende utkast
overføres fra det gamle databasevolumet; det nye prosjektet gjenbruker det ikke automatisk.

## Dev-utrulling og stoppgrense

Bare workflowen `deploy: brevoppskrift-backend` deployer backend.
Den startes manuelt fra `main`, etter merge og separat deploygodkjenning.
Andre refs stoppes før verifisering, imagebygg og deploy. Workflowen krever
backendtester, kontraktdrift-kontroll, ekte generert Kotlin-/render-/DTO-
verifisering og signert/attestert image før deploy til `dev-gcp`.
Det finnes ingen automatisk backend-deploy eller prod-deploy.

BFF deployes av sin eksisterende workflow ved merge. Provisjoner og
kontroller først BFF-ens Entra-identitet; backendens inbound-regel må
resultere i korrekt BFF-klient i `AZURE_APP_PRE_AUTHORIZED_APPS`.
Backend får Cloud SQL, tre forbindelser per pod, editorgruppen
`c331c338-5d39-45eb-a9c7-4e909c81768a` og ingen offentlig ingress.
Bekreft gruppe-ID og operatørens tilgang før første utrulling.
Integrasjonene forblir av uten credentials. Utgående tilgang til GitHub API
(`api.github.com`) er klargjort; dette aktiverer ikke GitHub-adapteren.

Før neste BFF-lag merges, kontroller begge backend-replikaer:

- `/isAlive` og `/isReady` gir 200, og migrering/katalogoppstart er ferdig.
- Manglende, ugyldig eller feil klienttoken gir 401 på `/api/v1`.
- Et OBO-token fra riktig BFF med Nav-brukerkontekst gir lesertilgang;
  skriving krever editorgruppen og avvises ellers med 403.
- Et syntetisk utkast kan lagres, hentes og gjenåpnes etter omstart.
- Begge eksisterende BFF-ingresser tillater anonym mallesing og Word-eksport
  uten innloggingsredirect. Ingen verkstedinngang er åpnet.

Dette krever en reell dev-verifisering av en autorisert operatør.
Lokal syntetisk verifisering erstatter ikke Entra-/nettverkskontrollen.

## Observerbarhet og rollback

`/metrics` skrapes av Nais. Følg readiness, pod-restarts/OOM, Hikari-poolen,
`ktor_http_server_requests_seconds_*` og integrasjonenes faste
tjeneste-/operasjonsmetrikker. Undersøk vedvarende 5xx, økte 401/403,
full tilkoblingspool og PR-jobber som blir stående etter lease-utløp.
Loki/Elastic får strukturerte logger uten brevtekst eller credentials.
Alarmregler og dashboard er ikke provisjonert av dette oppsettet.

Ved feil: behold databasen og Entra-registreringene, og redeploy et kjent
kompatibelt, attestert image fra main. Ikke slett applikasjon/Cloud SQL
eller bruk migreringsrollback for et imageproblem. Dette laget endrer
ingen databaseskjemaer. BFF kan rulles tilbake til tidligere runtime
uten workshopproxy; behold identitet og nettverksregler når senere lag
bruker dem. Verifiser readiness, autentisering, lagring og anonym lesing
på nytt etter rollback.
