import { readFileSync } from "node:fs";

import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";

import { type BrevInfo, Distribusjonstype } from "~/types/brev";
import { setupSakStubs } from "~test/e2e/support/helpers";
import { lagPdfBase64 } from "~test/e2e/support/pdf";
import { brevInfo } from "~test/support/brevFixtures";

test.describe("Brevbehandler", () => {
  const kladdBrev = brevInfo({
    id: 1,
    opprettetAv: { id: "Z990297", navn: "Ola Nordmann" },
    opprettet: "2021-09-01T12:00:00",
    sistredigertAv: { id: "Z990297", navn: "Ola Nordmann" },
    sistredigert: "2021-09-01T12:00:00",
    brevkode: "INFORMASJON_OM_SAKSBEHANDLINGSTID",
    brevtittel: "Informasjon om saksbehandlingstid",
    status: { type: "Kladd" },
    distribusjonstype: Distribusjonstype.SENTRALPRINT,
  });

  const klarBrev: BrevInfo = { ...kladdBrev, status: { type: "Klar" } };

  const brevSomSendesSomLokalPrint = {
    ...klarBrev,
    brevkode: "BREV_SOM_SENDES_SOM_LOKALPRINT",
    brevtittel: "Brev som sendes som lokalprint",
    id: 2,
    distribusjonstype: "LOKALPRINT",
    status: { type: "Klar" },
  };

  const openBrevCard = async (page: Page, title: string) => {
    const card = page.locator(`[aria-label="${title}"]`).first();
    await expect(card).toBeVisible();
    await card.getByRole("button").click();
  };

  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);
  });

  test("kan ikke lukke sendemodalen mens tekstvalg kontrolleres eller brev sendes", async ({ page }) => {
    const specification = JSON.parse(
      readFileSync("test/e2e/fixtures/modelSpecificationBrukertestBrevPensjon2025.json", "utf-8"),
    );
    const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
    const kontroll = Promise.withResolvers<void>();
    const sending = Promise.withResolvers<void>();
    let sendRequests = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [klarBrev] }));
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
      route.fulfill({ json: specification }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", async (route) => {
      await kontroll.promise;
      return route.fulfill({
        json: {
          info: klarBrev,
          saksbehandlerValg: { denBesteKaken: "RULLEKAKE" },
          propertyUsage: [{ typeName: valgType, propertyName: "denBesteKaken" }],
        },
      });
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", async (route) => {
      sendRequests++;
      await sending.promise;
      return route.fulfill({ json: { journalpostId: 80912, error: null } });
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await page.getByRole("button", { name: "Send 1 ferdigstilt brev" }).click();
    const dialog = page.getByRole("dialog");
    const valg = dialog.getByRole("checkbox", { name: klarBrev.brevtittel });
    await expect(valg).toBeEnabled();
    await expect(valg).toBeChecked();
    await expect(dialog.getByRole("img", { name: "Lukk" })).toBeVisible();
    const kontrollRequest = page.waitForRequest("**/sak/123456/brev/1?reserver=false");
    await dialog.getByRole("button", { name: "Ja, send valgte brev" }).click();
    await kontrollRequest;
    await expect(valg).toBeDisabled();
    await expect(valg).toBeChecked();
    await expect(dialog.getByRole("button", { name: "Avbryt" })).toBeDisabled();
    await expect(dialog.getByRole("img", { name: "Lukk" })).toHaveCount(0);
    await page.keyboard.press("Escape");
    await expect(dialog).toBeVisible();
    expect(sendRequests).toBe(0);

    const sendRequest = page.waitForRequest("**/sak/123456/brev/1/pdf/send");
    kontroll.resolve();
    await sendRequest;
    await expect(valg).toBeDisabled();
    await expect(valg).toBeChecked();
    await expect(dialog.getByRole("button", { name: "Avbryt" })).toBeDisabled();
    await page.keyboard.press("Escape");
    await expect(dialog).toBeVisible();
    sending.resolve();
    await expect(page).toHaveURL(/\/kvittering$/);
    expect(sendRequests).toBe(1);
  });

  test("hindrer sending av klarmarkert brev med ubesvarte tekstvalg", async ({ page }) => {
    const specification = JSON.parse(
      readFileSync("test/e2e/fixtures/modelSpecificationBrukertestBrevPensjon2025.json", "utf-8"),
    );
    const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
    specification.types[valgType].utsiktenFraKontoret.nullable = true;
    let valg: Record<string, string> = { denBesteKaken: "RULLEKAKE" };
    let sendRequests = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [klarBrev] }));
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
      route.fulfill({ json: specification }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", (route) =>
      route.fulfill({
        json: {
          info: klarBrev,
          saksbehandlerValg: valg,
          propertyUsage: [
            { typeName: valgType, propertyName: "utsiktenFraKontoret" },
            { typeName: valgType, propertyName: "denBesteKaken" },
          ],
        },
      }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      sendRequests += 1;
      return route.fulfill({ json: { journalpostId: 80912, error: null } });
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await page.getByRole("button", { name: "Send 1 ferdigstilt brev" }).click();
    await page.getByRole("button", { name: "Ja, send valgte brev" }).click();
    await expect(page.getByText("Du må svare på alle tekstvalg før brevene kan sendes.")).toBeVisible();
    await expect(page.getByRole("dialog").getByRole("button", { name: "Avbryt" })).toBeEnabled();
    await expect(page.getByRole("dialog").getByRole("checkbox", { name: klarBrev.brevtittel })).toBeEnabled();
    await expect(page.getByRole("dialog").getByRole("img", { name: "Lukk" })).toBeVisible();
    expect(sendRequests).toBe(0);

    valg = { ...valg, utsiktenFraKontoret: "MOT_PARKERINGSPLASSEN" };
    await page.getByRole("button", { name: "Ja, send valgte brev" }).click();
    await expect(page).toHaveURL(/\/kvittering$/);
    expect(sendRequests).toBe(1);
  });

  test("avbryter sending når brevutvalget endres ved oppdatering under kontroll", async ({ page }) => {
    const specification = JSON.parse(
      readFileSync("test/e2e/fixtures/modelSpecificationBrukertestBrevPensjon2025.json", "utf-8"),
    );
    const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
    const kontroll = Promise.withResolvers<void>();
    let brevListe = [klarBrev];
    let sendRequests = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: brevListe }));
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
      route.fulfill({ json: specification }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", async (route) => {
      await kontroll.promise;
      return route.fulfill({
        json: {
          info: klarBrev,
          saksbehandlerValg: { denBesteKaken: "RULLEKAKE" },
          propertyUsage: [{ typeName: valgType, propertyName: "denBesteKaken" }],
        },
      });
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/*/pdf/send", (route) => {
      sendRequests++;
      return route.fulfill({ json: { journalpostId: 80912, error: null } });
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await page.getByRole("button", { name: "Send 1 ferdigstilt brev" }).click();
    const dialog = page.getByRole("dialog");
    const kontrollRequest = page.waitForRequest("**/sak/123456/brev/1?reserver=false");
    await dialog.getByRole("button", { name: "Ja, send valgte brev" }).click();
    await kontrollRequest;

    brevListe = [klarBrev, { ...klarBrev, id: 2, brevtittel: "Nytt brev" }];
    const oppdatertListe = page.waitForResponse("**/bff/skribenten-backend/sak/123456/brev");
    await page.evaluate(() => {
      Object.defineProperty(document, "visibilityState", { configurable: true, value: "hidden" });
      globalThis.dispatchEvent(new Event("visibilitychange"));
      Object.defineProperty(document, "visibilityState", { configurable: true, value: "visible" });
      globalThis.dispatchEvent(new Event("visibilitychange"));
      delete (document as { visibilityState?: string }).visibilityState;
    });
    await oppdatertListe;
    await expect(dialog.getByRole("checkbox", { name: "Nytt brev" })).toBeChecked();
    await expect(dialog.getByRole("checkbox", { name: "Nytt brev" })).toBeDisabled();
    kontroll.resolve();

    await expect(
      dialog.getByText("Brevutvalget ble endret. Kontroller hvilke brev du vil sende og prøv igjen."),
    ).toBeVisible();
    await expect(dialog.getByRole("checkbox", { name: "Nytt brev" })).toBeEnabled();
    expect(sendRequests).toBe(0);
  });

  test("sender arkivert brev på nytt, men kontrollerer andre valgte brev", async ({ page }) => {
    const specification = JSON.parse(
      readFileSync("test/e2e/fixtures/modelSpecificationBrukertestBrevPensjon2025.json", "utf-8"),
    );
    const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
    const arkivertBrev = {
      ...klarBrev,
      brevkode: "ARKIVERT_BREV",
      brevtittel: "Arkivert brev",
      status: { type: "Arkivert" as const },
      journalpostId: 123456,
    };
    const nyttBrev = { ...klarBrev, id: 2, brevtittel: "Nytt brev" };
    let valg: Record<string, string> = {};
    let arkivertKontroller = 0;
    const sendteBrev: number[] = [];
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) =>
      route.fulfill({ json: [arkivertBrev, nyttBrev] }),
    );
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) => {
      if (route.request().url().includes("ARKIVERT_BREV")) {
        arkivertKontroller++;
        return route.fulfill({ status: 500 });
      }
      return route.fulfill({ json: specification });
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/2?reserver=false", (route) =>
      route.fulfill({
        json: {
          info: nyttBrev,
          saksbehandlerValg: valg,
          propertyUsage: [{ typeName: valgType, propertyName: "denBesteKaken" }],
        },
      }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/*/pdf/send", (route) => {
      const id = Number(
        route
          .request()
          .url()
          .match(/brev\/(\d+)\/pdf\/send/)?.[1],
      );
      sendteBrev.push(id);
      return route.fulfill({ json: { journalpostId: 80910 + id, error: null } });
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await page.getByRole("button", { name: "Send 2 ferdigstilte brev" }).click();
    await page.getByRole("button", { name: "Ja, send valgte brev" }).click();
    await expect(page.getByText("Du må svare på alle tekstvalg før brevene kan sendes.")).toBeVisible();
    expect(sendteBrev).toEqual([]);
    expect(arkivertKontroller).toBe(0);

    valg = { denBesteKaken: "RULLEKAKE" };
    await page.getByRole("button", { name: "Ja, send valgte brev" }).click();
    await expect(page).toHaveURL(/\/kvittering$/);
    expect(sendteBrev.sort()).toEqual([1, 2]);
    expect(arkivertKontroller).toBe(0);
  });

  for (const action of ["klarmarkering", "sending"] as const) {
    test(`hindrer ${action} ved ubesvarte nøstede tekstvalg`, async ({ page }) => {
      const specification = JSON.parse(
        readFileSync("test/e2e/fixtures/modelSpecificationBrukertestBrevPensjon2025.json", "utf-8"),
      );
      const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
      const enumSpec = specification.types[valgType].denBesteKaken;
      specification.types[valgType] = { gruppe: { type: "object", nullable: true, typeName: "Gruppe" } };
      specification.types.Gruppe = { indre: { type: "object", nullable: true, typeName: "Indre" } };
      specification.types.Indre = { valg: { ...enumSpec, nullable: true } };
      const brev = action === "klarmarkering" ? kladdBrev : klarBrev;
      let valg = { gruppe: { indre: {} as Record<string, string> } };
      let requests = 0;
      await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [brev] }));
      await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
        route.fulfill({ json: specification }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", (route) =>
        route.fulfill({
          json: {
            info: brev,
            saksbehandlerValg: valg,
            propertyUsage: [{ typeName: valgType, propertyName: "gruppe" }],
          },
        }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", (route) => {
        requests++;
        return route.fulfill({ json: klarBrev });
      });
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
        requests++;
        return route.fulfill({ json: { journalpostId: 80912, error: null } });
      });

      await page.goto("/saksnummer/123456/brevbehandler");
      if (action === "klarmarkering") {
        await openBrevCard(page, brev.brevtittel);
        await page.getByRole("checkbox", { name: "Brevet er klart for sending" }).click();
        await expect(page.getByText("Du må svare på alle tekstvalg før brevet kan gjøres klart.")).toBeVisible();
      } else {
        await page.getByRole("button", { name: "Send 1 ferdigstilt brev" }).click();
        await page.getByRole("button", { name: "Ja, send valgte brev" }).click();
        await expect(page.getByText("Du må svare på alle tekstvalg før brevene kan sendes.")).toBeVisible();
      }
      expect(requests).toBe(0);

      valg = { gruppe: { indre: { valg: "RULLEKAKE" } } };
      if (action === "klarmarkering") {
        await page.getByRole("checkbox", { name: "Brevet er klart for sending" }).click();
        await expect(page.getByRole("checkbox", { name: "Brevet er klart for sending" })).toBeChecked();
      } else {
        await page.getByRole("button", { name: "Ja, send valgte brev" }).click();
        await expect(page).toHaveURL(/\/kvittering$/);
      }
      expect(requests).toBe(1);
    });
  }

  test("bruker relevante tekstvalg når brev gjøres klart", async ({ page }) => {
    const specification = JSON.parse(
      readFileSync("test/e2e/fixtures/modelSpecificationBrukertestBrevPensjon2025.json", "utf-8"),
    );
    const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
    let statusRequests = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [kladdBrev] }));
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
      route.fulfill({ json: specification }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=false", (route) =>
      route.fulfill({
        json: {
          info: kladdBrev,
          saksbehandlerValg: { denBesteKaken: "RULLEKAKE" },
          propertyUsage: [{ typeName: valgType, propertyName: "denBesteKaken" }],
        },
      }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", (route) => {
      statusRequests += 1;
      return route.fulfill({ json: klarBrev });
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await openBrevCard(page, kladdBrev.brevtittel);
    await page.getByRole("checkbox", { name: "Brevet er klart for sending" }).click();
    await expect(page.getByRole("checkbox", { name: "Brevet er klart for sending" })).toBeChecked();
    expect(statusRequests).toBe(1);
  });

  test("hindrer klarmarkering når tekstvalg ikke kan kontrolleres", async ({ page }) => {
    let statusRequests = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: [kladdBrev] }));
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
      route.fulfill({ status: 500 }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", (route) => {
      statusRequests += 1;
      return route.fulfill({ json: klarBrev });
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await openBrevCard(page, kladdBrev.brevtittel);
    await page.getByRole("checkbox", { name: "Brevet er klart for sending" }).click();
    await expect(page.getByText("Kunne ikke kontrollere tekstvalgene. Prøv igjen.")).toBeVisible({ timeout: 15_000 });
    expect(statusRequests).toBe(0);
  });

  test("saken inneholder ingen brev", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [] });
      }
      return route.fallback();
    });
    await page.goto("/saksnummer/123456/brevbehandler");
    await expect(page.getByText("Fant ingen brev som er under behandling")).toBeVisible();
  });

  test("gammel brevlenke åpner riktig kort, og kortbytte legger ikke til historikk", async ({ page }) => {
    const annetBrev = { ...klarBrev, id: 2, brevtittel: "Et annet brev" };
    await page.route("**/sak/123456/brev", (route) => route.fulfill({ json: [kladdBrev, annetBrev] }));
    await page.route("**/sak/123456/brev/*/pdf", (route) => {
      const id = new URL(route.request().url()).pathname.split("/").at(-2);
      return route.fulfill({ json: { pdf: lagPdfBase64([`Dokument ${id}`]), rendretBrevErEndret: false } });
    });
    const base = "/saksnummer/123456/brevbehandler";
    await page.goto("/personvern");
    await page.goto(`${base}?brevId=1&enhetsId=4815#oversikt`);
    await expect(page).toHaveURL(/\/brevbehandler\/brev\/1\?enhetsId=%224815%22#oversikt$/);
    const kortknapp = (tittel: string) =>
      page.getByRole("region", { name: tittel }).getByRole("button", { name: "Vis mer" });
    const førsteKort = kortknapp(kladdBrev.brevtittel);
    const andreKort = kortknapp(annetBrev.brevtittel);
    await expect(førsteKort).toHaveAttribute("aria-expanded", "true");
    await expect(page.getByText("Dokument 1", { exact: true })).toBeVisible();

    await andreKort.click();
    await expect(page).toHaveURL(/\/brevbehandler\/brev\/2\?enhetsId=%224815%22$/);
    await expect(førsteKort).toHaveAttribute("aria-expanded", "false");
    await expect(andreKort).toHaveAttribute("aria-expanded", "true");
    await expect(page.getByText("Dokument 2", { exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: /Send 1 brev/ })).toBeVisible();
    await page.reload();
    await expect(andreKort).toHaveAttribute("aria-expanded", "true");
    await andreKort.click();
    await expect(page).toHaveURL(/\/brevbehandler\?enhetsId=%224815%22$/);
    await expect(andreKort).toHaveAttribute("aria-expanded", "false");
    await expect(page.getByRole("button", { name: "Send 1 ferdigstilt brev" })).toBeVisible();
    await expect(page.locator(".pdf-page")).toHaveCount(0);

    await page.goBack();
    await expect(page).toHaveURL("/personvern");
  });

  test("kan velge å legge ved førsteside", async ({ page }) => {
    const brevMedFoersteside = { ...kladdBrev, leggVedFoersteside: true };

    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [kladdBrev] });
      }
      return route.fallback();
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/foersteside", async (route) => {
      if (route.request().method() === "PUT") {
        expect(route.request().postDataJSON()).toEqual({ leggVedFoersteside: true });
        return route.fulfill({ json: brevMedFoersteside });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    const initialPdf = page.waitForResponse(
      (response) =>
        response.url().endsWith("/bff/skribenten-backend/sak/123456/brev/1/pdf") &&
        response.request().method() === "GET",
    );
    await openBrevCard(page, kladdBrev.brevtittel);
    await initialPdf;
    const pdfRefresh = page.waitForResponse(
      (response) =>
        response.url().endsWith("/bff/skribenten-backend/sak/123456/brev/1/pdf") &&
        response.request().method() === "GET",
    );
    await page.getByText("Førsteside").click();

    await pdfRefresh;
    await expect(page.getByRole("checkbox", { name: "Førsteside" })).toBeChecked();
  });

  test("viser ny pdf med færre sider når førsteside slås av", async ({ page }) => {
    let gjeldendeBrev: BrevInfo = { ...kladdBrev, leggVedFoersteside: true };
    const loggedeFeil: unknown[] = [];

    await page.route("**/bff/api/logg", (route) => {
      loggedeFeil.push(route.request().postDataJSON());
      return route.fulfill({ status: 200 });
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [gjeldendeBrev] });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/foersteside", (route) => {
      if (route.request().method() === "PUT") {
        gjeldendeBrev = { ...gjeldendeBrev, leggVedFoersteside: route.request().postDataJSON().leggVedFoersteside };
        return route.fulfill({ json: gjeldendeBrev });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf", (route) => {
      if (route.request().method() === "GET") {
        const sider = gjeldendeBrev.leggVedFoersteside ? ["Forsteside", "Hello World"] : ["Hello World"];
        return route.fulfill({ json: { pdf: lagPdfBase64(sider), rendretBrevErEndret: false } });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page.locator(".pdf-page")).toHaveCount(2);
    await expect(page.getByText("Forsteside")).toBeVisible();

    const pdfRefresh = page.waitForResponse(
      (response) =>
        response.url().endsWith("/bff/skribenten-backend/sak/123456/brev/1/pdf") &&
        response.request().method() === "GET",
    );
    await page.getByRole("checkbox", { name: "Førsteside" }).click();
    await pdfRefresh;

    await expect(page.getByRole("checkbox", { name: "Førsteside" })).not.toBeChecked();
    await expect(page.locator(".pdf-page")).toHaveCount(1);
    await expect(page.getByText("Hello World")).toBeVisible();
    await expect(page.getByText("Forsteside")).not.toBeVisible();
    await expect(page.getByText("Klarte ikke vise pdf")).not.toBeVisible();
    await expect(page.getByText("Teknisk feil")).not.toBeVisible();
    expect(loggedeFeil).toEqual([]);
  });

  for (const regenerering of [false, true]) {
    test(`venter med sending under ${regenerering ? "regenerering etter førsteside" : "første lasting av PDF"}`, async ({
      page,
    }) => {
      let gjeldendeBrev = kladdBrev;
      const annetBrev = { ...klarBrev, id: 2, brevtittel: "Et annet brev" };
      let pdfRequests = 0;
      let sendRequests = 0;
      let fullfoerPdf!: () => void;
      const pdfKlar = new Promise<void>((resolve) => {
        fullfoerPdf = resolve;
      });

      await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) =>
        route.fulfill({ json: [gjeldendeBrev, annetBrev] }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/foersteside", (route) => {
        gjeldendeBrev = { ...gjeldendeBrev, leggVedFoersteside: true };
        return route.fulfill({ json: gjeldendeBrev });
      });
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", (route) => {
        gjeldendeBrev = { ...gjeldendeBrev, status: { type: "Klar" } };
        return route.fulfill({ json: gjeldendeBrev });
      });
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf", async (route) => {
        pdfRequests += 1;
        if (!regenerering || pdfRequests > 1) {
          await pdfKlar;
        }
        await route.fulfill({ path: "test/e2e/fixtures/helloWorldPdf.txt", contentType: "application/json" });
      });
      await page.route("**/bff/skribenten-backend/sak/123456/brev/*/pdf/send", (route) => {
        sendRequests += 1;
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      });

      await page.goto("/saksnummer/123456/brevbehandler");
      if (regenerering) {
        const initialPdf = page.waitForResponse("**/brev/1/pdf");
        await openBrevCard(page, kladdBrev.brevtittel);
        await initialPdf;
        await page.getByRole("checkbox", { name: "Førsteside" }).click();
        await expect(page.getByRole("checkbox", { name: "Førsteside" })).toBeChecked();
      } else {
        await openBrevCard(page, kladdBrev.brevtittel);
      }
      await expect.poll(() => pdfRequests).toBe(regenerering ? 2 : 1);
      await page.getByLabel(kladdBrev.brevtittel, { exact: true }).getByText("Brevet er klart for sending").click();
      if (regenerering) {
        await openBrevCard(page, annetBrev.brevtittel);
      }
      await page.getByRole("button", { name: "Send 2 brev" }).click();

      const bekreftSending = page.getByRole("dialog").locator('button[type="submit"]');
      const valgtBrev = page.getByTestId("ferdigstillbrev-valgte-brev").getByRole("checkbox", {
        name: kladdBrev.brevtittel,
      });
      await expect(bekreftSending).toBeDisabled();
      await expect(bekreftSending.locator("svg")).toBeVisible();
      await bekreftSending.evaluate((button: HTMLButtonElement) => button.form!.requestSubmit());
      await expect(page).toHaveURL(/brevbehandler/);
      await valgtBrev.uncheck();
      await expect(bekreftSending).toBeEnabled();
      await valgtBrev.check();
      await expect(bekreftSending).toBeDisabled();
      expect(sendRequests).toBe(0);

      const pdfResponse = page.waitForResponse("**/brev/1/pdf");
      fullfoerPdf();
      await pdfResponse;
      await expect(bekreftSending).toBeEnabled();
      await expect(bekreftSending.locator("svg")).toHaveCount(0);
      expect(sendRequests).toBe(0);
      await bekreftSending.click();
      await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);
      expect(sendRequests).toBe(2);
    });
  }

  test("viser førsteside for brev under redigering", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [kladdBrev] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await openBrevCard(page, kladdBrev.brevtittel);

    const foersteside = page.getByRole("checkbox", { name: "Førsteside" });
    await expect(foersteside).toBeVisible();
    await expect(foersteside).toBeEnabled();
    await expect(foersteside).not.toBeChecked();
  });

  test("viser førsteside som skrivebeskyttet når brevet er klart for sending/attestering", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [{ ...klarBrev, leggVedFoersteside: true }] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await openBrevCard(page, klarBrev.brevtittel);

    await expect(page.getByRole("checkbox", { name: "Førsteside" })).toBeDisabled();
  });

  test("kan ferdigstille og sende brev med sentralprint", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      }
      return route.fallback();
    });

    let requestNo = 0;
    const brevResponse = [kladdBrev, klarBrev];
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [brevResponse[requestNo++]] });
      }
      return route.fallback();
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual(expect.objectContaining({ klar: true }));
        return route.fulfill({ json: klarBrev });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    // åpner brevet
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/1(?:[?#]|$)/);

    // verifiserer innhold før / etter lås
    await expect(page.getByText("Fortsett redigering")).toBeVisible();
    await page.getByText("Brevet er klart for sending").click();
    await expect(page.getByText("Fortsett redigering")).not.toBeVisible();
    await expect(
      page.getByTestId("brevbehandler-distribusjonstype").locator('input[type="radio"][value="SENTRALPRINT"]'),
    ).toBeChecked();

    // ---- ferdigstiller brevet
    await page.getByText("Send 1 brev").click();
    await expect(page.getByText("Vil du ferdigstille, og sende disse brevene?")).toBeVisible();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]'),
    ).toBeChecked();
    await page.getByText("Ja, send valgte brev").click();

    // verifisering av kvittering
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);
    await expect(page.getByText("Sendt til mottaker")).toBeVisible();
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page.getByText("Distribusjon")).toBeVisible();
    await expect(page.getByText("Sentral print")).toBeVisible();
    await expect(page.getByText("Journalpost")).toBeVisible();
    await expect(page.getByText("80912")).toBeVisible();
  });

  test("kan ferdigstille og sende brev med lokalprint", async ({ page }) => {
    let hentBrevRequestNr = 0;
    const lokalprintBrev = {
      ...kladdBrev,
      distribusjonstype: "LOKALPRINT",
      status: { type: "Klar" },
    };
    const brevResponse = [kladdBrev, lokalprintBrev];

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/pdf/80912", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          path: "test/e2e/fixtures/helloWorldPdf.txt",
          contentType: "application/pdf",
        });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [brevResponse[hentBrevRequestNr++]] });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual(expect.objectContaining({ klar: true }));
        return route.fulfill({ json: klarBrev });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/distribusjon", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual(expect.objectContaining({ distribusjon: "LOKALPRINT" }));
        return route.fulfill({ json: lokalprintBrev });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    // åpner brevet
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/1(?:[?#]|$)/);

    // verifiserer innhold før / etter lås
    await expect(page.getByText("Fortsett redigering")).toBeVisible();
    await page.getByText("Brevet er klart for sending").click();
    await expect(page.getByText("Fortsett redigering")).not.toBeVisible();
    await page.getByText("Print og send selv").click();

    // ---- ferdigstiller brevet
    await page.getByText("Send 1 brev").click();
    await expect(page.getByText("Vil du ferdigstille, og sende disse brevene?")).toBeVisible();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]'),
    ).toBeChecked();

    await page.getByText("Ja, send valgte brev").click();

    // verifisering av kvittering
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering/);
    await expect(page.getByText("Lokalprint – arkivert")).toBeVisible();
    await expect(page.getByText(kladdBrev.brevtittel)).toBeVisible();
    await expect(page.getByText("Distribusjon")).toBeVisible();
    await expect(page.getByText("Lokal print")).toBeVisible();
    await expect(page.getByText("Journalpost")).toBeVisible();
    await expect(page.getByText("80912")).toBeVisible();
    await expect(page.getByText("Åpne PDF")).toBeVisible();
  });

  test("kan ferdigstille og sende brev med lokalprint selv om henting av pdf feiler", async ({ page }) => {
    let hentBrevRequestNr = 0;
    const lokalprintBrev = {
      ...kladdBrev,
      distribusjonstype: "LOKALPRINT",
      status: { type: "Klar" },
    };
    const brevResponse = [kladdBrev, lokalprintBrev];

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [brevResponse[hentBrevRequestNr++]] });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/pdf/80912", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          status: 500,
          body: "simulerer en feil ved henting av pdf for journalpostId'en",
        });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual(expect.objectContaining({ klar: true }));
        return route.fulfill({ json: klarBrev });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/distribusjon", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual(expect.objectContaining({ distribusjon: "LOKALPRINT" }));
        return route.fulfill({ json: lokalprintBrev });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    // åpner brevet
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/1(?:[?#]|$)/);

    // verifiserer innhold før / etter lås
    await expect(page.getByText("Fortsett redigering")).toBeVisible();
    await page.getByText("Brevet er klart for sending").click();
    await expect(page.getByText("Fortsett redigering")).not.toBeVisible();
    await page.getByText("Print og send selv").click();

    // ---- ferdigstiller brevet
    await page.getByText("Send 1 brev").click();
    await expect(page.getByText("Vil du ferdigstille, og sende disse brevene?")).toBeVisible();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]'),
    ).toBeChecked();

    await page.getByText("Ja, send valgte brev").click();

    // verifisering av kvittering
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);
    await expect(page.getByText("Lokalprint – arkivert")).toBeVisible();
    await expect(page.getByText(kladdBrev.brevtittel)).toBeVisible();
    await expect(page.getByText("Distribusjon")).toBeVisible();
    await expect(page.getByText("Lokal print")).toBeVisible();
    await expect(page.getByText("Journalpost")).toBeVisible();
    await expect(page.getByText("80912")).toBeVisible();
    await expect(page.getByText("Åpne PDF")).toBeVisible();
  });

  test("kan sende flere ferdigstilte brev samtidig", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/2/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_913, error: null } });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/pdf/80913", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          path: "test/e2e/fixtures/helloWorldPdf.txt",
          contentType: "application/pdf",
        });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [klarBrev, brevSomSendesSomLokalPrint] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await page.getByText("Send 2 ferdigstilte brev").click();
    await expect(page.getByText("Vil du ferdigstille, og sende disse brevene?")).toBeVisible();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]'),
    ).toBeChecked();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="2"]'),
    ).toBeChecked();
    await page.getByText("Ja, send valgte brev").click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);

    await expect(page.getByText("Sendt til mottaker")).toBeVisible();
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page.getByTestId("journalpostId-80912").getByText("Distribusjon")).toBeVisible();
    await expect(page.getByTestId("journalpostId-80912").getByText("Sentral print")).toBeVisible();
    await expect(page.getByTestId("journalpostId-80912").getByText("Journalpost")).toBeVisible();
    await expect(page.getByTestId("journalpostId-80912").getByText("80912")).toBeVisible();
    await openBrevCard(page, kladdBrev.brevtittel);

    await expect(page.getByText("Lokalprint – arkivert")).toBeVisible();
    await expect(page.getByText(brevSomSendesSomLokalPrint.brevtittel)).toBeVisible();
    await expect(page.getByTestId("journalpostId-80913").getByText("Distribusjon")).toBeVisible();
    await expect(page.getByTestId("journalpostId-80913").getByText("Lokal print")).toBeVisible();
    await expect(page.getByTestId("journalpostId-80913").getByText("Journalpost")).toBeVisible();
    await expect(page.getByTestId("journalpostId-80913").getByText("80913")).toBeVisible();
    await expect(page.getByText("Åpne PDF")).toBeVisible();
  });

  test("velger hvilke brev som skal sendes", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [klarBrev, brevSomSendesSomLokalPrint] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await page.getByText("Send 2 ferdigstilte brev").click();
    await expect(page.getByText("Vil du ferdigstille, og sende disse brevene?")).toBeVisible();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]'),
    ).toBeChecked();
    await page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="2"]').click();
    await page.getByText("Ja, send valgte brev").click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);

    await expect(page.getByText("Sendt til mottaker")).toBeVisible();
    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page.getByText("Distribusjon")).toBeVisible();
    await expect(page.getByText("Sentral print")).toBeVisible();
    await expect(page.getByText("Journalpost")).toBeVisible();
    await expect(page.getByText("80912")).toBeVisible();

    await expect(page.getByText("Sendt til lokalprint")).not.toBeVisible();
    await expect(page.getByText(brevSomSendesSomLokalPrint.brevtittel)).not.toBeVisible();
  });

  test("viser pdf når er brev er valgt", async ({ page }) => {
    const pdfBase64 = readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          json: { pdf: pdfBase64, rendretBrevErEndret: false },
        });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [kladdBrev] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/1(?:[?#]|$)/);
    await expect(page.getByText("Hello World")).toBeVisible();
  });

  test("sletter et brev", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [kladdBrev] });
      }
      return route.fallback();
    });
    const pdfBase64 = readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          json: { pdf: pdfBase64, rendretBrevErEndret: false },
        });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: kladdBrev });
      }
      if (route.request().method() === "DELETE") {
        return route.fulfill({ status: 204 });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await openBrevCard(page, kladdBrev.brevtittel);
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/1(?:[?#]|$)/);
    await page.getByRole("button", { name: /Slett/ }).click();
    await expect(page.getByText("Vil du slette brevet?")).toBeVisible();
    const slettResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/sak/123456/brev/1") && r.request().method() === "DELETE",
    );
    await page.getByText("Ja, slett brevet").click();
    const slettResponse = await slettResponsePromise;
    expect(slettResponse.status()).toBe(204);

    await page.getByRole("button", { name: "Gå til brevbehandler" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler$/);
  });

  test("får error i responsen for ferdigstill & prøver igjen", async ({ page }) => {
    let requestNo = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        if (requestNo === 0) {
          requestNo++;
          return route.fulfill({
            json: {
              journalpostId: null,
              error: {
                brevIkkeStoettet: "Dette brevet er ikke støttet",
                tekniskgrunn: "Her er det en teknisk grunn",
                beskrivelse:
                  "Her kommer det også en veldig god, og begrunnende beskrivelse. Denne skal kanskje være litt lenger, siden den forklarer mer om hva som har skjedd?",
              },
            },
          });
        } else {
          return route.fulfill({ json: { journalpostId: 80_912, error: null } });
        }
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [klarBrev] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await page.getByText("Send 1 ferdigstilt brev").click();
    await expect(page.getByText("Vil du ferdigstille, og sende disse brevene?")).toBeVisible();
    await expect(
      page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]'),
    ).toBeChecked();
    await page.getByText("Ja, send valgte brev").click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);

    await expect(page.getByText("Kunne ikke sende brev")).toBeVisible();
    await expect(page.getByText(kladdBrev.brevtittel)).toBeVisible();

    await expect(page.getByText("Skribenten klarte ikke å sende brevet.")).toBeVisible();
    await expect(page.getByText("Brevet ligger lagret i brevbehandler til brevet er sendt.")).toBeVisible();
    await expect(page.getByText("Prøv å sende igjen")).toBeVisible();
    await page.getByRole("button", { name: "Prøv å sende igjen" }).click();

    await expect(page.getByText("Sendt til mottaker")).toBeVisible();
    await expect(page.getByText("Distribusjon")).toBeVisible();
    await expect(page.getByText("Sentral print")).toBeVisible();
    await expect(page.getByText("Journalpost")).toBeVisible();
    await expect(page.getByText("80912")).toBeVisible();
  });

  test("brev som blir sendt blir fjernet fra brevbehandler", async ({ page }) => {
    const brevSomIkkeSkalSendes = { ...klarBrev, id: 2 };

    await page.route("**/bff/skribenten-backend/sak/123456/brev/2/pdf/send", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ json: { journalpostId: 80_912, error: null } });
      }
      return route.fallback();
    });
    let requestNo = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        if (requestNo === 0 || requestNo === 1) {
          requestNo++;
          return route.fulfill({ json: [klarBrev, brevSomIkkeSkalSendes] });
        } else {
          return route.fulfill({ json: [brevSomIkkeSkalSendes] });
        }
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await page.getByText("Send 2 ferdigstilte brev").click();
    await page.getByTestId("ferdigstillbrev-valgte-brev").locator('input[type="checkbox"][value="1"]').click();
    await page.getByText("Ja, send valgte brev").click();
    await page.getByText("Gå til brevbehandler").click();
    await expect(page.locator("[aria-label='Informasjon om saksbehandlingstid']")).toHaveCount(1);
  });

  test("et arkivert brev kan ikke endre på noe informasjon, og kan kun sendes på nytt", async ({ page }) => {
    const arkivertBrev: BrevInfo = {
      ...klarBrev,
      status: { type: "Arkivert" },
      journalpostId: 123_456,
    };

    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [arkivertBrev] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await openBrevCard(page, "Informasjon om saksbehandlingstid");

    await expect(page.getByText("Brevet er klart for sending")).not.toBeVisible();
    await expect(page.getByText("Fortsett redigering")).not.toBeVisible();
    await expect(page.getByText("Utsending")).not.toBeVisible();

    await expect(page.getByText("Brevet er journalført med id 123456. Brevet kan ikke endres")).toBeVisible();
    await expect(page.getByText("Brevet har ikke blitt sendt. Du kan prøve å sende brevet på nytt.")).toBeVisible();
    await page.getByText("Send 1 brev").click();
    await page.getByText("Ja, send valgte brev").click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/kvittering$/);
  });

  test("brev som har uendret fritekstfelter kan ikke gjøres klar for sending", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [brevInfo()] });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual({ klar: true });
        return route.fulfill({
          status: 400,
          json: { message: "dette er en feil" },
        });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");

    await openBrevCard(page, "Informasjon om saksbehandlingstid");
    await page.getByText("Brevet er klart for sending").click();

    //TODO - Her skal vi egentlig på en faktisk feilmelding om at brevet inneholder uendret fritekst
    await expect(page.getByText("Noe gikk galt")).toBeVisible();
  });

  test("viser hjelpepopover under radioknappene for utsending og lar brukeren skru den av og på", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: [klarBrev] });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevbehandler");
    await openBrevCard(page, klarBrev.brevtittel);

    const radioGroup = page.getByRole("radiogroup", { name: "Utsending" });
    await expect(radioGroup).toBeVisible();
    await expect(radioGroup.getByRole("radio", { name: "Automatisk" })).toBeChecked();
    await expect(radioGroup.getByRole("radio", { name: "Print og send selv" })).not.toBeChecked();

    const helpButton = page.getByRole("button", { name: "Mer om utsending" });
    await expect(helpButton).toHaveAttribute("aria-expanded", "false");

    const popoverText = page.getByText(
      "Automatisk velger du når brevet skal sendes automatisk digitalt eller per post basert på brukers opplysninger i kontakt- og reservasjonsregisteret.",
    );
    await expect(popoverText).not.toBeVisible();

    await helpButton.click();
    await expect(helpButton).toHaveAttribute("aria-expanded", "true");
    await expect(popoverText).toBeVisible();
    await expect(
      page.getByText("Print og send selv velger du når du skal printe ut og sende brevet per post selv."),
    ).toBeVisible();

    const popover = page.locator(".aksel-popover:not(.aksel-popover--hidden)");
    await expect(popover.getByRole("heading", { name: "Utsending" })).toBeVisible();

    const expansionCard = page.locator(".aksel-expansioncard");
    const cardBox = await expansionCard.boundingBox();
    const radioGroupBox = await radioGroup.boundingBox();
    const popoverBox = await popover.boundingBox();
    expect(cardBox).not.toBeNull();
    expect(radioGroupBox).not.toBeNull();
    expect(popoverBox).not.toBeNull();
    expect(popoverBox!.y).toBeGreaterThanOrEqual(radioGroupBox!.y + radioGroupBox!.height);
    expect(popoverBox!.width).toBe(cardBox!.width - 16);
    expect(popoverBox!.x).toBeGreaterThan(cardBox!.x);

    const axeResults = await new AxeBuilder({ page })
      .include(".aksel-expansioncard")
      .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"])
      .analyze();
    expect(axeResults.violations).toEqual([]);

    // Klikker hjelpeknappen på nytt for å lukke popoveren
    await helpButton.click();
    await expect(helpButton).toHaveAttribute("aria-expanded", "false");
    await expect(popoverText).not.toBeVisible();

    // Åpner igjen og lukker med lukkeknappen i popoveren
    await helpButton.click();
    await expect(popoverText).toBeVisible();
    await popover.getByRole("button", { name: "Lukk" }).press("Enter");
    await expect(helpButton).toHaveAttribute("aria-expanded", "false");
    await expect(popoverText).not.toBeVisible();
    await expect(helpButton).toBeFocused();
  });

  test("viser hele hjelpepopoveren over utsendingsvalgene når det ikke er plass under", async ({ page }) => {
    await page.setViewportSize({ width: 1000, height: 760 });
    const brev = Array.from({ length: 10 }, (_, index) => ({
      ...klarBrev,
      id: index + 1,
      brevtittel: `Brev ${index + 1}`,
    }));
    await page.route("**/bff/skribenten-backend/sak/123456/brev", (route) => route.fulfill({ json: brev }));

    await page.goto("/saksnummer/123456/brevbehandler/brev/10");
    const sisteKort = page.getByRole("region", { name: "Brev 10" });
    const helpButton = sisteKort.getByRole("button", { name: "Mer om utsending" });
    const popover = sisteKort.locator(".aksel-popover");
    await expect(helpButton).toBeVisible();
    await sisteKort.evaluate((kort) => {
      for (let ancestor = kort.parentElement; ancestor; ancestor = ancestor.parentElement) {
        if (getComputedStyle(ancestor).overflowY === "auto") {
          ancestor.scrollTop = ancestor.scrollHeight - ancestor.clientHeight - 48;
          return;
        }
      }
      throw new Error("Fant ikke den skrollbare brevlisten");
    });
    await expect(page.getByRole("region", { name: "Brev 1", exact: true })).not.toBeInViewport();

    await helpButton.click();
    await expect(popover).toHaveAttribute("data-placement", "top");
    await expect(popover).toBeInViewport({ ratio: 1 });
    await popover.getByRole("button", { name: "Lukk" }).press("Escape");
    await expect(helpButton).toHaveAttribute("aria-expanded", "false");
    await expect(helpButton).toBeFocused();
  });
});
