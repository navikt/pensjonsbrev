import { expect, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";

import modelSpecificationBrukertestBrevPensjon2025 from "../fixtures/modelSpecificationBrukertestBrevPensjon2025.json" with {
  type: "json",
};

test.describe("Oppretter brevbakerbrev", () => {
  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);
  });

  test("viser ingen saksbehandlervalg ved opprettelse av brev", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => {
        return route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" });
      },
    );

    const modelSpecResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification") && r.status() === 200,
    );
    await page.goto("/saksnummer/123456/brevvelger/mal/exstream/INFORMASJON_OM_SAKSBEHANDLINGSTID");
    await expect(page).toHaveURL(/\/mal\/brevbaker\/INFORMASJON_OM_SAKSBEHANDLINGSTID$/);
    await modelSpecResponsePromise;
    await expect(page.locator("select[name=spraak]")).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveCount(0);
    await expect(page.getByLabel("Land")).toHaveCount(0);
    await expect(page.getByLabel("Svartid uker")).toHaveCount(0);
    await expect(page.getByLabel("Kanskje ta stilling til")).toHaveCount(0);
  });

  test("validering trigges", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => {
        return route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" });
      },
    );

    const modelSpecResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification") && r.status() === 200,
    );
    await page.goto("/saksnummer/123456/brevvelger?templateId=INFORMASJON_OM_SAKSBEHANDLINGSTID");
    await modelSpecResponsePromise;
    await page.getByRole("button", { name: "Fortsett" }).click();
    await expect(page.locator(".aksel-error-message")).toHaveCount(1);
    await expect(page.getByText("Du må velge avsenderenhet")).toBeVisible();
  });

  test("oppretter brev", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => {
        return route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" });
      },
    );

    await page.route("**/bff/skribenten-backend/sak/123456/brev", async (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ path: "test/e2e/fixtures/brevResponse.json", contentType: "application/json" });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevvelger?templateId=INFORMASJON_OM_SAKSBEHANDLINGSTID");

    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });
    await expect(page.locator("select[name=spraak]")).toHaveValue("NB");

    const createLetterRequest = page.waitForRequest(
      (request) => request.url().includes("/bff/skribenten-backend/sak/123456/brev") && request.method() === "POST",
    );
    await page.getByRole("button", { name: "Fortsett" }).click();
    const postedRequestBody = (await createLetterRequest).postDataJSON();

    expect(postedRequestBody).toEqual({
      brevkode: "INFORMASJON_OM_SAKSBEHANDLINGSTID",
      spraak: "NB",
      avsenderEnhetsId: "4405",
      mottaker: null,
      saksbehandlerValg: {},
      vedtaksId: null,
    });

    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1/);
    expect(page.url()).toContain("enhetsId");
  });

  test("oppretter brev med standardverdi for avkrysningsvalg som ikke vises", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/brevmal/UT_ORIENTERING_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => {
        return route.fulfill({
          path: "test/e2e/fixtures/modelSpecificationOrienteringOmSaksbehandlingstid.json",
          contentType: "application/json",
        });
      },
    );

    await page.route("**/bff/skribenten-backend/sak/123456/brev", async (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ path: "test/e2e/fixtures/brevResponse.json", contentType: "application/json" });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevvelger/mal/brevbaker/UT_ORIENTERING_OM_SAKSBEHANDLINGSTID");

    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });
    await expect(page.locator("select[name=spraak]")).toHaveValue("NB");
    await expect(page.getByRole("checkbox", { name: "Søknaden oversendes til utlandet" })).toHaveCount(0);

    const createLetterRequest = page.waitForRequest(
      (request) => request.url().includes("/bff/skribenten-backend/sak/123456/brev") && request.method() === "POST",
    );
    await page.getByRole("button", { name: "Fortsett" }).click();
    const postedRequestBody = (await createLetterRequest).postDataJSON();

    expect(postedRequestBody).toEqual({
      brevkode: "UT_ORIENTERING_OM_SAKSBEHANDLINGSTID",
      spraak: "NB",
      avsenderEnhetsId: "4405",
      mottaker: null,
      saksbehandlerValg: {
        søknadOversendesTilUtlandet: false,
      },
      vedtaksId: null,
    });

    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1/);
    expect(page.url()).toContain("enhetsId");
  });

  test("kan opprette brev som har tom saksbehandlerValg", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/brevmal/PE_BEKREFTELSE_PAA_FLYKTNINGSTATUS/modelSpecification",
      (route) => {
        return route.fulfill({ json: { types: {}, letterModelTypeName: null } });
      },
    );

    await page.route("**/bff/skribenten-backend/sak/123456/brev", async (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ path: "test/e2e/fixtures/brevResponse.json", contentType: "application/json" });
      }
      return route.fallback();
    });

    await page.goto("saksnummer/123456/brevvelger?templateId=PE_BEKREFTELSE_PAA_FLYKTNINGSTATUS");
    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });
    const createLetterRequest = page.waitForRequest(
      (request) => request.url().includes("/bff/skribenten-backend/sak/123456/brev") && request.method() === "POST",
    );
    await page.getByRole("button", { name: "Fortsett" }).click();
    const postedRequestBody = (await createLetterRequest).postDataJSON();

    expect(postedRequestBody).toEqual({
      brevkode: "PE_BEKREFTELSE_PAA_FLYKTNINGSTATUS",
      spraak: "NB",
      avsenderEnhetsId: "4405",
      mottaker: null,
      saksbehandlerValg: {},
      vedtaksId: null,
    });

    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1/);
    expect(page.url()).toContain("enhetsId");
  });

  test("oppretter brev uten å kreve tekstvalg i brevvelgeren", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification", (route) => {
      return route.fulfill({ json: modelSpecificationBrukertestBrevPensjon2025 });
    });

    await page.route("**/bff/skribenten-backend/sak/123456/brev", async (route) => {
      if (route.request().method() === "POST") {
        return route.fulfill({ path: "test/e2e/fixtures/brevResponseTestBrev.json", contentType: "application/json" });
      }
      return route.fallback();
    });

    const modelSpecResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/brevmal/BRUKERTEST_BREV_PENSJON_2025/modelSpecification") && r.status() === 200,
    );
    await page.goto("/saksnummer/123456/brevvelger/mal/brevbaker/BRUKERTEST_BREV_PENSJON_2025");
    await modelSpecResponsePromise;

    await expect(page.getByRole("heading", { name: "Brevvelger" })).toBeVisible();

    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });

    await expect(page.getByText("Mot trær og natur")).not.toBeVisible();

    await page.getByRole("button", { name: "Fortsett" }).click();

    await expect(page.getByText("Obligatorisk: du må velge et alternativ").first()).not.toBeVisible();

    await expect(page).toHaveURL(/\/saksnummer\/123456\/brev\/1/);
    expect(page.url()).toContain("enhetsId");
  });
});
