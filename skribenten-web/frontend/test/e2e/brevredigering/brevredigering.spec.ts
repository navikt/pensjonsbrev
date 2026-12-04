import fs from "node:fs";
import path from "node:path";

import { expect, test } from "@playwright/test";
import { formatISO } from "date-fns";

import { AUTOSAVE_TIMER } from "~/components/ManagedLetterEditor/autosave_timer";
import { type OppdaterBrevRequest } from "~/types/brev";
import { setupSakStubs } from "~test/e2e/support/helpers";

const fixturesDir = path.resolve("test/e2e/fixtures");
const brevResponseEtterLagring = JSON.parse(
  fs.readFileSync(path.join(fixturesDir, "brevResponseEtterLagring.json"), "utf-8"),
);
const brevResponse = JSON.parse(fs.readFileSync(path.join(fixturesDir, "brevResponse.json"), "utf-8"));
const brevResponseTestBrev = JSON.parse(fs.readFileSync(path.join(fixturesDir, "brevResponseTestBrev.json"), "utf-8"));
const modelSpecificationBrukertestBrevPensjon2025 = JSON.parse(
  fs.readFileSync(path.join(fixturesDir, "modelSpecificationBrukertestBrevPensjon2025.json"), "utf-8"),
);

test.describe("Brevredigering", () => {
  const hurtiglagreTidspunkt = formatISO(new Date());

  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevResponse.json", contentType: "application/json" }),
    );

    const brevEtterLagring = JSON.parse(JSON.stringify(brevResponseEtterLagring));
    brevEtterLagring.info.sistredigert = hurtiglagreTidspunkt;
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=*", async (route) => {
      if (route.request().method() === "PUT") {
        return route.fulfill({ json: brevEtterLagring });
      }
      return route.fallback();
    });

    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" }),
    );

    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevreservasjon.json", contentType: "application/json" }),
    );
  });

  test("Åpne brevredigering", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();
  });

  test("kan gå til brevbehandler når henting av brev feiler", async ({ page }) => {
    let requestCount = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) => {
      requestCount++;
      return route.fulfill({ status: 500 });
    });

    await page.goto("/saksnummer/123456/brev/1");

    await expect(page.getByText("En feil skjedde ved henting av brev")).toBeVisible({ timeout: 15_000 });
    expect(requestCount).toBe(4);
    await expect(page.getByRole("button", { name: "Gå til brevvelger" })).toBeVisible();
    await page.getByRole("button", { name: "Gå til brevbehandler" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?brevId=1/);
  });

  test("kan gå til brevvelger når henting av brev feiler", async ({ page }) => {
    let requestCount = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) => {
      requestCount++;
      return route.fulfill({ status: 500 });
    });

    await page.goto("/saksnummer/123456/brev/1");

    await expect(page.getByText("En feil skjedde ved henting av brev")).toBeVisible({ timeout: 15_000 });
    expect(requestCount).toBe(4);
    await page.getByRole("button", { name: "Gå til brevvelger" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevvelger\?brevId=1/);
  });

  test("Autolagrer etter redigering", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();

    await page.getByText("Dersom vi trenger flere opplysninger").click();
    await page.locator(":focus").pressSequentially(" hello!");

    await page.waitForResponse(
      (resp) => resp.url().includes("/brev/1/redigertBrev") && resp.request().method() === "PUT",
      { timeout: 20000 },
    );
    await expect(page.getByText("Lagret")).toBeVisible();
    await expect(page.getByText("hello!")).toBeVisible();
  });

  for (const saveStatus of [200, 500]) {
    test(`browser Back frigir reservasjonen etter at siste autolagring svarer ${saveStatus}`, async ({ page }) => {
      const saveGate = Promise.withResolvers<void>();
      const events: string[] = [];
      const reservasjon = JSON.parse(fs.readFileSync(path.join(fixturesDir, "brevreservasjon.json"), "utf-8"));
      reservasjon.reservertAv.id = "Z990297";
      await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", async (route) => {
        events.push("save-start");
        await saveGate.promise;
        await route.fulfill({
          status: saveStatus,
          json: { ...brevResponse, redigertBrev: route.request().postDataJSON() },
        });
        events.push("save-end");
      });
      await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) => {
        if (route.request().method() !== "DELETE") return route.fulfill({ json: reservasjon });
        events.push("release");
        return route.fulfill({ status: 204 });
      });
      await page.goto("/saksnummer/123456/brev/1");
      await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
      await page.evaluate(() => {
        const state = history.state;
        history.replaceState(state, "", "/saksnummer/123456/brevvelger");
        history.pushState(state, "", "/saksnummer/123456/brev/1");
      });
      await page.clock.install();
      await page.getByLabel("Underskrift").fill("Oppdatert signatur");
      await page.goBack();
      await expect(page).toHaveURL(/\/saksnummer\/123456\/brevvelger/);
      await expect.poll(() => events).toContain("save-start");
      expect(events).toEqual(["save-start"]);
      saveGate.resolve();
      await expect.poll(() => events).toEqual(["save-start", "save-end", "release"]);
      await page.clock.runFor(AUTOSAVE_TIMER + 100);
      expect(events).toEqual(["save-start", "save-end", "release"]);
    });
  }

  test("lagrer signatur og saksbehandlerValg ved fortsett klikk", async ({ page }) => {
    const brev = { ...brevResponse, info: { ...brevResponse.info, saksId: 123456 } };
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    const requests: OppdaterBrevRequest[] = [];

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && !url.search.includes("reserver"),
      async (route) => {
        if (route.request().method() !== "PUT") {
          return route.fallback();
        }
        const body: OppdaterBrevRequest = route.request().postDataJSON();
        requests.push(body);
        await route.fulfill({ json: { ...brev, ...body } });
      },
    );

    await page.goto("/saksnummer/123456/brev/1");

    // Change "Land" field
    await page.getByLabel("Land").fill("Mars");

    // Change "Underskrift" field
    await page.getByLabel("Underskrift").fill("Det nye saksbehandlernavnet");

    await page.getByText("Fortsett", { exact: true }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?brevId=1/);
    expect(requests).toHaveLength(2);
    expect(requests[1].saksbehandlerValg).toEqual({
      mottattSoeknad: "2024-07-24",
      ytelse: "alderspensjon",
      land: "Mars",
      svartidUker: "10",
      ettEllerIngenAvMangeAlternativer: "KAKENERLOEGN",
    });
    expect(requests[1].redigertBrev?.signatur.saksbehandlerNavn).toBe("Det nye saksbehandlernavnet");
  });

  test("Fortsett uten endringer og med utfylte tekstvalg frigir reservasjonen uten ekstra lagring", async ({
    page,
  }) => {
    const brev = { ...brevResponse, info: { ...brevResponse.info, saksId: 123456 } };
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    const frigiReservasjon: (string | null)[] = [];
    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.searchParams.has("frigiReservasjon"),
      async (route) => {
        if (route.request().method() !== "PUT") return route.fallback();
        frigiReservasjon.push(new URL(route.request().url()).searchParams.get("frigiReservasjon"));
        await route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } });
      },
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();

    await page.getByText("Fortsett", { exact: true }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?brevId=1/);
    expect(frigiReservasjon).toEqual(["true"]);
  });

  test("Blokkerer redigering om brev er reservert av noen andre", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");

    // Override reservasjon to return opptatt
    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevreservasjon_opptatt.json", contentType: "application/json" }),
    );

    await expect(page.getByText("Brevet er utilgjengelig for deg fordi Hugo Weaving har brevet åpent.")).toBeVisible();
  });

  test("Gjenoppta redigering", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");

    // Override reservasjon to return opptatt
    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevreservasjon_opptatt.json", contentType: "application/json" }),
    );

    await expect(page.getByText("Brevet er utilgjengelig for deg fordi Hugo Weaving har brevet åpent.")).toBeVisible();

    // Override routes for reopening
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevResponse_ny_hash.json", contentType: "application/json" }),
    );
    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevreservasjon_ny_hash.json", contentType: "application/json" }),
    );

    await page.getByText("Ja, åpne på nytt").click();
    await expect(page.getByText("Informasjon om saksbehandlingstiden vår med ny hash")).toBeVisible();
  });

  test("Åpne brev som er reservert av noen andre", async ({ page }) => {
    // Override the brev GET to return 423 BEFORE navigation
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({
        status: 423,
        path: "test/e2e/fixtures/brevreservasjon_opptatt.json",
        contentType: "application/json",
      }),
    );

    await page.goto("/saksnummer/123456/brev/1");

    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toHaveCount(0);
    await expect(page.getByText("Brevet redigeres av noen andre")).toBeVisible();
  });

  test("kan tilbakestille malen", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/brev/1/tilbakestill", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevResponse.json", contentType: "application/json" }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();

    await page.getByText("Dersom vi trenger flere opplysninger").click();
    await page.locator(":focus").pressSequentially(" hello!");

    await page.getByTestId("tilbakestill-mal-button").click();
    await expect(page.getByText("Vil du tilbakestille brevmalen?")).toBeVisible();
    await expect(page.getByText("Innholdet du har endret eller lagt til i brevet vil bli slettet.")).toBeVisible();
    await expect(page.getByText("Du kan ikke angre denne handlingen.")).toBeVisible();
    await page.getByText("Ja, tilbakestill malen").click();
    await expect(page.getByText("hello!")).toHaveCount(0);
  });

  test("beholder brevet etter å ville tilbakestille", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();

    await page.getByText("Dersom vi trenger flere opplysninger").click();
    await page.locator(":focus").pressSequentially(" hello!");

    await page.getByTestId("tilbakestill-mal-button").click();
    await page.getByText("Nei, behold brevet").click();
    await expect(page.getByText("hello!")).toBeVisible();
  });

  test("kan ikke redigere et arkivert brev", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ status: 409 }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Brevet er arkivert, og kan derfor ikke redigeres.")).toBeVisible();
    await page.getByText("Gå til brevbehandler").click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler$/);
  });

  test("kan toggle punktliste", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");

    await page.getByText("Du må melde").click();
    await page.getByTestId("bullet-list-button").click();
    await expect(page.locator("ul li span").last()).toContainText("Du må melde");

    await page.getByTestId("bullet-list-button").click();
    await expect(page.locator("ul li span").last()).not.toContainText("Du må melde");
  });

  for (const waitForAutosave of [false, true]) {
    test(`validerer ubesvarte DSL-radiovalg etter utfylt fritekst, autolagret=${waitForAutosave}`, async ({ page }) => {
      const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
      const valgType = "no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgIDSL";
      const oldValgType = spec.types[spec.letterModelTypeName].saksbehandlerValg.typeName;
      spec.types[spec.letterModelTypeName].saksbehandlerValg.typeName = valgType;
      spec.types[valgType] = spec.types[oldValgType];
      delete spec.types[oldValgType];
      for (const field of Object.values(spec.types[valgType])) {
        (field as { nullable: boolean }).nullable = true;
      }

      const brev = {
        ...structuredClone(brevResponseTestBrev),
        info: { ...brevResponseTestBrev.info, saksId: 123456 },
        saksbehandlerValg: {},
        propertyUsage: Object.keys(spec.types[valgType]).map((propertyName) => ({ typeName: valgType, propertyName })),
      };
      await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [brev.info] }));
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: brev }),
      );
      await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
        route.fulfill({ json: spec }),
      );
      await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", (route) =>
        route.fulfill({ json: { ...brev, redigertBrev: route.request().postDataJSON() } }),
      );
      const releases: string[] = [];
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) => {
        if (new URL(route.request().url()).searchParams.get("frigiReservasjon") === "true") {
          releases.push(route.request().url());
        }
        return route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } });
      });

      await page.goto("/saksnummer/123456/brev/1");
      await expect(page.getByRole("radiogroup", { name: "Utsikten fra kontoret" })).toBeVisible();
      await page.getByRole("button", { name: "Tilbake til brevvelger" }).click();
      await expect(page).toHaveURL(/\/brevvelger/);
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("radiogroup", { name: "Utsikten fra kontoret" })).toBeVisible();
      await page.clock.install();
      await page.getByText("dato", { exact: true }).click();
      await page.keyboard.type("3. desember");
      await page.getByText("ytelse", { exact: true }).click();
      await page.keyboard.type("alderspensjon");
      if (waitForAutosave) {
        await page.clock.runFor(AUTOSAVE_TIMER + 100);
        await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
      }

      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
      await expect(page.getByRole("dialog")).toBeVisible();
      await expect(page.getByRole("heading", { name: "Du må velge tekst" })).toBeVisible();
      await page.getByRole("button", { name: "Bli her", exact: true }).click();
      await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1$/);
      expect(releases).toEqual([]);
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
      expect(releases).toEqual([]);

      if (!waitForAutosave) {
        let statusRequests = 0;
        await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", (route) => {
          statusRequests += 1;
          return route.fulfill({ json: { ...brev.info, status: { type: "Klar" } } });
        });
        await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", (route) =>
          route.fulfill({ json: brev }),
        );
        await page.getByRole("button", { name: "Fortsett til brevbehandler", exact: true }).click();
        await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?brevId=1/);
        expect(releases).toHaveLength(1);
        const klar = page.getByRole("checkbox", { name: "Brevet er klart for sending" });
        await klar.click();
        await expect(klar).not.toBeChecked();
        await expect(page.getByText("Du må svare på alle tekstvalg før brevet kan gjøres klart.")).toBeVisible();
        expect(statusRequests).toBe(0);
        await expect(page.getByRole("button", { name: /^Send .*brev/ })).toHaveCount(0);
        return;
      }

      await page.getByRole("button", { name: "Bli her", exact: true }).click();
      await page.getByRole("radio", { name: "Mot parkeringsplassen", exact: true }).check();
      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(1);
      await page.getByRole("radio", { name: "Rullekake", exact: true }).check();
      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(0);
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?brevId=1/);
      expect(releases).toHaveLength(1);
    });
  }

  test("viser ikke feil før Fortsett selv om tekstvalg lagres", async ({ page }) => {
    const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
    spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].utsiktenFraKontoret.nullable = true;
    const brev = {
      ...structuredClone(brevResponseTestBrev),
      info: { ...brevResponseTestBrev.info, saksId: 123456 },
      saksbehandlerValg: {},
    };
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
      route.fulfill({ json: spec }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) =>
      route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByRole("heading", { name: "Tekststyring" })).toBeVisible();
    await expect(page.getByRole("tab", { name: /Tekstvalg|Overstyring/ })).toHaveCount(0);
    const save = page.waitForResponse(
      (response) =>
        response.url().includes("/sak/123456/brev/1?frigiReservasjon=false") &&
        response.request().postDataJSON().saksbehandlerValg?.utsiktenFraKontoret === "MOT_PARKERINGSPLASSEN",
    );
    await page.getByRole("radio", { name: "Mot parkeringsplassen", exact: true }).check();
    await save;
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(0);
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(0);

    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.getByRole("button", { name: "Bli her", exact: true }).click();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toBeVisible();
  });

  test("validerer bare redigerte skalarfelt og lagrer ikke ugyldige valg", async ({ page }) => {
    const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
    const fields = spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`];
    fields.utsiktenFraKontoret.nullable = true;
    fields.antall = { type: "scalar", kind: "NUMBER", nullable: true, displayText: "Antall" };
    fields.desimaltall = { type: "scalar", kind: "DOUBLE", nullable: true, displayText: "Desimaltall" };
    fields.annetAntall = { type: "scalar", kind: "NUMBER", nullable: false, displayText: "Et annet antall" };
    const brev = {
      ...structuredClone(brevResponseTestBrev),
      info: { ...brevResponseTestBrev.info, saksId: 123456 },
      saksbehandlerValg: {},
    };
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
      route.fulfill({ json: spec }),
    );
    const saves: unknown[] = [];
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) => {
      const request = route.request().postDataJSON();
      saves.push(request);
      return route.fulfill({ json: { ...brev, ...request } });
    });

    await page.goto("/saksnummer/123456/brev/1");
    const positions = await Promise.all(
      [
        page.getByRole("radiogroup", { name: "Utsikten fra kontoret" }),
        page.getByRole("radiogroup", { name: "Den beste kaken er" }),
        page.getByRole("textbox", { name: "Et annet antall", exact: true }),
        page.getByRole("checkbox", { name: "Kaffemaskinens tilgjengelighet" }),
        page.getByRole("textbox", { name: "Antall", exact: true }),
      ].map((field) => field.boundingBox()),
    );
    expect(positions.every((position) => position !== null)).toBe(true);
    expect(positions.map((position) => position?.y)).toEqual(
      [...positions].map((position) => position?.y).sort((a, b) => (a ?? 0) - (b ?? 0)),
    );
    await page.clock.install();
    await page.getByRole("radio", { name: "Mot parkeringsplassen", exact: true }).check();
    await page.clock.runFor(5000);
    expect(saves).toHaveLength(0);
    await expect(page.getByText("Må oppgis")).toHaveCount(0);
    await page.getByRole("textbox", { name: "Antall", exact: true }).fill("abc");
    await expect(page.getByText("Må være et tall")).toBeVisible();
    await page.getByRole("textbox", { name: "Desimaltall" }).fill("abc");
    await expect(page.getByText("Må være et tall")).toHaveCount(2);
    await expect(page.getByText("Må oppgis")).toHaveCount(0);
    await page.clock.runFor(5000);
    expect(saves).toHaveLength(0);
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page.getByText("Må være et tall")).toHaveCount(2);
    await expect(page.getByText("Må oppgis")).toHaveCount(1);
    await expect(page.getByRole("dialog")).toHaveCount(0);
    expect(saves).toHaveLength(0);
  });

  test("validerer redigert dato umiddelbart uten å lagre en ugyldig dato", async ({ page }) => {
    const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
    const fields = spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`];
    fields.utsiktenFraKontoret.nullable = true;
    fields.dato = { type: "scalar", kind: "DATE", nullable: true, displayText: "En dato" };
    fields.annenDato = { type: "scalar", kind: "DATE", nullable: false, displayText: "En annen dato" };
    const brev = {
      ...structuredClone(brevResponseTestBrev),
      info: { ...brevResponseTestBrev.info, saksId: 123456 },
      saksbehandlerValg: { annenDato: "2025-01-01" },
    };
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
      route.fulfill({ json: spec }),
    );
    const saves: unknown[] = [];
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) => {
      const request = route.request().postDataJSON();
      saves.push(request);
      return route.fulfill({ json: { ...brev, ...request } });
    });

    await page.goto("/saksnummer/123456/brev/1");
    await page.clock.install();
    await page.getByRole("textbox", { name: "En dato", exact: true }).fill("31.02.2025");
    await expect(page.getByText("Skriv inn en gyldig dato")).toBeVisible();
    await page.getByRole("radio", { name: "Mot parkeringsplassen", exact: true }).check();
    await page.clock.runFor(5000);
    expect(saves).toHaveLength(0);
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(0);
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page.getByText("Skriv inn en gyldig dato")).toBeVisible();
    await expect(page.getByRole("dialog")).toHaveCount(0);
    const save = page.waitForResponse(
      (response) =>
        response.url().includes("/sak/123456/brev/1?frigiReservasjon=false") &&
        response.request().postDataJSON().saksbehandlerValg?.dato === "2025-09-15",
    );
    await page.getByRole("textbox", { name: "En dato", exact: true }).fill("15.09.2025");
    await expect(page.getByText("Skriv inn en gyldig dato")).toHaveCount(0);
    await page.clock.runFor(5000);
    await save;
  });

  for (const errorsIn of ["begge", "Tekstvalg", "Overstyring"]) {
    test(`viser feil i Tekststyring med ubesvarte valg i ${errorsIn}`, async ({ page }) => {
      const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
      spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].utsiktenFraKontoret.nullable = true;
      const brev = {
        ...structuredClone(brevResponseTestBrev),
        info: { ...brevResponseTestBrev.info, saksId: 123456 },
        saksbehandlerValg: {
          ...(errorsIn === "Overstyring" ? { utsiktenFraKontoret: "MOT_PARKERINGSPLASSEN" } : {}),
          ...(errorsIn === "Tekstvalg" ? { denBesteKaken: "RULLEKAKE" } : {}),
        },
      };
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: brev }),
      );
      await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
        route.fulfill({ json: spec }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) =>
        route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } }),
      );

      await page.goto("/saksnummer/123456/brev/1");
      await expect(page.getByRole("heading", { name: "Tekststyring" })).toBeVisible();
      await expect(page.getByRole("radiogroup", { name: "Utsikten fra kontoret" })).toBeVisible();
      await expect(page.getByRole("radiogroup", { name: "Den beste kaken er" })).toBeVisible();
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("dialog")).toBeVisible();
      await page.getByRole("button", { name: "Bli her", exact: true }).click();
      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(errorsIn === "begge" ? 2 : 1);
      if (errorsIn === "begge") {
        await page.getByRole("button", { name: "Fortsett", exact: true }).click();
        await expect(page.getByRole("dialog")).toBeVisible();
        await page.getByRole("button", { name: "Bli her", exact: true }).click();
      }
    });
  }

  test("viser og fjerner feil for enkeltvalg og grupperte valg", async ({ page }) => {
    const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
    const fields = spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`];
    fields.utsiktenFraKontoret.nullable = true;
    fields.annetTekstvalg = { ...fields.utsiktenFraKontoret, displayText: "Et annet tekstvalg" };
    fields.gruppe = { type: "object", nullable: false, typeName: "TestGruppe" };
    spec.types.TestGruppe = {
      valg1: { ...fields.denBesteKaken, nullable: true, displayText: "Første valg i gruppe" },
      valg2: { ...fields.denBesteKaken, displayText: "Andre valg i gruppe" },
      nested: { type: "object", nullable: true, typeName: "TestDypGruppe", displayText: "Flere valg" },
    };
    spec.types.TestDypGruppe = { valg: { ...fields.denBesteKaken, nullable: true, displayText: "Dypere valg" } };
    const brev = {
      ...structuredClone(brevResponseTestBrev),
      info: { ...brevResponseTestBrev.info, saksId: 123456 },
      saksbehandlerValg: {},
    };
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg", (route) =>
      route.fulfill({ json: [{ vedleggId: "vedlegg-1", tittel: "Et vedlegg" }] }),
    );
    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
      route.fulfill({ json: spec }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) =>
      route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    const brevTab = page.getByRole("tab", { name: "Brev", exact: true });
    await expect(brevTab.locator('[data-color="danger"]')).toHaveCount(0);
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.getByRole("button", { name: "Bli her", exact: true }).click();
    await expect(brevTab.locator('[data-color="danger"]')).toHaveCount(0);
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(5);

    await page.getByRole("radiogroup", { name: "Utsikten fra kontoret" }).getByRole("radio").first().check();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(4);
    await page.getByRole("radiogroup", { name: "Et annet tekstvalg" }).getByRole("radio").first().check();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(3);
    await page.getByRole("radiogroup", { name: "Første valg i gruppe" }).getByRole("radio").first().check();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
    await expect(page.getByRole("radiogroup", { name: "Dypere valg" })).toHaveCount(0);
    await page.getByRole("checkbox", { name: "Flere valg" }).check();
    await expect(page.getByRole("radiogroup", { name: "Dypere valg" })).toBeVisible();
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.getByRole("button", { name: "Bli her", exact: true }).click();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(3);
    await page.getByRole("radiogroup", { name: "Dypere valg" }).getByRole("radio").first().check();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
  });

  for (const startTab of ["Tekstvalg", "Overstyring"] as const) {
    test(`beholder Tekststyring ved lagring av ${startTab} og varsler om gjenstående feil`, async ({ page }) => {
      const spec = structuredClone(modelSpecificationBrukertestBrevPensjon2025);
      spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].utsiktenFraKontoret.nullable = true;
      const brev = {
        ...structuredClone(brevResponseTestBrev),
        info: { ...brevResponseTestBrev.info, saksId: 123456 },
        saksbehandlerValg: {},
      };
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: brev }),
      );
      await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
        route.fulfill({ json: spec }),
      );
      let releaseSave = () => {};
      const saveBlocked = new Promise<void>((resolve) => {
        releaseSave = resolve;
      });
      const selectedField = startTab === "Tekstvalg" ? "utsiktenFraKontoret" : "denBesteKaken";
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", async (route) => {
        const request = route.request().postDataJSON();
        if (request.saksbehandlerValg?.[selectedField]) await saveBlocked;
        await route.fulfill({ json: { ...brev, ...request } });
      });

      await page.goto("/saksnummer/123456/brev/1");
      const heading = page.getByRole("heading", { name: "Tekststyring" });
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("dialog")).toBeVisible();
      await page.getByRole("button", { name: "Bli her", exact: true }).click();
      await expect(heading).toBeVisible();

      const isChoiceSave = (request: import("@playwright/test").Request) =>
        request.url().includes("/sak/123456/brev/1?frigiReservasjon=false") &&
        !!request.postDataJSON().saksbehandlerValg?.[selectedField];
      const saveRequest = page.waitForRequest(isChoiceSave);
      const saveResponse = page.waitForResponse((response) => isChoiceSave(response.request()));
      await page
        .getByRole("radio", { name: startTab === "Tekstvalg" ? "Mot parkeringsplassen" : "Rullekake", exact: true })
        .check();
      try {
        await saveRequest;
        await expect(heading).toBeVisible();
        await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(1);
      } finally {
        releaseSave();
      }
      await saveResponse;
      await expect(heading).toBeVisible();

      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("dialog")).toBeVisible();
      await page.getByRole("button", { name: "Bli her", exact: true }).click();
      await expect(heading).toBeVisible();
      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(1);
    });
  }

  for (const startTab of ["Brev", "Vedlegg", "Gjenåpnet brev"]) {
    test(`validerer ubesvarte radiovalg fra ${startTab}`, async ({ page }) => {
      const brev = {
        ...brevResponseTestBrev,
        info: { ...brevResponseTestBrev.info, saksId: 123456 },
        saksbehandlerValg: {},
      };
      await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [brev.info] }));
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: brev }),
      );
      await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
        route.fulfill({ json: modelSpecificationBrukertestBrevPensjon2025 }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg", (route) =>
        route.fulfill({ json: [{ vedleggId: "vedlegg-1", tittel: "Et vedlegg" }] }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg/vedlegg-1", (route) =>
        route.fulfill({ json: brev.redigertBrev }),
      );
      const saves: string[] = [];
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) => {
        saves.push(route.request().url());
        return route.fulfill({ json: brev });
      });

      await page.goto(`/saksnummer/123456/brev/1${startTab === "Vedlegg" ? "?vedlegg=vedlegg-1" : ""}`);
      await expect(page.getByRole("tab", { name: "Brev", exact: true })).toBeVisible();
      await expect(page.getByRole("tab", { name: /Tekstvalg|Overstyring/ })).toHaveCount(0);
      if (startTab === "Vedlegg") {
        await expect(page.getByRole("tab", { name: "Vedlegg", exact: true })).toHaveAttribute("aria-selected", "true");
      } else if (startTab === "Gjenåpnet brev") {
        await page.getByRole("button", { name: "Tilbake til brevvelger" }).click();
        await expect(page).toHaveURL(/\/brevvelger/);
        await page.getByRole("button", { name: "Fortsett", exact: true }).click();
        await expect(page.getByRole("heading", { name: "Tekststyring" })).toBeVisible();
      }

      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
      await expect(page.getByRole("dialog")).toBeVisible();
      await page.getByRole("button", { name: "Bli her", exact: true }).click();
      await expect(page.getByRole("tab", { name: "Brev", exact: true })).toHaveAttribute("aria-selected", "true");
      await expect(page.getByRole("radiogroup", { name: "Utsikten fra kontoret" })).toBeVisible();
      await expect(page.getByRole("radiogroup", { name: "Den beste kaken er" })).toBeVisible();
      await expect(page.getByRole("checkbox", { name: "Kaffemaskinens tilgjengelighet" })).toBeVisible();
      expect(saves.every((url) => url.includes("frigiReservasjon=false"))).toBe(true);
    });
  }

  test("viser feltfeil og lar brukeren fortsette etter advarsel om tomme non-nullable enum felt", async ({ page }) => {
    // Load and modify the model specification
    const spec = JSON.parse(JSON.stringify(modelSpecificationBrukertestBrevPensjon2025));
    spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].utsiktenFraKontoret.nullable = false;
    spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].denBesteKaken.nullable = false;

    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
      route.fulfill({ json: spec }),
    );

    // Load and modify the brev response
    const brev = JSON.parse(JSON.stringify(brevResponseTestBrev));
    brev.info.saksId = 123456;
    brev.saksbehandlerValg = {};

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [brev.info] }));
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) =>
      route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", (route) =>
      route.fulfill({ json: brev }),
    );

    await page.goto("/saksnummer/123456/brev/1");

    // Check first radio group
    const radioGroup1Option1 = page.getByText("Utsikten fra kontoret").locator("..").locator('[type="radio"]').first();
    await expect(radioGroup1Option1).not.toBeChecked();
    await radioGroup1Option1.click();
    await expect(radioGroup1Option1).toBeChecked();

    // Check second radio group
    const radioGroup2Option1 = page.getByText("Den beste kaken er").locator("..").locator('[type="radio"]').first();
    await expect(radioGroup2Option1).not.toBeChecked();

    // Click Fortsett - the warning permits navigation, but the field still shows its error.
    await page.getByText("Fortsett", { exact: true }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1$/);
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(1);
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.getByRole("button", { name: "Bli her", exact: true }).click();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toBeVisible();
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await page.getByRole("button", { name: "Fortsett til brevbehandler" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?brevId=1/);
    await page.getByRole("checkbox", { name: "Brevet er klart for sending" }).click();
    await expect(page.getByText("Du må svare på alle tekstvalg før brevet kan gjøres klart.")).toBeVisible();
  });

  test("viser feltfeil og lar brukeren fortsette etter advarsel om tomme nullable enum felt", async ({ page }) => {
    // Load and modify the model specification
    const spec = JSON.parse(JSON.stringify(modelSpecificationBrukertestBrevPensjon2025));
    spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].utsiktenFraKontoret.nullable = true;
    spec.types[`${spec.letterModelTypeName}.SaksbehandlerValg`].denBesteKaken.nullable = true;

    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) =>
      route.fulfill({ json: spec }),
    );

    // Load and modify the brev response
    const brev = JSON.parse(JSON.stringify(brevResponseTestBrev));
    brev.info.saksId = 123456;
    brev.saksbehandlerValg = {};

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=*", (route) =>
      route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Overstyring")).toHaveCount(0);

    // Check all radios are unchecked
    const radios1 = page.getByText("Utsikten fra kontoret").locator("..").locator('[type="radio"]');
    const count1 = await radios1.count();
    for (let i = 0; i < count1; i++) {
      await expect(radios1.nth(i)).not.toBeChecked();
    }
    const radios2 = page.getByText("Den beste kaken er").locator("..").locator('[type="radio"]');
    const count2 = await radios2.count();
    for (let i = 0; i < count2; i++) {
      await expect(radios2.nth(i)).not.toBeChecked();
    }

    await page.getByText("Fortsett", { exact: true }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1$/);
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.getByRole("button", { name: "Bli her", exact: true }).click();
    await expect(page.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(2);
  });
});
