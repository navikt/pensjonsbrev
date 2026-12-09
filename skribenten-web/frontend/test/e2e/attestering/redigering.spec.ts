import { expect, test } from "@playwright/test";
import { formatISO } from "date-fns";

import { AUTOSAVE_TIMER } from "~/components/ManagedLetterEditor/autosave_timer";
import { setupSakStubs } from "~test/e2e/support/helpers";
import { brevInfo, brevResponse } from "~test/support/brevFixtures";

const defaultBrev = brevResponse({ info: brevInfo({ saksId: 123456 }) });
const VEDLEGG_ID = "vedlegg-om-alderspensjon";
const VEDLEGG_TITTEL = "Opplysninger om alderspensjon";
const VEDLEGG_TEKST = "Vedleggsteksten attestanten kan redigere.";
const VEDLEGGLISTE_URL = "**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigerbareVedlegg";
const VEDLEGG_URL = `${VEDLEGGLISTE_URL}/${VEDLEGG_ID}`;

const vedlegg = {
  includeSakspart: false,
  title: {
    text: [{ type: "LITERAL", id: 900, text: VEDLEGG_TITTEL, editedText: null, tags: [] }],
    deletedContent: [],
  },
  deletedBlocks: [],
  blocks: [
    {
      id: 901,
      type: "PARAGRAPH",
      editable: true,
      deletedContent: [],
      content: [{ type: "LITERAL", id: 902, text: VEDLEGG_TEKST, editedText: null, tags: [] }],
    },
  ],
};

const setupVedlegg = async (page: import("@playwright/test").Page) => {
  await page.route(VEDLEGGLISTE_URL, (route) =>
    route.fulfill({ json: [{ vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL }] }),
  );
};

test.describe("attestant redigering", () => {
  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: defaultBrev });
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
  });

  test("kan gå til brevbehandler når henting av vedtaksbrev feiler", async ({ page }) => {
    let requestCount = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      requestCount++;
      return route.fulfill({ status: 500 });
    });

    await page.goto("/saksnummer/123456/attester/1/redigering");

    await expect(page.getByText("En feil skjedde ved henting av vedtaksbrev")).toBeVisible({ timeout: 15_000 });
    expect(requestCount).toBe(4);
    await page.getByRole("button", { name: "Gå til brevbehandler" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/1(?:[?#]|$)/);
  });

  test("Autolagrer brev etter redigering", async ({ page }) => {
    const hurtiglagreTidspunkt = formatISO(new Date());

    await page.route(
      "**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigertBrev?frigiReservasjon=false",
      async (route) => {
        if (route.request().method() === "PUT") {
          const body = route.request().postDataJSON();
          return route.fulfill({
            json: {
              ...defaultBrev,
              info: { ...defaultBrev.info, sistredigert: hurtiglagreTidspunkt },
              redigertBrev: body,
            },
          });
        }
        return route.fallback();
      },
    );

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await expect(page.getByText("Lagret")).toBeVisible();
    await page.clock.install();
    const textSavePromise = page.waitForResponse(
      (r) => r.url().includes("/redigertBrev?frigiReservasjon=false") && r.request().method() === "PUT",
    );
    await page.getByText("weeks.").click();
    await page.keyboard.type(" hello!");
    await page.clock.fastForward(AUTOSAVE_TIMER);
    await textSavePromise;
    await expect(page.getByText("Lagret")).toBeVisible();
    await expect(page.getByText("hello!")).toBeVisible();
  });

  test("attestanten kan ikke tilbakestille brevet til malen", async ({ page }) => {
    await page.goto("/saksnummer/123456/attester/1/redigering");
    await expect(page.getByText("Underskrift")).toBeVisible();

    await expect(page.getByTestId("tilbakestill-mal-button")).toBeHidden();
  });

  test("lagrer underskrift", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigertBrev?frigiReservasjon=false",
      async (route) => {
        if (route.request().method() === "PUT") {
          const body = route.request().postDataJSON();
          return route.fulfill({
            json: { ...defaultBrev, redigertBrev: body },
          });
        }
        return route.fallback();
      },
    );

    await page.goto("/saksnummer/123456/attester/1/redigering");
    const signatureSavePromise = page.waitForResponse(
      (r) => r.url().includes("/redigertBrev?frigiReservasjon=false") && r.request().method() === "PUT",
    );
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Den nye attestanten");
    const response = await signatureSavePromise;

    expect(response.status()).toBe(200);
    expect(response.request().postDataJSON().signatur.attesterendeSaksbehandlerNavn).toBe("Den nye attestanten");
    await expect(page.getByText("Den nye attestanten")).toBeVisible();
  });

  for (const { navn, status, json } of [
    { navn: "vedleggene lastes", status: 200, json: [{ vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL }] },
    { navn: "henting av vedlegg feiler", status: 500, json: "Feil" },
  ]) {
    test(`beholder fokus på underskriften når ${navn}`, async ({ page }) => {
      const slippVedleggsliste = Promise.withResolvers<void>();
      await page.route(VEDLEGGLISTE_URL, async (route) => {
        await slippVedleggsliste.promise;
        await route.fulfill({ status, json });
      });

      const underskrift = page.getByRole("textbox", { name: "Underskrift" });
      try {
        await page.goto("/saksnummer/123456/attester/1/redigering");
        await expect(page.getByRole("tablist")).toHaveCount(0);
        await expect(page.getByRole("tabpanel")).toHaveCount(0);
        await underskrift.fill("Den nye");
        await expect(underskrift).toBeFocused();
      } finally {
        slippVedleggsliste.resolve();
      }

      const brevmalTab = page.getByRole("tab", { name: "Brevmal" });
      const brevmalPanel = page.getByRole("tabpanel", { name: "Brevmal" });
      await expect(brevmalTab).toBeVisible();
      await expect(brevmalPanel).toBeVisible();
      await expect(brevmalTab).toHaveAttribute("aria-controls", (await brevmalPanel.getAttribute("id")) ?? "");
      await expect(underskrift).toBeFocused();
      await page.keyboard.type(" attestanten");
      await expect(underskrift).toHaveValue("Den nye attestanten");
      await expect(page.getByText("Den nye attestanten")).toBeVisible();
    });
  }

  test("lagrer redigert vedlegg før brevet attesteres", async ({ page }) => {
    await setupVedlegg(page);
    const hendelser: string[] = [];

    await page.route(VEDLEGG_URL, async (route) => {
      if (route.request().method() !== "PUT") return route.fulfill({ json: vedlegg });
      hendelser.push("vedlegg-lagring");
      return route.fulfill({ json: route.request().postDataJSON().redigertVedlegg });
    });
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?frigiReservasjon=true", (route) => {
      hendelser.push("attestering");
      const body = route.request().postDataJSON();
      return route.fulfill({ json: { ...defaultBrev, ...body } });
    });

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Attestant Testesen");
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await page.getByText(VEDLEGG_TEKST).click();
    await page.locator(":focus").pressSequentially(" Endret.");

    await page.getByRole("button", { name: "Fortsett" }).click();

    await expect(page).toHaveURL(/\/attester\/1\/forhandsvisning/, { timeout: 15_000 });
    expect(hendelser).toEqual(["vedlegg-lagring", "attestering"]);
  });

  test("viser manglende underskrift når Fortsett klikkes fra vedlegg", async ({ page }) => {
    await setupVedlegg(page);
    await page.route(VEDLEGG_URL, (route) => route.fulfill({ json: vedlegg }));

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await page.getByRole("button", { name: "Fortsett" }).click();

    await expect(page.getByRole("tab", { name: "Brevmal" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText("Underskrift må oppgis")).toBeVisible();
  });

  test("attestanten kan ikke tilbakestille brevet eller vedlegget", async ({ page }) => {
    await setupVedlegg(page);
    await page.route(VEDLEGG_URL, (route) => route.fulfill({ json: vedlegg }));

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await expect(page.getByTestId("tilbakestill-mal-button")).toBeHidden();

    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await expect(page.getByText(VEDLEGG_TEKST)).toBeVisible();
    await expect(page.getByRole("button", { name: "Tilbakestill vedlegg" })).toBeHidden();
    await expect(page.getByTestId("tilbakestill-mal-button")).toBeHidden();
  });

  test("henter ferskt innhold når attestanten åpner vedlegget på nytt", async ({ page }) => {
    await setupVedlegg(page);
    const freshText = "Oppdatert vedleggstekst fra serveren.";
    let serverVedlegg = vedlegg;
    let hentinger = 0;
    await page.route(VEDLEGG_URL, (route) => {
      hentinger += 1;
      return route.fulfill({ json: serverVedlegg });
    });

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await expect(page.getByText(VEDLEGG_TEKST)).toBeVisible();

    await page.getByRole("tab", { name: "Brevmal" }).click();
    serverVedlegg = {
      ...vedlegg,
      blocks: [{ ...vedlegg.blocks[0], content: [{ ...vedlegg.blocks[0].content[0], text: freshText }] }],
    };
    await page.getByRole("tab", { name: "Vedlegg" }).click();

    await expect.poll(() => hentinger).toBe(2);
    await expect(page.getByText(freshText)).toBeVisible();
    await expect(page.getByText(VEDLEGG_TEKST)).toBeHidden();
  });

  test("attesterer ikke når redigert vedlegg ikke kan lagres", async ({ page }) => {
    await setupVedlegg(page);
    let attesteringer = 0;

    await page.route(VEDLEGG_URL, (route) =>
      route.request().method() === "PUT"
        ? route.fulfill({ status: 500, json: "Lagring feilet" })
        : route.fulfill({ json: vedlegg }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?frigiReservasjon=true", (route) => {
      attesteringer += 1;
      return route.fulfill({ json: defaultBrev });
    });

    await page.goto("/saksnummer/123456/attester/1/redigering");
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Attestant Testesen");
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await page.getByText(VEDLEGG_TEKST).click();
    await page.locator(":focus").pressSequentially(" Endret.");

    await page.getByRole("button", { name: "Fortsett" }).click();

    await expect(page.getByText("Klarte ikke lagre")).toBeVisible();
    await expect(page).toHaveURL(/\/attester\/1\/redigering/);
    expect(attesteringer).toBe(0);
  });

  test("Blokkerer redigering om brev er reservert av noen andre", async ({ page }) => {
    await page.goto("/saksnummer/123456/attester/1/redigering");

    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) => {
      return route.fulfill({
        path: "test/e2e/fixtures/brevreservasjon_opptatt.json",
        contentType: "application/json",
      });
    });
    await page.waitForResponse((r) => r.url().includes("/brev/1/reservasjon"));

    await expect(page.getByText("Brevet er utilgjengelig for deg fordi Hugo Weaving har brevet åpent.")).toBeVisible();
    await expect(page.getByText("Nei, gå til brevbehandler")).toBeVisible();
    await page.getByText("Nei, gå til brevbehandler").click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\?enhetsId=0001/);
  });

  test("Gjenoppta redigering", async ({ page }) => {
    await page.goto("/saksnummer/123456/attester/1/redigering");

    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) => {
      return route.fulfill({
        path: "test/e2e/fixtures/brevreservasjon_opptatt.json",
        contentType: "application/json",
      });
    });
    await page.waitForResponse((r) => r.url().includes("/brev/1/reservasjon"));

    await expect(page.getByText("Brevet er utilgjengelig for deg fordi Hugo Weaving har brevet åpent.")).toBeVisible();

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          path: "test/e2e/fixtures/brevResponse_ny_hash.json",
          contentType: "application/json",
        });
      }
      return route.fallback();
    });
    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) => {
      return route.fulfill({
        path: "test/e2e/fixtures/brevreservasjon_ny_hash.json",
        contentType: "application/json",
      });
    });

    const reopenResponsePromise = page.waitForResponse((r) => r.url().includes("/attestering?reserver=true"));
    await page.getByText("Ja, åpne på nytt").click();
    await reopenResponsePromise;

    await expect(page.getByText("Informasjon om saksbehandlingstiden vår med ny hash")).toBeVisible();
  });
});
