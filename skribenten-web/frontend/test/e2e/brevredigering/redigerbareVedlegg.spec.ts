import fs from "node:fs";
import path from "node:path";

import { expect, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";

const brevResponse = JSON.parse(fs.readFileSync(path.resolve("test/e2e/fixtures/brevResponse.json"), "utf-8"));

const VEDLEGG_ID = "vedlegg-om-alderspensjon";
const VEDLEGG_TITTEL = "Opplysninger om alderspensjon";
const VEDLEGG_BROEDTEKST = "Vedleggsteksten som saksbehandler kan redigere.";
const ANNET_VEDLEGG_ID = "vedlegg-om-bankopplysninger";
const ANNET_VEDLEGG_TITTEL = "Bankopplysninger";
const ANNET_VEDLEGG_BROEDTEKST = "Bankopplysningene vi har om deg.";
/** Speiler AUTOSAVE_TIMER i src, slik at ventetidene her dekker en hel debounce-runde. */
const AUTOSAVE_DEBOUNCE_MS = 5000;

const VEDLEGGLISTE_URL = "**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg";
const vedleggUrl = (vedleggId: string) => `${VEDLEGGLISTE_URL}/${vedleggId}`;

const literal = (text: string, id: number) => ({
  type: "LITERAL",
  id: id,
  text: text,
  editedText: null,
  tags: [],
});

const lagVedlegg = (tittel: string, broedtekst: string, idBase: number) => ({
  includeSakspart: false,
  title: { text: [literal(tittel, idBase)], deletedContent: [] },
  deletedBlocks: [],
  blocks: [
    {
      id: idBase + 1,
      type: "PARAGRAPH",
      editable: true,
      deletedContent: [],
      content: [literal(broedtekst, idBase + 2)],
    },
  ],
});

const vedlegg = lagVedlegg(VEDLEGG_TITTEL, VEDLEGG_BROEDTEKST, 900);
const annetVedlegg = lagVedlegg(ANNET_VEDLEGG_TITTEL, ANNET_VEDLEGG_BROEDTEKST, 920);

/** Åpner vedlegget og gjør en endring i brødteksten, uten å vente på autolagringen. */
const endreVedlegg = async (page: import("@playwright/test").Page, tekst: string) => {
  await page.getByText(VEDLEGG_BROEDTEKST).click();
  await page.locator(":focus").pressSequentially(tekst);
};

test.describe("Redigerbare vedlegg", () => {
  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevResponse.json", contentType: "application/json" }),
    );
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" }),
    );
    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/brevreservasjon.json", contentType: "application/json" }),
    );

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg", (route) =>
      route.fulfill({ json: [{ vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL }] }),
    );
    await page.route(`**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg/${VEDLEGG_ID}`, (route) =>
      route.fulfill({ json: vedlegg }),
    );
  });

  test.describe("avsnitt som ikke finnes i malen", () => {
    const utfyltBrev = {
      ...brevResponse,
      saksbehandlerValg: {
        ...brevResponse.saksbehandlerValg,
        ettEllerIngenAvMangeAlternativer: "RULLEKAKE",
      },
    };
    const markertVedlegg = {
      ...vedlegg,
      blocks: vedlegg.blocks.map((block) => ({
        ...block,
        decision: { type: "MISSING_FROM_RENDERED", status: "PENDING" },
      })),
    };

    test.beforeEach(async ({ page }) => {
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: utfyltBrev }),
      );
      let lagretVedlegg = structuredClone(markertVedlegg);
      await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
        if (route.request().method() === "PUT") {
          lagretVedlegg = route.request().postDataJSON().redigertVedlegg;
        }
        return route.fulfill({ json: lagretVedlegg });
      });
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=true", (route) =>
        route.fulfill({ json: utfyltBrev }),
      );
    });

    test("henter og varsler om duplikate avsnitt i vedlegg som ikke er åpnet", async ({ page }) => {
      let hentinger = 0;
      await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
        hentinger += 1;
        return route.fulfill({ json: markertVedlegg });
      });
      await page.goto("/saksnummer/123456/brev/1");
      await expect(page.getByRole("tab", { name: "Brevmal" })).toHaveAttribute("aria-selected", "true");
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 1 avsnitt");
      expect(hentinger).toBe(1);
    });

    test("teller duplikate avsnitt i flere vedlegg som er åpnet", async ({ page }) => {
      await page.route(VEDLEGGLISTE_URL, (route) =>
        route.fulfill({
          json: [
            { vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL },
            { vedleggId: ANNET_VEDLEGG_ID, tittel: ANNET_VEDLEGG_TITTEL },
          ],
        }),
      );
      await page.route(vedleggUrl(ANNET_VEDLEGG_ID), (route) =>
        route.fulfill({
          json: {
            ...annetVedlegg,
            blocks: annetVedlegg.blocks.map((block) => ({
              ...block,
              decision: { type: "MISSING_FROM_RENDERED", status: "PENDING" },
            })),
          },
        }),
      );
      await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
      await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
      await page.getByRole("region", { name: ANNET_VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }).click();
      await expect(page.getByText(ANNET_VEDLEGG_BROEDTEKST)).toBeVisible();
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 2 avsnitt");
    });

    test("kontrollerer lastede vedlegg uten nye nettverkskall ved klikk på Fortsett", async ({ page }) => {
      await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
      await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
      let hentinger = 0;
      for (const url of [VEDLEGGLISTE_URL, vedleggUrl(VEDLEGG_ID)]) {
        await page.route(url, (route) => {
          hentinger += 1;
          return route.fulfill({ status: 500, json: "Uff" });
        });
      }
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 1 avsnitt");
      expect(hentinger).toBe(0);
    });

    for (const missingInRendered of [true, false]) {
      test(`bruker lokalt antall for lukket vedlegg med missingInRendered=${missingInRendered}`, async ({ page }) => {
        let serverVedlegg = missingInRendered ? markertVedlegg : vedlegg;
        await page.route(vedleggUrl(VEDLEGG_ID), (route) => route.fulfill({ json: serverVedlegg }));
        await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
        await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
        await page.getByRole("tab", { name: "Brevmal" }).click();
        serverVedlegg = missingInRendered ? vedlegg : markertVedlegg;
        await page.getByRole("button", { name: "Fortsett", exact: true }).click();

        if (missingInRendered) {
          await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 1 avsnitt");
        } else {
          await expect(page).toHaveURL(/brevbehandler/);
          await expect(page.getByRole("dialog")).toBeHidden();
        }
      });
    }

    test("varsler om nye duplikate avsnitt i vedlegg etter tilbakestilling av brevmalen", async ({ page }) => {
      let serverVedlegg = vedlegg;
      await page.route(vedleggUrl(VEDLEGG_ID), (route) => route.fulfill({ json: serverVedlegg }));
      await page.route("**/bff/skribenten-backend/brev/1/tilbakestill", (route) => {
        serverVedlegg = markertVedlegg;
        return route.fulfill({ json: utfyltBrev });
      });

      await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
      await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
      await expect(page.getByRole("button", { name: "Behold", exact: true })).toBeHidden();
      await page.getByRole("tab", { name: "Brevmal" }).click();
      await page.getByTestId("tilbakestill-mal-button").click();
      await page.getByRole("button", { name: "Ja, tilbakestill malen" }).click();
      await expect(page.getByRole("dialog")).toBeHidden();
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 1 avsnitt");
    });

    test("varsler saksbehandler om duplikate avsnitt i vedlegg ved klikk på Fortsett", async ({ page }) => {
      await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
      await expect(page.getByRole("button", { name: "Behold", exact: true })).toBeVisible();

      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 1 avsnitt");
      await page.getByRole("button", { name: "Bli her" }).click();

      await page.getByRole("tab", { name: "Brevmal" }).click();
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 1 avsnitt");
      await page.getByRole("button", { name: "Fortsett til brevbehandler" }).click();
      await expect(page).toHaveURL(/brevbehandler/);
    });

    test("teller avsnitt i både brev og vedlegg", async ({ page }) => {
      const markertBrev = structuredClone(utfyltBrev);
      markertBrev.redigertBrev.blocks[0].decision = { type: "MISSING_FROM_RENDERED", status: "PENDING" };
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: markertBrev }),
      );

      await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
      await expect(page.getByRole("button", { name: "Behold", exact: true })).toBeVisible();
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await expect(page.getByRole("dialog")).toContainText("Du må velge om du vil beholde eller slette 2 avsnitt");
    });

    for (const handling of ["Behold", "Slett"]) {
      test(`${handling} fjerner vedleggsvarselet uten å vente på autolagring`, async ({ page }) => {
        await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
        await page.getByRole("button", { name: handling, exact: true }).click();
        await expect(page.locator(".missing-in-rendered-block")).toHaveCount(0);
        await page.getByRole("button", { name: "Fortsett", exact: true }).click();

        await expect(page).toHaveURL(/brevbehandler/);
        await expect(page.getByRole("dialog")).toBeHidden();
      });
    }

    test("attestant ser verken markering, Behold, Slett eller avsnittsvarsel", async ({ page }) => {
      const attestantBrev = structuredClone(utfyltBrev);
      attestantBrev.redigertBrev.blocks[0].decision = { type: "MISSING_FROM_RENDERED", status: "PENDING" };
      attestantBrev.redigertBrev.signatur.attesterendeSaksbehandlerNavn = "Attestant";
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) =>
        route.fulfill({ json: attestantBrev }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigerbareVedlegg", (route) =>
        route.fulfill({ json: [{ vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL }] }),
      );
      await page.route(
        `**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigerbareVedlegg/${VEDLEGG_ID}`,
        (route) => route.fulfill({ json: markertVedlegg }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?frigiReservasjon=true", (route) =>
        route.fulfill({ json: attestantBrev }),
      );
      await page.route(
        "**/bff/skribenten-backend/sak/123456/brev/1/attestering/redigertBrev?frigiReservasjon=*",
        (route) => route.fulfill({ json: { ...attestantBrev, redigertBrev: route.request().postDataJSON() } }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering/pdf", (route) =>
        route.fulfill({ path: "test/e2e/fixtures/helloWorldPdf.txt", contentType: "application/json" }),
      );

      await page.goto(`/saksnummer/123456/attester/1/redigering?vedlegg=${VEDLEGG_ID}`);
      await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
      await expect(page.locator(".missing-in-rendered-block")).toHaveCount(0);
      await expect(page.getByRole("button", { name: "Behold", exact: true })).toBeHidden();
      await expect(page.getByRole("button", { name: "Slett", exact: true })).toBeHidden();
      await page.getByRole("tab", { name: "Brevmal" }).click();
      await expect(page.locator(".missing-in-rendered-block")).toHaveCount(0);
      await expect(page.getByRole("button", { name: "Behold", exact: true })).toBeHidden();
      await expect(page.getByRole("button", { name: "Slett", exact: true })).toBeHidden();
      await page.getByRole("textbox", { name: "Underskrift" }).fill("Attestant");
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();

      await expect(page).toHaveURL(/attester\/1\/forhandsvisning/);
      await expect(page.getByRole("dialog")).toBeHidden();
    });
  });

  test.describe("vedlegg som slutter med en tabell", () => {
    const celle = (tekst: string, id: number) => ({ id, text: [literal(tekst, id + 1)], deletedContent: [] });
    const vedleggMedTabellSist = {
      ...vedlegg,
      blocks: [
        ...vedlegg.blocks,
        {
          id: 950,
          type: "PARAGRAPH",
          editable: true,
          deletedContent: [],
          content: [
            {
              type: "TABLE",
              id: 951,
              deletedRows: [],
              header: {
                id: 952,
                colSpec: [{ id: 953, alignment: "LEFT", span: 1, headerContent: celle("Topp", 954) }],
              },
              rows: [{ id: 956, cells: [celle("Celle", 957)] }],
            },
          ],
        },
      ],
    };

    for (const [hvordan, kommUnder] of [
      [
        "ArrowDown fra siste rad",
        async (page: import("@playwright/test").Page) => {
          await page.getByText("Celle", { exact: true }).click();
          await page.keyboard.press("ArrowDown");
        },
      ],
      [
        "klikk under tabellen",
        async (page: import("@playwright/test").Page) => {
          const tabell = (await page.getByTestId("letter-table").boundingBox())!;
          await page.mouse.click(tabell.x + 40, tabell.y + tabell.height + 12);
        },
      ],
    ] as const) {
      test(`${hvordan} gir en linje å skrive på`, async ({ page }) => {
        await page.route(vedleggUrl(VEDLEGG_ID), (route) => route.fulfill({ json: vedleggMedTabellSist }));
        await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
        await expect(page.getByText("Celle", { exact: true })).toBeVisible();

        await kommUnder(page);
        await page.keyboard.type("Etter tabellen");

        // The text is on its own line directly after the table, not in the table or the text above it.
        await expect(page.locator(".editor-surface > .PARAGRAPH").last().locator(":scope > [data-literal]")).toHaveText(
          "Etter tabellen",
        );
        await expect(page.getByText(VEDLEGG_BROEDTEKST, { exact: true })).toBeVisible();
        await expect(page.getByTestId("letter-table").locator("td")).toHaveText("Celle");
      });
    }
  });

  test("åpner brevet på brevmal-fanen", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");

    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();
    await expect(page.getByRole("tab", { name: "Brevmal" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
  });

  test("viser ingen faner når brevet ikke har redigerbare vedlegg", async ({ page }) => {
    await page.route(VEDLEGGLISTE_URL, (route) => route.fulfill({ json: [] }));

    await page.goto("/saksnummer/123456/brev/1");

    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();
    await expect(page.getByRole("tab", { name: "Brevmal" })).toBeHidden();
    await expect(page.getByRole("tab", { name: "Vedlegg" })).toBeHidden();
  });

  test("viser feil i redigeringsfeltet når vedleggslisten ikke kan hentes", async ({ page }) => {
    await page.unroute(VEDLEGGLISTE_URL);
    await page.route(VEDLEGGLISTE_URL, (route) => route.fulfill({ status: 500, json: "Uff" }));

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);

    await expect(page.getByRole("heading", { name: "Klarte ikke å hente vedlegg" })).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeHidden();
    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}(?:\\?|$)`));
    await expect(page.getByRole("tab", { name: "Vedlegg" })).toHaveAttribute("aria-selected", "true");
  });

  test("åpner det første vedlegget i redigeringsfeltet når vedlegg-fanen velges", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();

    await page.getByRole("tab", { name: "Vedlegg" }).click();

    await expect(
      page.getByRole("region", { name: VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }),
    ).toHaveAttribute("aria-expanded", "true");
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeHidden();
    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}(?:\\?|$)`));
  });

  test("dyplenke åpner vedlegg-fanen og beholder vedlegget når vedtaksId legges til", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: { ...brevResponse, info: { ...brevResponse.info, vedtaksId: 123 } } }),
    );
    await page.goto(`/saksnummer/123456/brev/1/vedlegg/${VEDLEGG_ID}?enhetsId=4815`);

    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}\\?`));
    await expect(page).toHaveURL((url) => url.searchParams.get("vedtaksId") === '"123"');
    expect(page.url()).toContain("enhetsId=");
    await expect(page.getByRole("tab", { name: "Vedlegg" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
  });

  test("ukjent vedlegg i dyplenke går tilbake til brevet og brevmal-fanen", async ({ page }) => {
    await page.goto("/saksnummer/123456/brev/1?vedlegg=finnes-ikke");

    await expect(page).toHaveURL(/\/brev\/1$/);
    await expect(page.getByRole("tab", { name: "Brevmal" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
  });

  test("går tilbake til brevet når vedlegget lukkes", async ({ page }) => {
    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();

    await page.getByRole("region", { name: VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }).click();

    await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();
  });

  test("venter på brevets lagring før vedlegget åpnes og beholder brevteksten", async ({ page }) => {
    const response = Promise.withResolvers<void>();
    const started = Promise.withResolvers<void>();
    let lagretTekst = "";
    let releases = 0;
    await page.route("**/bff/skribenten-backend/brev/1/reservasjon", (route) => {
      if (route.request().method() === "DELETE") {
        releases++;
        return route.fulfill({ status: 204 });
      }
      return route.fulfill({
        json: { vellykket: true, reservertAv: { id: "Z990297", navn: "Saksbehandler" }, expiresIn: 600 },
      });
    });
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", async (route) => {
      const redigertBrev = route.request().postDataJSON();
      lagretTekst = JSON.stringify(redigertBrev);
      started.resolve();
      await response.promise;
      return route.fulfill({ json: { ...brevResponse, redigertBrev, redigertBrevHash: "ny-brevtekst" } });
    });
    await page.goto("/saksnummer/123456/brev/1");
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Ny saksbehandler");
    await page.getByRole("tab", { name: "Vedlegg", exact: true }).click();
    await started.promise;
    await expect(page.getByRole("tab", { name: "Brevmal" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
    expect(lagretTekst).toContain("Ny saksbehandler");
    response.resolve();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
    await page.getByRole("tab", { name: "Brevmal" }).click();
    await expect(page.getByRole("textbox", { name: "Underskrift" })).toHaveValue("Ny saksbehandler");
    expect(releases).toBe(0);
  });

  test("blir i brevet når lagring før åpning av vedlegg feiler", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", (route) =>
      route.fulfill({ status: 500, json: "Uff" }),
    );
    await page.goto("/saksnummer/123456/brev/1");
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Ny saksbehandler");
    await page.getByRole("tab", { name: "Vedlegg", exact: true }).click();
    await expect(page.getByText("Klarte ikke lagre")).toBeVisible();
    await expect(page.getByRole("tab", { name: "Brevmal" })).toHaveAttribute("aria-selected", "true");
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
    await expect(page.getByRole("textbox", { name: "Underskrift" })).toHaveValue("Ny saksbehandler");
  });

  test("autolagrer en endring i vedlegget én gang", async ({ page }) => {
    const lagringer: string[] = [];
    await page.route(`**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg/${VEDLEGG_ID}`, (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const lagret = route.request().postDataJSON().redigertVedlegg;
      lagringer.push(JSON.stringify(lagret));
      return route.fulfill({ json: lagret });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await page.getByText(VEDLEGG_BROEDTEKST).click();
    await page.locator(":focus").pressSequentially(" endret!");

    await expect(page.getByText("Lagret")).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText("Klarte ikke lagre")).toBeHidden();
    expect(lagringer).toHaveLength(1);
    expect(lagringer[0]).toContain("endret!");

    await page.waitForTimeout(AUTOSAVE_DEBOUNCE_MS + 2000);
    expect(lagringer).toHaveLength(1);
  });

  test("viser innhold som backend merger inn ved lagring", async ({ page }) => {
    const NY_TEKST_FRA_MAL = "Nytt innhold fra oppdatert vedleggsmal.";
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const lagret = route.request().postDataJSON().redigertVedlegg;
      return route.fulfill({
        json: {
          ...lagret,
          blocks: [
            ...lagret.blocks,
            {
              id: 950,
              type: "PARAGRAPH",
              editable: true,
              deletedContent: [],
              content: [literal(NY_TEKST_FRA_MAL, 951)],
            },
          ],
        },
      });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");

    await expect(page.getByText("Lagret")).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText(NY_TEKST_FRA_MAL)).toBeVisible();
  });

  test("bevarer angrehistorikk når backend returnerer null for utelatte felter", async ({ page }) => {
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const lagret = route.request().postDataJSON().redigertVedlegg;
      return route.fulfill({ json: { ...lagret, parentId: null } });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");

    await expect(page.getByText("Lagret")).toBeVisible({ timeout: 15_000 });
    await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeEnabled();
    await page.getByRole("button", { name: "Angre (Undo)" }).click();
    await expect(page.getByText(VEDLEGG_BROEDTEKST, { exact: true })).toBeVisible();
  });

  test("prøver ikke samme lagring på nytt i det uendelige når lagring feiler", async ({ page }) => {
    let forsoek = 0;
    await page.route(`**/bff/skribenten-backend/sak/123456/brev/1/redigerbareVedlegg/${VEDLEGG_ID}`, (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      forsoek += 1;
      return route.fulfill({ status: 500, json: "Uff" });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await page.getByText(VEDLEGG_BROEDTEKST).click();
    await page.locator(":focus").pressSequentially(" endret!");

    await expect(page.getByText("Klarte ikke lagre")).toBeVisible({ timeout: 15_000 });
    await page.waitForTimeout(AUTOSAVE_DEBOUNCE_MS + 2000);
    expect(forsoek).toBe(1);
  });

  test("lagrer nyere endringer selv om en tidligere lagring feilet", async ({ page }) => {
    const forsoek: string[] = [];
    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const redigertVedlegg = route.request().postDataJSON().redigertVedlegg;
      forsoek.push(JSON.stringify(redigertVedlegg));
      if (forsoek.length === 1) {
        // Hold den første lagringen åpen slik at saksbehandler rekker å skrive mer, og la den feile.
        await new Promise((resolve) => setTimeout(resolve, 3000));
        return route.fulfill({ status: 500, json: "Uff" });
      }
      return route.fulfill({ json: redigertVedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " AAA");

    await expect.poll(() => forsoek.length, { timeout: 15_000 }).toBe(1);
    await page.locator(":focus").pressSequentially("BBB");

    await expect.poll(() => forsoek.length, { timeout: 20_000 }).toBe(2);
    expect(forsoek[1]).toContain("AAABBB");
  });

  test("lagrer vedlegget før Fortsett lagrer brevet og frigir reservasjonen", async ({ page }) => {
    const hendelser: string[] = [];

    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      hendelser.push("vedlegg-lagring-start");
      await new Promise((resolve) => setTimeout(resolve, 1000));
      hendelser.push("vedlegg-lagring-slutt");
      return route.fulfill({ json: route.request().postDataJSON().redigertVedlegg });
    });

    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && !url.search.includes("reserver"),
      (route) => {
        if (route.request().method() !== "PUT") {
          return route.fallback();
        }
        hendelser.push("brev-lagring");
        return route.fulfill({ json: brevResponse });
      },
    );

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");

    // Klikk Fortsett med én gang, altså før autolagringens debounce har løpt ut.
    await page.getByText("Fortsett", { exact: true }).click();
    // Brevet kan kreve en bekreftelse i varselmodalen først, avhengig av innholdet i fixturen.
    const bekreftIModal = page.getByText("Fortsett til brevbehandler");
    await bekreftIModal
      .waitFor({ state: "visible", timeout: 1000 })
      .then(() => bekreftIModal.click())
      .catch(() => undefined);

    await expect(page).toHaveURL(/brevbehandler/, { timeout: 20_000 });
    expect(hendelser).toEqual(["vedlegg-lagring-start", "vedlegg-lagring-slutt", "brev-lagring"]);
  });

  test("lagrer endringer skrevet mens Fortsett-lagringen pågår før brevet lagres", async ({ page }) => {
    const lagringer: string[] = [];
    const hendelser: string[] = [];
    const firstSave = Promise.withResolvers<void>();

    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const redigertVedlegg = route.request().postDataJSON().redigertVedlegg;
      lagringer.push(JSON.stringify(redigertVedlegg));
      hendelser.push(`vedlegg-${lagringer.length}`);
      if (lagringer.length === 1) await firstSave.promise;
      return route.fulfill({ json: redigertVedlegg });
    });

    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && !url.search.includes("reserver"),
      (route) => {
        if (route.request().method() !== "PUT") {
          return route.fallback();
        }
        hendelser.push("brev-lagring");
        return route.fulfill({ json: brevResponse });
      },
    );

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " AAA");
    await page.getByText("Fortsett", { exact: true }).click();
    const bekreftIModal = page.getByText("Fortsett til brevbehandler");
    await bekreftIModal
      .waitFor({ state: "visible", timeout: 1000 })
      .then(() => bekreftIModal.click())
      .catch(() => undefined);

    await expect.poll(() => lagringer.length, { timeout: 10_000 }).toBe(1);
    const redigerbarTekst = page.locator("[data-literal]", { hasText: "AAA" });
    try {
      await redigerbarTekst.click();
      await page.keyboard.press("End");
      await page.keyboard.type("BBB");
    } finally {
      firstSave.resolve();
    }

    await expect(page).toHaveURL(/brevbehandler/, { timeout: 20_000 });
    expect(lagringer).toHaveLength(2);
    expect(lagringer[0]).toContain("AAA");
    expect(lagringer[0]).not.toContain("BBB");
    expect(lagringer[1]).toContain("AAA");
    expect(lagringer[1]).toContain("BBB");
    expect(hendelser).toEqual(["vedlegg-1", "vedlegg-2", "brev-lagring"]);
  });

  test("Fortsett lagrer ikke brevet når vedlegget ikke lot seg lagre", async ({ page }) => {
    let brevLagret = false;
    let lagringsforsoek = 0;

    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      lagringsforsoek += 1;
      return route.fulfill({ status: 500, json: "Uff" });
    });
    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && !url.search.includes("reserver"),
      (route) => {
        if (route.request().method() !== "PUT") {
          return route.fallback();
        }
        brevLagret = true;
        return route.fulfill({ json: brevResponse });
      },
    );

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");

    // La autolagringen feile først: da må Fortsett prøve på nytt i stedet for å tro at alt er lagret.
    await expect(page.getByText("Klarte ikke lagre")).toBeVisible({ timeout: 15_000 });
    expect(lagringsforsoek).toBe(1);

    await page.getByText("Fortsett", { exact: true }).click();
    const bekreftIModal = page.getByText("Fortsett til brevbehandler");
    await bekreftIModal
      .waitFor({ state: "visible", timeout: 1000 })
      .then(() => bekreftIModal.click())
      .catch(() => undefined);

    await expect.poll(() => lagringsforsoek, { timeout: 10_000 }).toBe(2);
    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}(?:\\?|$)`));
    expect(brevLagret).toBe(false);
  });

  test("lagrer vedlegget før saksbehandler går tilbake til brevvelger", async ({ page }) => {
    const hendelser: string[] = [];
    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      hendelser.push("lagring-start");
      await new Promise((resolve) => setTimeout(resolve, 1000));
      hendelser.push("lagring-slutt");
      return route.fulfill({ json: route.request().postDataJSON().redigertVedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");
    await page.getByRole("button", { name: "Tilbake til brevvelger" }).click();

    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevvelger/, { timeout: 15_000 });
    expect(hendelser).toEqual(["lagring-start", "lagring-slutt"]);
  });

  test("blir i vedlegget når lagring før tilbake til brevvelger feiler", async ({ page }) => {
    let lagringsforsoek = 0;
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      lagringsforsoek += 1;
      return route.fulfill({ status: 500, json: "Uff" });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");
    await page.getByRole("button", { name: "Tilbake til brevvelger" }).click();

    await expect(page.getByText("Klarte ikke lagre")).toBeVisible();
    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}(?:\\?|$)`));
    expect(lagringsforsoek).toBe(1);
  });

  test("lagrer vedlegget nøyaktig én gang når saksbehandler bytter til et annet vedlegg", async ({ page }) => {
    const lagringer: string[] = [];
    await page.route(VEDLEGGLISTE_URL, (route) =>
      route.fulfill({
        json: [
          { vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL },
          { vedleggId: ANNET_VEDLEGG_ID, tittel: ANNET_VEDLEGG_TITTEL },
        ],
      }),
    );
    await page.route(vedleggUrl(ANNET_VEDLEGG_ID), (route) => route.fulfill({ json: annetVedlegg }));
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const redigertVedlegg = route.request().postDataJSON().redigertVedlegg;
      lagringer.push(JSON.stringify(redigertVedlegg));
      return route.fulfill({ json: redigertVedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");

    // Bytt vedlegg før debouncen har løpt ut.
    await page.getByRole("region", { name: ANNET_VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }).click();
    await expect(page.getByText(ANNET_VEDLEGG_BROEDTEKST)).toBeVisible();

    await expect.poll(() => lagringer.length, { timeout: 15_000 }).toBe(1);
    expect(lagringer[0]).toContain("endret!");

    await page.waitForTimeout(AUTOSAVE_DEBOUNCE_MS + 2000);
    expect(lagringer).toHaveLength(1);
  });

  test("blir i vedlegget når lagring før dokumentbytte feiler", async ({ page }) => {
    let lagringsforsoek = 0;
    await page.route(VEDLEGGLISTE_URL, (route) =>
      route.fulfill({
        json: [
          { vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL },
          { vedleggId: ANNET_VEDLEGG_ID, tittel: ANNET_VEDLEGG_TITTEL },
        ],
      }),
    );
    await page.route(vedleggUrl(ANNET_VEDLEGG_ID), (route) => route.fulfill({ json: annetVedlegg }));
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      lagringsforsoek += 1;
      return route.fulfill({ status: 500, json: "Uff" });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");
    await page.getByRole("region", { name: ANNET_VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }).click();

    await expect(page.getByText("Klarte ikke lagre")).toBeVisible();
    await expect(
      page.getByRole("region", { name: VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }),
    ).toHaveAttribute("aria-expanded", "true");
    await expect(page.getByText(ANNET_VEDLEGG_BROEDTEKST)).toBeHidden();
    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}(?:\\?|$)`));
    expect(lagringsforsoek).toBe(1);
  });

  test("tilbakestilling setter tittelen i vedleggslisten tilbake til malens", async ({ page }) => {
    const ENDRET_TITTEL = "Mine opplysninger";

    await page.route(VEDLEGGLISTE_URL, (route) =>
      route.fulfill({ json: [{ vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL }] }),
    );
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      const metode = route.request().method();
      // Tittelen i listen skal følge svaret fra backend, ikke en ny henting av listen.
      if (metode === "PUT") {
        const lagret = route.request().postDataJSON().redigertVedlegg;
        return route.fulfill({ json: { ...lagret, title: { ...lagret.title, text: [literal(ENDRET_TITTEL, 901)] } } });
      }
      if (metode === "DELETE") {
        return route.fulfill({ json: vedlegg });
      }
      return route.fulfill({ json: vedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");
    await expect(page.getByRole("region", { name: ENDRET_TITTEL })).toBeVisible({ timeout: 15_000 });
    await expect(page.getByTestId("tilbakestill-mal-button")).toBeHidden();

    await page
      .getByRole("region", { name: ENDRET_TITTEL })
      .getByRole("button", { name: "Tilbakestill vedlegg" })
      .click();
    await page.getByText("Ja, tilbakestill vedlegget").click();

    await expect(page.getByRole("region", { name: VEDLEGG_TITTEL })).toBeVisible();
  });

  test("tilbakestilling venter på en pågående lagring", async ({ page }) => {
    const hendelser: string[] = [];
    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      const metode = route.request().method();
      if (metode === "PUT") {
        hendelser.push("lagring-start");
        await new Promise((resolve) => setTimeout(resolve, 2000));
        hendelser.push("lagring-slutt");
        return route.fulfill({ json: route.request().postDataJSON().redigertVedlegg });
      }
      if (metode === "DELETE") {
        hendelser.push("tilbakestilling");
        return route.fulfill({ json: vedlegg });
      }
      return route.fulfill({ json: vedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");

    await expect.poll(() => hendelser.includes("lagring-start"), { timeout: 15_000 }).toBe(true);
    await page
      .getByRole("region", { name: VEDLEGG_TITTEL })
      .getByRole("button", { name: "Tilbakestill vedlegg" })
      .click();
    await page.getByText("Ja, tilbakestill vedlegget").click();

    await expect.poll(() => hendelser.includes("tilbakestilling"), { timeout: 15_000 }).toBe(true);
    expect(hendelser).toEqual(["lagring-start", "lagring-slutt", "tilbakestilling"]);
  });

  test("Fortsett stoppes når en pågående autolagring feiler", async ({ page }) => {
    const saveResponse = Promise.withResolvers<void>();
    let lagringsforsoek = 0;
    let brevLagringer = 0;
    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      if (route.request().method() !== "PUT") return route.fulfill({ json: vedlegg });
      lagringsforsoek += 1;
      await saveResponse.promise;
      return route.fulfill({ status: 500, json: "Uff" });
    });
    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && !url.search.includes("reserver"),
      (route) => {
        if (route.request().method() !== "PUT") return route.fallback();
        brevLagringer += 1;
        return route.fulfill({ json: brevResponse });
      },
    );

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " endret!");
    await expect.poll(() => lagringsforsoek, { timeout: 15_000 }).toBe(1);
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    const bekreft = page.getByText("Fortsett til brevbehandler");
    await bekreft
      .waitFor({ state: "visible", timeout: 1000 })
      .then(() => bekreft.click())
      .catch(() => undefined);
    saveResponse.resolve();

    await expect(page.getByText("Klarte ikke lagre")).toBeVisible();
    await expect(page).toHaveURL(new RegExp(`/vedlegg/${VEDLEGG_ID}(?:\\?|$)`));
    expect(brevLagringer).toBe(0);
    expect(lagringsforsoek).toBe(1);

    await page.route(vedleggUrl(VEDLEGG_ID), (route) =>
      route.fulfill({ json: route.request().postDataJSON().redigertVedlegg }),
    );
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await bekreft
      .waitFor({ state: "visible", timeout: 1000 })
      .then(() => bekreft.click())
      .catch(() => undefined);
    await expect(page).toHaveURL(/brevbehandler/);
    expect(brevLagringer).toBe(1);
  });

  test("viser oppdatert serverinnhold når et vedlegg åpnes på nytt", async ({ page }) => {
    const freshText = "Oppdatert innhold fra serveren.";
    let serverVedlegg = vedlegg;
    let hentinger = 0;
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      hentinger += 1;
      return route.fulfill({ json: serverVedlegg });
    });
    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
    await page.getByRole("tab", { name: "Brevmal" }).click();
    await expect(page).toHaveURL(/\/brev\/1$/);
    serverVedlegg = lagVedlegg(VEDLEGG_TITTEL, freshText, 900);
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await expect.poll(() => hentinger).toBe(2);
    await expect(page.getByText(freshText)).toBeVisible();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
  });

  test("viser oppdatert serverinnhold ved direkte bytte A -> B -> A, uten å gå via Brevmal", async ({ page }) => {
    const freshText = "Oppdatert innhold fra serveren, ved direkte bytte.";
    let serverVedlegg = vedlegg;
    let hentinger = 0;
    await page.route(VEDLEGGLISTE_URL, (route) =>
      route.fulfill({
        json: [
          { vedleggId: VEDLEGG_ID, tittel: VEDLEGG_TITTEL },
          { vedleggId: ANNET_VEDLEGG_ID, tittel: ANNET_VEDLEGG_TITTEL },
        ],
      }),
    );
    await page.route(vedleggUrl(ANNET_VEDLEGG_ID), (route) => route.fulfill({ json: annetVedlegg }));
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      hentinger += 1;
      return route.fulfill({ json: serverVedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();

    // Bytt direkte til det andre vedlegget, uten å gå via Brevmal.
    await page.getByRole("region", { name: ANNET_VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }).click();
    await expect(page.getByText(ANNET_VEDLEGG_BROEDTEKST)).toBeVisible();

    // Innholdet på serveren endres mens det andre vedlegget vises.
    serverVedlegg = lagVedlegg(VEDLEGG_TITTEL, freshText, 900);

    // Bytt direkte tilbake til det første vedlegget - dette må reaktivere det og hente ferskt innhold,
    // ikke gjenbruke det som allerede var hentet.
    await page.getByRole("region", { name: VEDLEGG_TITTEL }).getByRole("button", { name: "Vis mer" }).click();
    await expect.poll(() => hentinger).toBe(2);
    await expect(page.getByText(freshText)).toBeVisible();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
  });

  test("blokkerer redigering mens en sen reaktivering av vedlegget venter på ferskt innhold", async ({ page }) => {
    const refetchResponse = Promise.withResolvers<void>();
    let hentinger = 0;
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      hentinger += 1;
      if (hentinger === 1) return route.fulfill({ json: vedlegg });
      // Den andre hentingen (etter Brevmal -> Vedlegg) holdes bevisst åpen for å bekrefte at
      // brukeren ikke kan redigere det gamle innholdet mens den ferske hentingen pågår.
      return refetchResponse.promise.then(() =>
        route.fulfill({ json: lagVedlegg(VEDLEGG_TITTEL, "Endret servertekst", 900) }),
      );
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
    await page.getByRole("tab", { name: "Brevmal" }).click();
    await expect(page).toHaveURL(/\/brev\/1$/);
    await page.getByRole("tab", { name: "Vedlegg" }).click();

    // Verken det gamle eller det nye innholdet er redigerbart mens hentingen for denne
    // reaktiveringen fortsatt pågår - det vises kun en laster.
    await expect(page.getByRole("heading", { name: "Henter vedlegg..." })).toBeVisible();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
    await expect(page.getByText("Endret servertekst")).toBeHidden();

    refetchResponse.resolve();

    await expect(page.getByText("Endret servertekst")).toBeVisible();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
  });

  test("viser feilmelding når en reaktivering feiler, selv om innholdet ligger i cachen fra før", async ({ page }) => {
    let hentinger = 0;
    let slippAndreHenting: () => void = () => {};
    const andreHentingErSluppet = new Promise<void>((resolve) => {
      slippAndreHenting = resolve;
    });
    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      hentinger += 1;
      // Første aktivering lykkes og legger innholdet i cachen. Reaktiveringen henger, og feiler så.
      if (hentinger === 1) return route.fulfill({ json: vedlegg });
      await andreHentingErSluppet;
      return route.fulfill({ status: 500, json: "Uff" });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();

    await page.getByRole("tab", { name: "Brevmal" }).click();
    await expect(page).toHaveURL(/\/brev\/1$/);
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await expect.poll(() => hentinger).toBe(2);

    // Mens reaktiveringen pågår må det cachede innholdet holdes tilbake, ikke vises som redigerbart.
    await expect(page.getByRole("heading", { name: "Henter vedlegg..." })).toBeVisible();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();

    // Når hentingen så feiler, ender vi på feilmeldingen - ikke på en evig laster eller cachet innhold.
    slippAndreHenting();
    await expect(page.getByRole("heading", { name: "Klarte ikke å hente vedlegget" })).toBeVisible({
      timeout: 15_000,
    });
    await expect(page.getByRole("heading", { name: "Henter vedlegg..." })).toBeHidden();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();
  });

  test("sender includeSakspart uendret ved gjentatte lagringer og etter en reaktivering", async ({ page }) => {
    // includeSakspart er metadata editoren aldri rører, men som må følge med på hver lagring.
    const vedleggMedSakspart = { ...vedlegg, includeSakspart: true };
    const sendteFlagg: unknown[] = [];
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      if (route.request().method() !== "PUT") return route.fulfill({ json: vedleggMedSakspart });
      const sendt = route.request().postDataJSON().redigertVedlegg;
      sendteFlagg.push(sendt.includeSakspart);
      return route.fulfill({ json: sendt });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " AAA");
    await expect.poll(() => sendteFlagg.length, { timeout: 15_000 }).toBe(1);

    // Andre lagring i samme økt: verdien må komme fra økten, ikke fra et nytt oppslag.
    await page.locator(":focus").pressSequentially(" BBB");
    await expect.poll(() => sendteFlagg.length, { timeout: 15_000 }).toBe(2);

    await page.getByRole("tab", { name: "Brevmal" }).click();
    await page.getByRole("tab", { name: "Vedlegg" }).click();
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
    await endreVedlegg(page, " CCC");
    await expect.poll(() => sendteFlagg.length, { timeout: 15_000 }).toBe(3);

    expect(sendteFlagg).toEqual([true, true, true]);
  });

  test("viser feilmelding når henting av selve vedlegget feiler, og lar brukeren prøve på nytt", async ({ page }) => {
    let forsok = 0;
    await page.route(vedleggUrl(VEDLEGG_ID), (route) => {
      forsok += 1;
      if (forsok === 1) return route.fulfill({ status: 500, json: "Uff" });
      return route.fulfill({ json: vedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);

    // Feilen vises, og innholdet fra en tidligere (cachet) aktivering blir ikke gjort redigerbart.
    await expect(page.getByRole("heading", { name: "Klarte ikke å hente vedlegget" })).toBeVisible({
      timeout: 15_000,
    });
    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeHidden();

    // Brukeren forlater og går tilbake til vedlegget, som utløser et nytt forsøk og lykkes.
    await page.getByRole("tab", { name: "Brevmal" }).click();
    await expect(page).toHaveURL(/\/brev\/1$/);
    await page.getByRole("tab", { name: "Vedlegg" }).click();

    await expect(page.getByText(VEDLEGG_BROEDTEKST)).toBeVisible();
    expect(forsok).toBe(2);
  });

  test("starter ikke en ny lagring mens en lagring fortsatt pågår", async ({ page }) => {
    test.setTimeout(90_000);
    // Lengre enn debouncen, slik at neste autolagring blir klar mens den forrige fortsatt pågår.
    const TREG_LAGRING_MS = AUTOSAVE_DEBOUNCE_MS + 1500;
    const lagringer: string[] = [];
    let samtidige = 0;
    let maksSamtidige = 0;

    await page.route(vedleggUrl(VEDLEGG_ID), async (route) => {
      if (route.request().method() !== "PUT") {
        return route.fulfill({ json: vedlegg });
      }
      const redigertVedlegg = route.request().postDataJSON().redigertVedlegg;
      lagringer.push(JSON.stringify(redigertVedlegg));
      samtidige += 1;
      maksSamtidige = Math.max(maksSamtidige, samtidige);
      await new Promise((resolve) => setTimeout(resolve, TREG_LAGRING_MS));
      samtidige -= 1;
      return route.fulfill({ json: redigertVedlegg });
    });

    await page.goto(`/saksnummer/123456/brev/1?vedlegg=${VEDLEGG_ID}`);
    await endreVedlegg(page, " AAA");

    // Skriv videre så snart den trege lagringen er i gang.
    await expect.poll(() => lagringer.length, { timeout: 15_000 }).toBe(1);
    await page.locator(":focus").pressSequentially("BBB");

    await expect.poll(() => lagringer.length, { timeout: 30_000 }).toBe(2);
    await expect(page.getByText("Lagret")).toBeVisible({ timeout: 30_000 });

    expect(maksSamtidige).toBe(1);
    expect(lagringer[1]).toContain("AAABBB");
  });
});
