import { readFileSync } from "node:fs";

import { expect, type Page, test } from "@playwright/test";

import { AUTOSAVE_TIMER } from "~/components/ManagedLetterEditor/autosave_timer";
import { type BrevResponse } from "~/types/brev";
import { setupSakStubs, tekstvalgUbesvart } from "~test/e2e/support/helpers";
import { brevInfo, brevResponse } from "~test/support/brevFixtures";

import brev from "../fixtures/bekreftelsePåFlyktningstatus/brev.json" with { type: "json" };

const defaultBrev = brevResponse();
const bekreftelsePaaFlyktningstatusBrev = brev as unknown as BrevResponse;
const vedtaksBrev = brevResponse({
  ...bekreftelsePaaFlyktningstatusBrev,
  info: { ...bekreftelsePaaFlyktningstatusBrev.info, brevtype: "VEDTAKSBREV" },
});

const openBrevCard = async (page: Page, title: string) => {
  const card = page.locator(`[aria-label="${title}"]`).first();
  await expect(card).toBeVisible();
  await card.getByRole("button").click();
};

test.describe("attestering", () => {
  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);
  });

  test("sender et brev til attestering", async ({ page }) => {
    // brev redigering
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: vedtaksBrev });
      }
      return route.fallback();
    });

    let sistLagraRedigertBrev = "";
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        sistLagraRedigertBrev = JSON.stringify(body);
        return route.fulfill({ json: { ...vedtaksBrev, redigertBrev: body } });
      }
      return route.fallback();
    });

    let lagreBrevCount = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=true", async (route) => {
      if (route.request().method() === "PUT") {
        lagreBrevCount++;
        const body = route.request().postDataJSON();
        return route.fulfill({
          json: {
            ...vedtaksBrev,
            saksbehandlerValg: body.saksbehandlerValg,
            redigertBrev: body.redigertBrev,
            info: brevInfo({ ...body.info, status: { type: "Kladd" } }),
          },
        });
      }
      return route.fallback();
    });

    const reserverResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brev/1?reserver=true") && r.status() === 200,
    );
    await page.goto("/saksnummer/123456/brev/1");
    await reserverResponsePromise;

    await page.getByText("Underskrift").click();
    await page.keyboard.press("Control+A");
    await page.keyboard.press("Backspace");
    await page.locator(":focus").pressSequentially("Dette er en signatur");

    await page.clock.install();
    await page.locator("[data-literal]", { hasText: "ankomst til Norge." }).click();
    await page.locator(":focus").press("End");
    await page.locator(":focus").press("Enter");
    await page.locator(":focus").pressSequentially("Dette er en ny tekstblokk", { delay: 20 });
    const saveResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/redigertBrev?frigiReservasjon=false") && r.request().method() === "PUT",
    );
    await page.clock.fastForward(AUTOSAVE_TIMER);
    await saveResponsePromise;
    await page.clock.resume();

    await expect(page.locator("div").filter({ hasText: "Dette er en signatur" }).first()).toBeVisible();
    expect(sistLagraRedigertBrev).toContain("Dette er en signatur");
    expect(lagreBrevCount).toBe(0);

    // brevbehandler
    const brevEtterLaas = brevInfo({
      ...vedtaksBrev.info,
      status: { type: "Attestering" },
    });
    let brevErLaast = false;
    await page.route("**/bff/skribenten-backend/sak/123456/brev", async (route) => {
      if (route.request().method() === "GET") {
        if (brevErLaast) {
          return route.fulfill({ json: [brevEtterLaas] });
        } else {
          return route.fulfill({ json: [vedtaksBrev.info] });
        }
      }
      return route.fallback();
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/status", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        expect(body).toEqual({ klar: true });
        brevErLaast = true;
        return route.fulfill({ json: brevEtterLaas });
      }
      return route.fallback();
    });

    const lagreBrevResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brev/1?frigiReservasjon=true") && r.request().method() === "PUT",
    );
    await page.getByText("Fortsett").click();
    await lagreBrevResponsePromise;
    expect(lagreBrevCount).toBe(1);

    const statusResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brev/1/status") && r.request().method() === "PUT",
    );
    await page.getByText("Brevet er klart for attestering").click();
    await statusResponsePromise;
    await expect(page.getByText("Klar for attestering")).toBeVisible();
  });

  test("kan ikke lukke sendemodalen mens attestanten sender brevet", async ({ page }) => {
    const sending = Promise.withResolvers<void>();
    let sendRequests = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) =>
      route.fulfill({ json: defaultBrev }),
    );
    const pdfBase64 = readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) =>
      route.fulfill({ json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: "rev-1" } }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send?*", async (route) => {
      sendRequests++;
      await sending.promise;
      return route.fulfill({ json: { journalpostId: 9908, error: null } });
    });

    await page.goto("/saksnummer/123456/attester/1/forhandsvisning?enhetsId=0001");
    await page.getByRole("button", { name: "Send brev" }).click();
    const dialog = page.getByRole("dialog");
    await expect(dialog.getByRole("img", { name: "Lukk" })).toBeVisible();
    const sendRequest = page.waitForRequest("**/sak/123456/brev/1/pdf/send?*");
    await dialog.getByRole("button", { name: "Ja, send brevet" }).click();
    expect(new URL((await sendRequest).url()).searchParams.get("dokumentrevisjon")).toBe("rev-1");
    await expect(dialog.getByRole("button", { name: "Avbryt" })).toBeDisabled();
    await expect(dialog.getByRole("img", { name: "Lukk" })).toHaveCount(0);
    await page.keyboard.press("Escape");
    await expect(dialog).toBeVisible();

    sending.resolve();
    await expect(page).toHaveURL(/\/attester\/1\/kvittering/);
    expect(sendRequests).toBe(1);
  });

  test("viser at saksbehandler må rette brevet når attestant sender brev med ubesvarte tekstvalg", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) =>
      route.fulfill({ json: defaultBrev }),
    );
    const pdfBase64 = readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) =>
      route.fulfill({ json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: "rev-1" } }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send?*", (route) =>
      route.fulfill({ status: 422, json: tekstvalgUbesvart }),
    );

    await page.goto("/saksnummer/123456/attester/1/forhandsvisning?enhetsId=0001");
    await page.getByRole("button", { name: "Send brev" }).click();
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("button", { name: "Ja, send brevet" }).click();

    await expect(dialog.getByRole("heading", { name: tekstvalgUbesvart.tittel })).toBeVisible();
    await expect(dialog.getByText(tekstvalgUbesvart.melding, { exact: false })).toBeVisible();
    await expect(
      dialog.getByText("Be saksbehandler om å åpne brevet for redigering igjen og rette det.", { exact: false }),
    ).toBeVisible();
    await expect(page).toHaveURL(/\/attester\/1\/forhandsvisning/);
  });

  test("henter ny pdf og sender den når pdf-en er endret etter forhåndsvisningen", async ({ page }) => {
    let pdfRequests = 0;
    const sentRevisions: (string | null)[] = [];
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) =>
      route.fulfill({ json: defaultBrev }),
    );
    const pdfBase64 = readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) => {
      pdfRequests++;
      return route.fulfill({
        json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: `rev-${pdfRequests}` },
      });
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send?*", (route) => {
      const revisjon = new URL(route.request().url()).searchParams.get("dokumentrevisjon");
      sentRevisions.push(revisjon);
      return revisjon === "rev-1"
        ? route.fulfill({
            status: 409,
            json: {
              tittel: "Brevet er endret",
              melding:
                "Brevet er endret etter at du åpnet forhåndsvisningen. Kontroller forhåndsvisningen og prøv igjen.",
            },
          })
        : route.fulfill({ json: { journalpostId: 9908, error: null } });
    });

    await page.goto("/saksnummer/123456/attester/1/forhandsvisning?enhetsId=0001");
    await page.getByRole("button", { name: "Send brev" }).click();
    const dialog = page.getByRole("dialog");
    const refreshedPdf = page.waitForResponse("**/sak/123456/brev/1/attestering/pdf");
    await dialog.getByRole("button", { name: "Ja, send brevet" }).click();

    await expect(dialog.getByRole("heading", { name: "Brevet er endret" })).toBeVisible();
    await refreshedPdf;
    await expect(page).toHaveURL(/\/attester\/1\/forhandsvisning/);
    expect(pdfRequests).toBe(2);

    await expect(dialog.getByRole("button", { name: "Ja, send brevet" })).toBeEnabled();
    await dialog.getByRole("button", { name: "Ja, send brevet" }).click();
    await expect(page).toHaveURL(/\/attester\/1\/kvittering/);
    expect(sentRevisions).toEqual(["rev-1", "rev-2"]);
  });

  test("kan attestere, forhåndsvise og sende brev", async ({ page }) => {
    await page.route("**/bff/api/baseUrls", (route) => {
      return route.fulfill({
        json: { penny: "https://penny.example.invalid" },
      });
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: defaultBrev });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await expect(page.getByText("Underskrift")).toBeVisible();
    await page.clock.install();

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/pdf/send?*", (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({
          json: { journalpostId: 9908, error: null },
        });
      }
      return route.fallback();
    });

    const pdfBase64 = (await import("node:fs")).readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: "rev-1" },
        });
      }
      return route.fallback();
    });

    await page.route(
      "**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigertBrev?frigiReservasjon=*",
      async (route) => {
        if (route.request().method() === "PUT") {
          const body = route.request().postDataJSON();
          return route.fulfill({ json: { ...defaultBrev, redigertBrev: body } });
        }
        return route.fallback();
      },
    );

    let attesterCount = 0;
    let attesteringBody: Record<string, unknown> | null = null;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?frigiReservasjon=true", async (route) => {
      if (route.request().method() === "PUT") {
        attesterCount++;
        const body = route.request().postDataJSON();
        attesteringBody = body;

        return route.fulfill({
          json: {
            ...defaultBrev,
            redigertBrev: body.redigertBrev,
            info: { ...defaultBrev.info, status: { type: "Attestering" } },
          },
        });
      }
      return route.fallback();
    });

    // oppdaterer underskrift
    const signatureSavePromise = page.waitForResponse(
      (r) => r.url().includes("/redigertBrev?frigiReservasjon=") && r.request().method() === "PUT",
    );
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Dette er det nye attestant navnet mitt");
    await page.clock.fastForward(AUTOSAVE_TIMER);
    await signatureSavePromise;

    // oppdaterer brevtekst
    await page.locator("[data-literal]", { hasText: "weeks." }).click();
    await page.keyboard.press("End");
    await page.keyboard.press("Enter");
    await page.keyboard.type("Dette er en ny tekstblokk", { delay: 20 });
    const textSaveResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/redigertBrev?frigiReservasjon=") && r.request().method() === "PUT",
    );
    await page.clock.fastForward(AUTOSAVE_TIMER);
    await textSaveResponsePromise;
    await page.clock.resume();

    // underskrift og brevtekst er oppdatert
    await expect(
      page.locator("div").filter({ hasText: "Dette er det nye attestant navnet mitt" }).first(),
    ).toBeVisible();
    await expect(page.getByText("Dette er en ny tekstblokk")).toBeVisible();

    // attesterer
    expect(attesterCount).toBe(0);
    const attesteringResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/attestering?frigiReservasjon=true") && r.request().method() === "PUT",
    );
    await page.getByText("Fortsett").click();
    await attesteringResponsePromise;
    expect(attesterCount).toBe(1);
    expect(attesteringBody).not.toBeNull();
    // biome-ignore lint/suspicious/noExplicitAny: asserting on raw route handler body
    const body = attesteringBody as any;
    expect(body.saksbehandlerValg).toBeUndefined();
    expect(body.redigertBrev.signatur.attesterendeSaksbehandlerNavn).toBe("Dette er det nye attestant navnet mitt");
    expect(body.redigertBrev.blocks.length).toBeGreaterThan(0);
    expect(body.redigertBrev.blocks.at(-1).content.at(-1).editedText.trim()).toContain("Dette er en ny tekstblokk");
    await expect(page).toHaveURL(/\/saksnummer\/123456\/attester\/1\/forhandsvisning\?enhetsId=0001/);

    // ------ Forhåndsvisning ------
    await expect(page.getByText("Informasjon om saksbehandlingstid")).toBeVisible();
    await expect(page.getByText("Mottaker", { exact: true })).toBeVisible();
    await expect(page.getByText("Tydelig Bakke")).toBeVisible();
    await expect(page.getByText("Mauråsveien 29")).toBeVisible();
    await expect(page.getByText("4844 Arendal")).toBeVisible();
    await expect(page.getByText("Distribusjonstype")).toBeVisible();
    await expect(page.getByText("Sentral print")).toBeVisible();

    const sendBrevButton = page.getByRole("button", { name: "Send brev" });
    await expect(sendBrevButton).toBeEnabled();
    await sendBrevButton.click();
    await expect(page.getByText("Vil du sende brevet?")).toBeVisible();
    await expect(page.getByText("Du kan ikke angre denne handlingen.")).toBeVisible();
    const pdfResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/pdf/send") && r.request().method() === "POST",
    );
    await page.getByText("Ja, send brev").click();
    const pdfResponse = await pdfResponsePromise;
    expect(pdfResponse.status()).toBe(200);

    // ------ Kvittering ------
    await expect(page).toHaveURL(/\/saksnummer\/123456\/attester\/1\/kvittering\?enhetsId=0001/);
    await expect(page.getByText("Sendt til mottaker")).toBeVisible();
    await expect(page.getByText("Informasjon om saksbehandlingstid")).toBeVisible();
    await openBrevCard(page, "Informasjon om saksbehandlingstid");
    await expect(page.getByText("Mottaker", { exact: true })).toBeVisible();
    await expect(page.getByText("Tydelig Bakke")).toBeVisible();
    await expect(page.getByText("Distribusjon")).toBeVisible();
    await expect(page.getByText("Sentral print")).toBeVisible();
    await expect(page.getByText("Journalpost")).toBeVisible();
    await expect(page.getByText("9908")).toBeVisible();
    await expect(page.getByRole("button", { name: "Gå til dokumentoversikt" })).toHaveAttribute(
      "href",
      "https://penny.example.invalid/sak/123456",
    );
    await expect(page.getByRole("button", { name: "Gå til brukeroversikt" })).toHaveAttribute(
      "href",
      /^https:\/\/penny\.example\.invalid\/brukeroversikt\/\d{11}\?saksbehandlerValgtEnhet=0001&vmctx=BRU1$/,
    );
  });

  test("kan ikke sende cachet PDF mens en ny PDF hentes", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: defaultBrev });
      }
      return route.fallback();
    });

    const pdfBase64 = (await import("node:fs")).readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    let pdfRequestCount = 0;
    let releaseSecondPdf: () => void = () => {};
    const secondPdfGate = new Promise<void>((resolve) => {
      releaseSecondPdf = resolve;
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", async (route) => {
      if (route.request().method() !== "GET") {
        return route.fallback();
      }

      pdfRequestCount++;
      if (pdfRequestCount === 2) {
        await secondPdfGate;
      }

      return route.fulfill({
        json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: "rev-1" },
      });
    });

    await page.goto("/saksnummer/123456/attester/1/forhandsvisning?enhetsId=0001");

    const sendBrevButton = page.getByRole("button", { name: "Send brev" });
    await expect(sendBrevButton).toBeEnabled();

    await page.getByRole("button", { name: "Tilbake til redigering" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/attester\/1\/redigering/);

    const secondPdfRequest = page.waitForRequest(
      (request) => request.url().includes("/brev/1/attestering/pdf") && request.method() === "GET",
    );
    await page.goBack();
    await secondPdfRequest;

    await expect(page.getByRole("button", { name: "Venter…" })).toBeDisabled();

    releaseSecondPdf();
    await expect(sendBrevButton).toBeEnabled();
  });

  test("gjenbruker ikke cachet PDF for en eldre versjon av brevet", async ({ page }) => {
    let brevRequestCount = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() !== "GET") {
        return route.fallback();
      }

      // Hver henting remerger brevet på nytt og kan gi en ny versjon
      brevRequestCount++;
      return route.fulfill({ json: { ...defaultBrev, redigertBrevHash: `hash-${brevRequestCount}` } });
    });

    const pdfBase64 = (await import("node:fs")).readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    let pdfRequestCount = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) => {
      if (route.request().method() !== "GET") {
        return route.fallback();
      }

      pdfRequestCount++;
      return route.fulfill({ json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: "rev-1" } });
    });

    const sendBrevButton = page.getByRole("button", { name: "Send brev" });

    await page.goto("/saksnummer/123456/attester/1/forhandsvisning?enhetsId=0001");
    await expect(sendBrevButton).toBeEnabled();
    expect(pdfRequestCount).toBe(brevRequestCount);

    await page.getByRole("button", { name: "Tilbake til redigering" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/attester\/1\/redigering/);
    await page.goBack();
    await expect(sendBrevButton).toBeEnabled();

    // Ny brevversjon må gi en ny PDF, ikke den cachede fra forrige versjon
    expect(brevRequestCount).toBeGreaterThan(1);
    expect(pdfRequestCount).toBe(brevRequestCount);
  });

  test("kan slette brev til attestering", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: defaultBrev });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await expect(page.getByText("Underskrift")).toBeVisible();

    const pdfBase64 = (await import("node:fs")).readFileSync("test/e2e/fixtures/helloWorldPdf.txt", "base64");
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          json: { pdf: pdfBase64, rendretBrevErEndret: false, dokumentrevisjon: "rev-1" },
        });
      }
      return route.fallback();
    });

    await page.route(
      "**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigertBrev?frigiReservasjon=*",
      async (route) => {
        if (route.request().method() === "PUT") {
          const body = route.request().postDataJSON();
          return route.fulfill({ json: { ...defaultBrev, redigertBrev: body } });
        }
        return route.fallback();
      },
    );

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?frigiReservasjon=true", async (route) => {
      if (route.request().method() === "PUT") {
        const body = route.request().postDataJSON();
        return route.fulfill({
          json: {
            ...defaultBrev,
            redigertBrev: body.redigertBrev,
            info: { ...defaultBrev.info, status: { type: "Attestering" } },
          },
        });
      }
      return route.fallback();
    });

    // fyller inn underskrift for attestant
    await page.getByText("Underskrift").click();
    await page.locator(":focus").pressSequentially("Attestant Navn");

    // attesterer
    let attesterCount = 0;
    page.on("response", (response) => {
      if (response.url().includes("/attestering?frigiReservasjon=true") && response.request().method() === "PUT") {
        attesterCount++;
      }
    });
    expect(attesterCount).toBe(0);
    const pdfResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brev/1/attestering/pdf") && r.request().method() === "GET",
    );
    const attesteringResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/attestering?frigiReservasjon=true") && r.request().method() === "PUT",
    );
    await page.getByText("Fortsett").click();
    await attesteringResponsePromise;
    await expect(page).toHaveURL(/\/saksnummer\/123456\/attester\/1\/forhandsvisning\?enhetsId=0001/);

    // ------ Forhåndsvisning ------
    await expect(page.getByText("Informasjon om saksbehandlingstid")).toBeVisible();
    await expect(page.getByText("Mottaker", { exact: true })).toBeVisible();
    await expect(page.getByText("Tydelig Bakke")).toBeVisible();
    await expect(page.getByText("Mauråsveien 29")).toBeVisible();
    await expect(page.getByText("4844 Arendal")).toBeVisible();
    await expect(page.getByText("Distribusjonstype")).toBeVisible();
    await expect(page.getByText("Sentral print")).toBeVisible();

    const pdfResponse = await pdfResponsePromise;
    expect(pdfResponse.status()).toBe(200);

    // Slett med "Nei, behold brev" først
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1", async (route) => {
      if (route.request().method() === "DELETE") {
        return route.fulfill({ status: 404 });
      }
      return route.fallback();
    });

    await page.getByRole("button", { name: /Slett/ }).click();
    await expect(page.getByText("Vil du slette brevet?")).toBeVisible();
    await expect(page.getByText("Brevet vil bli slettet, og du kan ikke angre denne handlingen.")).toBeVisible();

    await page.getByText("Nei, behold brev").click();
    await expect(page.getByText("Brevet vil bli slettet, og du kan ikke angre denne handlingen.")).not.toBeVisible();

    await page.getByRole("button", { name: /Slett/ }).click();
    await expect(page.getByText("Brevet vil bli slettet, og du kan ikke angre denne handlingen.")).toBeVisible();

    const slettBrev1ResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/sak/123456/brev/1") && r.request().method() === "DELETE",
    );
    await page.getByText("Ja, slett brev").click();
    const slettBrev1Response = await slettBrev1ResponsePromise;
    expect(slettBrev1Response.status()).toBe(404);
    await expect(page.getByText("Kunne ikke slette brev 1. Vil du prøve igjen?")).toBeVisible();

    // Override delete route to succeed
    await page.unrouteAll({ behavior: "ignoreErrors" });
    await setupSakStubs(page);
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: defaultBrev });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1", async (route) => {
      if (route.request().method() === "DELETE") {
        return route.fulfill({ status: 204 });
      }
      return route.fallback();
    });

    const slettBrev2ResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/sak/123456/brev/1") && r.request().method() === "DELETE",
    );
    await page.getByText("Ja, slett brev").click();
    const slettBrev2Response = await slettBrev2ResponsePromise;
    expect(slettBrev2Response.status()).toBe(204);

    await page.getByRole("button", { name: "Gå til brevbehandler" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?enhetsId=0001/);
  });
});
