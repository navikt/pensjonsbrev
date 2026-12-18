import { expect, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";

test.describe("Brevredigering 422-feil fra Pesys", () => {
  for (const path of ["brev/1", "attester/1/redigering"]) {
    test(`venter på forsinket /info og beholder vedtaket fra ${path}`, async ({ page }) => {
      await setupSakStubs(page);
      const release = Promise.withResolvers<void>();
      await page.route("**/bff/skribenten-backend/brev/1/info", async (route) => {
        await release.promise;
        await route.fulfill({ json: { id: 1, vedtaksId: 999, status: { type: "Attestering" } } });
      });
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1{,/attestering}*", (route) =>
        route.fulfill({ status: 422, json: { tittel: "Kunne ikke hente brevdata", melding: "Vedtaket er endret." } }),
      );

      await page.goto(`/saksnummer/123456/${path}`);
      await expect(page.getByText("Henter brevopplysninger …")).toBeVisible();
      const navigation = page.getByRole("button", { name: /Gå til brevvelger|Gå til brevbehandler/ });
      await expect(navigation).toHaveCount(0);
      release.resolve();
      await expect(navigation).toHaveCount(2);
      await page.getByRole("button", { name: "Gå til brevvelger" }).click();
      await expect(page).toHaveURL(/\/brevvelger(\/kladd\/1)?\?vedtaksId=%22999%22$/);
    });
  }

  test("viser navigeringsknapper uten slett-knapp når /info feiler ved 422", async ({ page }) => {
    await setupSakStubs(page);
    await page.route("**/bff/skribenten-backend/brev/1/info", (route) => route.fulfill({ status: 500 }));
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1*", (route) =>
      route.fulfill({ status: 422, json: { tittel: "Kunne ikke hente brevdata", melding: "Vedtaket er endret." } }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByRole("button", { name: "Gå til brevvelger" })).toBeVisible();
    await expect(page.getByRole("button", { name: "Gå til brevbehandler" })).toBeVisible();
    await expect(page.getByRole("button", { name: "Slett kladd" })).toHaveCount(0);
  });

  test("kan gå rett til brevbehandler når vedtaket er kjent selv om brevopplysninger mangler", async ({ page }) => {
    await setupSakStubs(page);
    await page.route("**/bff/skribenten-backend/brev/1/info", (route) => route.fulfill({ status: 500 }));
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1*", (route) =>
      route.fulfill({ status: 422, json: { tittel: "Kunne ikke hente brevdata", melding: "Vedtaket er endret." } }),
    );

    await page.goto("/saksnummer/123456/brev/1?vedtaksId=999");
    await page.getByRole("button", { name: "Gå til brevbehandler" }).click();
    await expect(page).toHaveURL(/\/brevbehandler\/brev\/1\?vedtaksId=%22999%22$/);
  });

  test("skjuler sletting mens brevstatus oppdateres og etter mislykket oppdatering", async ({ page }) => {
    await setupSakStubs(page);
    const infoUrl = "**/bff/skribenten-backend/brev/1/info";
    await page.route(infoUrl, (route) => route.fulfill({ json: { id: 1, status: { type: "UnderRedigering" } } }));
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1*", (route) =>
      route.fulfill({ status: 422, json: { tittel: "Kunne ikke hente brevdata", melding: "Vedtaket er endret." } }),
    );

    await page.goto("/saksnummer/123456/brev/1");
    const slett = page.getByRole("button", { name: "Slett kladd" });
    await expect(slett).toBeVisible();

    const refresh = Promise.withResolvers<void>();
    await page.route(infoUrl, async (route) => {
      await refresh.promise;
      await route.fulfill({ status: 500 });
    });
    const failedResponse = page.waitForResponse(infoUrl);
    await page.evaluate(() => globalThis.dispatchEvent(new Event("visibilitychange")));
    await expect(slett).toHaveCount(0);
    refresh.resolve();
    await (await failedResponse).finished();
    await expect(slett).toHaveCount(0);
  });

  test("viser 422-feil og lar bruker slette kladd etter omdirigering fra /aapne/brev/$brevId", async ({ page }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/brev/1/info", (route) => {
      return route.fulfill({
        json: {
          id: 1,
          saksId: 123456,
          vedtaksId: 999,
          brevkode: "PE_UT_VEDTAK_TEST",
          brevtittel: "Vedtak om uføretrygd",
          spraak: "BOKMAAL",
          avsenderEnhet: { enhetsId: "4803", navn: "NAV Pensjon" },
          opprettetAv: { id: "Z990297", navn: "F_Z990297 E_Z990297" },
          status: { type: "Kladd" },
          mottaker: null,
          erVedtaksbrev: true,
        },
      });
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1*", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          status: 422,
          contentType: "application/json",
          body: JSON.stringify({
            tittel: "Kunne ikke hente brevdata",
            melding: "Vedtaket er endret eller mangler nødvendig datagrunnlag.",
          }),
        });
      }
      if (route.request().method() === "DELETE") {
        return route.fulfill({ status: 204 });
      }
      return route.fallback();
    });

    await page.goto("/aapne/brev/1");

    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1$/);

    const alert = page.locator('[data-testid="functional-error-alert"]');
    await expect(alert).toBeVisible();
    await expect(alert).toContainText("Kunne ikke hente brevdata");
    await expect(alert).toContainText("Vedtaket er endret eller mangler nødvendig datagrunnlag.");

    await expect(page.getByRole("button", { name: "Gå til brevvelger" })).toBeVisible();
    await expect(page.getByRole("button", { name: "Gå til brevbehandler" })).toBeVisible();

    await page.getByRole("button", { name: "Slett kladd" }).click();
    await expect(page.getByRole("heading", { name: "Vil du slette kladden?" })).toBeVisible();
    await expect(
      page.getByText("Kladden «Vedtak om uføretrygd» vil bli slettet, og du kan ikke angre denne handlingen."),
    ).toBeVisible();

    const deleteRequest = page.waitForRequest(
      (req) => req.url().includes("/bff/skribenten-backend/sak/123456/brev/1") && req.method() === "DELETE",
    );
    await page.getByRole("button", { name: "Ja, slett kladden" }).click();
    await deleteRequest;

    await expect(page.getByRole("heading", { name: "Brevet er slettet" })).toHaveCount(0);
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevvelger\?vedtaksId=%22999%22$/);
  });

  test("viser ikke Slett kladd-knapp ved 422 når brevet ikke har status Kladd eller UnderRedigering", async ({
    page,
  }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/brev/1/info", (route) => {
      return route.fulfill({
        json: {
          id: 1,
          saksId: 123456,
          vedtaksId: 999,
          brevkode: "PE_UT_VEDTAK_TEST",
          brevtittel: "Vedtak om uføretrygd",
          spraak: "BOKMAAL",
          avsenderEnhet: { enhetsId: "4803", navn: "NAV Pensjon" },
          opprettetAv: { id: "Z990297", navn: "F_Z990297 E_Z990297" },
          status: { type: "Attestering" },
          mottaker: null,
          erVedtaksbrev: true,
        },
      });
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1*", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          status: 422,
          contentType: "application/json",
          body: JSON.stringify({
            tittel: "For tidlig virkningsdato",
            melding: "Brevet skal bare brukes på vedtak med virkning fra 1. oktober 2026 og senere",
          }),
        });
      }
      return route.fallback();
    });

    const infoResponse = page.waitForResponse(
      (r) => r.url().includes("/bff/skribenten-backend/brev/1/info") && r.status() === 200,
    );
    await page.goto("/saksnummer/123456/brev/1");
    await infoResponse;

    await expect(page.locator('[data-testid="functional-error-alert"]')).toBeVisible();
    await expect(page.getByRole("button", { name: "Gå til brevvelger" })).toBeVisible();
    await expect(page.getByRole("button", { name: "Gå til brevbehandler" })).toBeVisible();
    await expect(page.getByRole("button", { name: "Slett kladd" })).toHaveCount(0);
  });

  test("viser navigeringsknapper uten slett-knapp og beholder vedtaksId ved 422 i attestering redigering etter omdirigering fra /aapne/brev/$brevId", async ({
    page,
  }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/me/userinfo", (route) => {
      return route.fulfill({
        json: {
          navident: "Z999999",
          name: "Attestant Bruker",
          erAttestant: true,
        },
      });
    });

    await page.route("**/bff/skribenten-backend/brev/1/info", (route) => {
      return route.fulfill({
        json: {
          id: 1,
          saksId: 123456,
          vedtaksId: 999,
          brevkode: "PE_UT_VEDTAK_TEST",
          brevtittel: "Vedtak om uføretrygd",
          spraak: "BOKMAAL",
          avsenderEnhet: { enhetsId: "4803", navn: "NAV Pensjon" },
          opprettetAv: { id: "Z990297", navn: "F_Z990297 E_Z990297" },
          status: { type: "Attestering" },
          mottaker: null,
          erVedtaksbrev: true,
        },
      });
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering*", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({
          status: 422,
          contentType: "application/json",
          body: JSON.stringify({
            tittel: "For tidlig virkningsdato",
            melding: "Brevet skal bare brukes på vedtak med virkning fra 1. oktober 2026 og senere",
          }),
        });
      }
      return route.fallback();
    });

    await page.goto("/aapne/brev/1");

    await expect(page).toHaveURL(/\/saksnummer\/123456\/attester\/1\/redigering$/);

    const alert = page.locator('[data-testid="functional-error-alert"]');
    await expect(alert).toBeVisible();
    await expect(alert).toContainText("For tidlig virkningsdato");
    await expect(page.getByRole("button", { name: "Slett kladd" })).toHaveCount(0);
    await expect(page.getByRole("button", { name: "Gå til brevbehandler" })).toBeVisible();

    await page.getByRole("button", { name: "Gå til brevvelger" }).click();
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevvelger\?vedtaksId=%22999%22$/);
  });
});
