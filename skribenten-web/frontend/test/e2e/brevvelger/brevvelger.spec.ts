import { expect, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";

import sak from "../fixtures/sak.json" with { type: "json" };

test.describe("Brevvelger spec", () => {
  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);
  });

  for (const templateId of ["INFORMASJON_OM_SAKSBEHANDLINGSTID", "PE_IY_05_027"]) {
    test(`Right panel label rows have equal heights for ${templateId}`, async ({ page }) => {
      await page.goto(`/saksnummer/123456/brevvelger?templateId=${templateId}`);

      for (const name of ["Mottaker", "Avsenderenhet", "Språk"]) {
        await expect(page.locator("label").filter({ hasText: new RegExp(`^${name}$`) })).toHaveCSS("height", "20px");
      }

      const changeRecipientButton = page.getByTestId("toggle-endre-mottaker-modal");
      await expect(changeRecipientButton).toHaveCSS("height", "20px");
      await expect(changeRecipientButton).toHaveCSS("padding-left", "8px");
      await expect(changeRecipientButton).toHaveCSS("padding-right", "8px");
      await changeRecipientButton.click();
      await expect(page.getByRole("dialog")).toBeVisible();
    });
  }

  test("Søk med saksnummer", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByRole("heading", { name: "Brevvelger" })).not.toBeVisible();
    await page.getByText("Skriv inn saksnummer").click();
    await page.locator(":focus").pressSequentially("123");
    await page.keyboard.press("Enter");
    await expect(page.getByText("Finner ikke saksnummer")).toBeVisible();
    await page.locator(":focus").pressSequentially("456");
    await page.keyboard.press("Enter");
    await expect(page.getByRole("heading", { name: "Brevvelger" })).toBeVisible();
  });

  test("Søk etter brevmal", async ({ page }) => {
    await page.goto("/saksnummer/123456/brevvelger");

    await page.getByTestId("brevmal-search").click();
    await page.getByTestId("brevmal-search").pressSequentially("Varsel tilbakekreving");
    await expect(page.getByTestId("category-item")).toContainText("Feilutbetaling");
    await expect(page.getByTestId("brevmal-button").filter({ hasText: "Varsel - tilbakekreving" })).toBeVisible();

    await page.locator(":focus").fill("!");
    await expect(page.getByTestId("category-item")).toHaveCount(0);
    await expect(page.getByTestId("brevmal-button")).toHaveCount(0);
    await expect(page.getByTestId("ingen-treff-alert")).toBeVisible();

    await page.keyboard.press("Escape");
    await expect(page.getByTestId("category-item")).toHaveCount(9);
    for (const item of await page.getByTestId("category-item").all()) {
      await expect(item).not.toHaveClass(/aksel-accordion__item--open/);
    }
  });

  test("Valgt brevmal har hel fokusmarkering og midtstilt ikon", async ({ page }) => {
    await page.goto("/saksnummer/123456/brevvelger");
    const title = "Varsel - tilbakekreving av feilutbetalt beløp";
    await page.getByTestId("brevmal-search").fill(title);
    const category = page.getByRole("button", { name: "Feilutbetaling", exact: true });
    const template = page.getByTestId("brevmal-button").filter({ hasText: title });
    await expect(template).toBeVisible();
    await category.focus();
    await page.keyboard.press("Tab");
    await expect(template).toBeFocused();
    await page.keyboard.press("Enter");
    await expect(template).toHaveAttribute("aria-current", "page");
    await expect(template).toBeFocused();

    expect(
      await template.evaluate((button) => {
        const style = getComputedStyle(button);
        const outlineExtent = Number.parseFloat(style.outlineWidth) + Number.parseFloat(style.outlineOffset);
        const bounds = button.getBoundingClientRect();
        const clippingAncestors = [];
        for (let parent = button.parentElement; parent; parent = parent.parentElement) {
          if (getComputedStyle(parent).overflowX === "visible") continue;
          const left = parent.getBoundingClientRect().left + parent.clientLeft;
          if (bounds.left - outlineExtent < left || bounds.right + outlineExtent > left + parent.clientWidth) {
            clippingAncestors.push(parent.className);
          }
        }
        return {
          hasFocusOutline: button.matches(":focus-visible") && style.outlineStyle !== "none",
          clippingAncestors,
        };
      }),
    ).toEqual({ hasFocusOutline: true, clippingAncestors: [] });

    await expect
      .poll(() =>
        template.evaluate((button) => {
          const icon = button.querySelector("svg")?.getBoundingClientRect();
          const text = button.querySelector(".aksel-body-short")?.getBoundingClientRect();
          return icon && text ? icon.y + icon.height / 2 - (text.y + text.height / 2) : null;
        }),
      )
      .toBeCloseTo(0, 0);
  });

  test("Favoritter", async ({ page }) => {
    let favourites: string[] = [];
    await page.route("**/bff/skribenten-backend/me/favourites", (route) => {
      if (route.request().method() === "GET") {
        return route.fulfill({ json: favourites });
      }
      return route.fallback();
    });

    await page.goto("/saksnummer/123456/brevvelger");
    await expect(page.locator(".aksel-accordion__item").filter({ hasText: "Favoritter" })).toHaveCount(0);

    await page.getByText("Informasjonsbrev").click();
    await expect(page.locator("p").filter({ hasText: "Informasjon om saksbehandlingstid" })).toHaveCount(1);
    await page.getByText("Informasjon om saksbehandlingstid").click();

    // Set up POST intercept to verify request body, and update GET to return 1 favourite
    await page.route("**/bff/skribenten-backend/me/favourites", async (route) => {
      if (route.request().method() === "POST") {
        favourites = ["INFORMASJON_OM_SAKSBEHANDLINGSTID"];
        return route.fulfill({ json: {} });
      }
      if (route.request().method() === "GET") {
        return route.fulfill({ json: favourites });
      }
      return route.fallback();
    });

    const addFavoriteRequest = page.waitForRequest(
      (request) => request.url().includes("/bff/skribenten-backend/me/favourites") && request.method() === "POST",
    );
    await page.getByTestId("add-favorite-button").click();
    expect((await addFavoriteRequest).postData()).toBe("INFORMASJON_OM_SAKSBEHANDLINGSTID");

    await expect(page.locator(".aksel-accordion__item").filter({ hasText: "Favoritter" })).toHaveCount(1);
    // Should exist 2 elements in DOM
    await expect(page.locator("p").filter({ hasText: "Informasjon om saksbehandlingstid" })).toHaveCount(2);
    await expect(page.locator("p:visible").filter({ hasText: "Informasjon om saksbehandlingstid" })).toHaveCount(1);

    // Set up DELETE intercept, and update GET to return empty favourites
    await page.route("**/bff/skribenten-backend/me/favourites", async (route) => {
      if (route.request().method() === "DELETE") {
        favourites = [];
        return route.fulfill({ json: {} });
      }
      if (route.request().method() === "GET") {
        return route.fulfill({ json: favourites });
      }
      return route.fallback();
    });

    const deleteFavoriteRequest = page.waitForRequest(
      (request) => request.url().includes("/bff/skribenten-backend/me/favourites") && request.method() === "DELETE",
    );
    await page.getByTestId("remove-favorite-button").click();
    expect((await deleteFavoriteRequest).postData()).toBe("INFORMASJON_OM_SAKSBEHANDLINGSTID");

    await expect(page.locator(".aksel-accordion__item").filter({ hasText: "Favoritter" })).toHaveCount(0);
  });

  test("bytte mellom Exstream-maler nullstiller brevtittelen", async ({ page }) => {
    await page.goto("/saksnummer/123456/brevvelger/mal/exstream/PE_IY_03_156");
    const tittel = page.getByRole("textbox", { name: "Endre tittel" });
    await tittel.fill("Tittel for notatet");

    await page.getByTestId("brevmal-search").fill("Brev fra Nav");
    await page.getByTestId("brevmal-button").filter({ hasText: "Brev fra Nav" }).click();
    await expect(page).toHaveURL(/\/mal\/exstream\/PE_IY_05_300$/);
    await expect(tittel).toBeEmpty();
  });

  test("en malsti som ender på brevvelger tolkes ikke som en gammel lenke", async ({ page }) => {
    const path = "/saksnummer/123456/brevvelger/mal/exstream/brevvelger?templateId=E001";
    await page.goto(path);
    await expect(page.getByRole("heading", { name: "Brevvelger", exact: true })).toBeVisible();
    await expect(page).toHaveURL(path);
    await expect(page.getByTestId("order-letter")).toHaveCount(0);
  });

  test("Bestill Exstream brev", async ({ page }) => {
    let requestBody: Record<string, unknown> | undefined;
    await page.route("**/bff/skribenten-backend/sak/123456/bestillBrev/exstream", async (route) => {
      requestBody = route.request().postDataJSON();
      return route.fulfill({ path: "test/e2e/fixtures/bestillBrevExstream.json", contentType: "application/json" });
    });

    // Stub globalThis.open before navigation
    const _windowOpenCalls: string[] = [];
    await page.addInitScript(() => {
      globalThis.open = (...args: Parameters<typeof globalThis.open>) => {
        (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls =
          (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls || [];
        (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls.push(args[0]);
        return null;
      };
    });

    await page.goto("/saksnummer/123456/brevvelger");

    await page.getByTestId("category-item").filter({ hasText: "Feilutbetaling" }).click();
    await page.getByTestId("brevmal-button").filter({ hasText: "Varsel - tilbakekreving" }).click();

    await page.locator("select[name=spraak]").selectOption({ label: "Nynorsk" });
    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });

    const orderLetterResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/bestillBrev/exstream") && r.request().method() === "POST",
    );
    await page.getByTestId("order-letter").click();
    await orderLetterResponsePromise;

    expect(requestBody).toMatchObject({
      brevkode: "PE_IY_05_027",
      idTSSEkstern: null,
      spraak: "NN",
      brevtittel: "",
      enhetsId: "4405",
    });

    const calls = await page.evaluate(() => (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls);
    expect(calls).toEqual([
      "mbdok://PE2@brevklient/dokument/453864183?token=1711014877285&server=https%3A%2F%2Fwasapp-q2.adeo.no%2Fbrevweb%2F",
    ]);
    await expect(page.getByTestId("order-letter-success-message")).toBeVisible();
  });

  test("Skriv notat", async ({ page }) => {
    let requestBody: Record<string, unknown> | undefined;
    await page.route("**/bff/skribenten-backend/sak/123456/bestillBrev/exstream", async (route) => {
      requestBody = route.request().postDataJSON();
      return route.fulfill({ path: "test/e2e/fixtures/bestillBrevNotat.json", contentType: "application/json" });
    });

    await page.addInitScript(() => {
      globalThis.open = (...args: Parameters<typeof globalThis.open>) => {
        (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls =
          (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls || [];
        (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls.push(args[0]);
        return null;
      };
    });

    await page.goto("/saksnummer/123456/brevvelger");

    await page.getByTestId("brevmal-search").click();
    await page.getByTestId("brevmal-search").pressSequentially("notat");
    await page.getByTestId("brevmal-button").click();

    await expect(page.getByTestId("språk-velger-select")).not.toBeVisible();

    await page.getByTestId("brev-title-textfield").click();
    await page.getByTestId("brev-title-textfield").pressSequentially("GGMU");
    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });
    const orderLetterResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/bestillBrev/exstream") && r.request().method() === "POST",
    );
    await page.getByTestId("order-letter").click();
    await orderLetterResponsePromise;

    expect(requestBody).toMatchObject({
      brevkode: "PE_IY_03_156",
      spraak: "NB",
      brevtittel: "GGMU",
      enhetsId: "4405",
    });

    const calls = await page.evaluate(() => (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls);
    expect(calls).toEqual([
      "mbdok://PE2@brevklient/dokument/453864212?token=1711023327721&server=https%3A%2F%2Fwasapp-q2.adeo.no%2Fbrevweb%2F",
    ]);
    await expect(page.getByTestId("order-letter-success-message")).toBeVisible();
  });

  test("Bestill E-blankett", async ({ page }) => {
    let requestBody: Record<string, unknown> | undefined;
    await page.route("**/bff/skribenten-backend/sak/123456/bestillBrev/exstream/eblankett", async (route) => {
      requestBody = route.request().postDataJSON();
      return route.fulfill({ path: "test/e2e/fixtures/bestillBrevEblankett.json", contentType: "application/json" });
    });

    await page.addInitScript(() => {
      globalThis.open = (...args: Parameters<typeof globalThis.open>) => {
        (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls =
          (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls || [];
        (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls.push(args[0]);
        return null;
      };
    });

    await page.goto("/saksnummer/123456/brevvelger");

    await page.getByTestId("brevmal-search").click();
    await page.getByTestId("brevmal-search").pressSequentially("E 001");
    await page.getByTestId("brevmal-button").filter({ hasText: "E 001" }).click();

    await expect(page.locator("select[name=landkode]")).toHaveValue("NOR");
    await page.locator("select[name=landkode]").selectOption("");
    await page.getByTestId("order-letter").click();
    await page.locator("select[name=enhetsId]").selectOption({ label: "Nav Arbeid og ytelser Innlandet" });

    await expect(
      page.locator("label").filter({ hasText: "Land" }).locator("..").locator(".aksel-error-message"),
    ).toBeVisible();
    await page.locator("select[name=landkode]").selectOption({ label: "Storbritannia" });
    await expect(
      page.locator("label").filter({ hasText: "Land" }).locator("..").locator(".aksel-error-message"),
    ).not.toBeVisible();

    await expect(
      page.getByTestId("mottaker-text-textfield").locator("..").locator(".aksel-error-message"),
    ).not.toBeVisible();
    await page.getByTestId("mottaker-text-textfield").fill("Haaland");
    await expect(
      page.getByTestId("mottaker-text-textfield").locator("..").locator(".aksel-error-message"),
    ).not.toBeVisible();

    const orderLetterResponsePromise = page.waitForResponse(
      (r) => r.url().includes("/bestillBrev/exstream/eblankett") && r.request().method() === "POST",
    );
    await page.getByTestId("order-letter").click();
    await orderLetterResponsePromise;

    expect(requestBody).toMatchObject({
      brevkode: "E001",
      landkode: "GBR",
      mottakerText: "Haaland",
      enhetsId: "4405",
    });

    const calls = await page.evaluate(() => (globalThis as unknown as Record<string, unknown[]>).__windowOpenCalls);
    expect(calls).toEqual([
      "mbdok://PE2@brevklient/dokument/453864284?token=1711101230605&server=https%3A%2F%2Fwasapp-q2.adeo.no%2Fbrevweb%2F",
    ]);
    await expect(page.getByTestId("order-letter-success-message")).toBeVisible();
  });

  test("enhetsId som url param gjenspeiles i form og inputs", async ({ page }) => {
    await page.addInitScript(() => {
      globalThis.open = () => null;
    });

    const enheterResponsePromise = page.waitForResponse((r) => r.url().includes("/me/enheter") && r.status() === 200);
    await page.goto('/saksnummer/123456/brevvelger?templateId=PE_IY_03_163&enhetsId="4815"');
    await enheterResponsePromise;
    await expect(page.getByTestId("avsenderenhet-select")).toHaveValue("4815");
  });

  test("valg av ikke-foretrukket språk viser advarsel (ikke feilmelding)", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/foretrukketSpraak", (route) => {
      return route.fulfill({ json: { spraakKode: "EN" } });
    });

    await page.addInitScript(() => {
      globalThis.open = () => null;
    });

    const enheterResponsePromise = page.waitForResponse((r) => r.url().includes("/me/enheter") && r.status() === 200);
    await page.goto('/saksnummer/123456/brevvelger?templateId=PE_IY_03_163&enhetsId="4815"');
    await enheterResponsePromise;

    await page.getByTestId("språk-velger-select").selectOption({ label: "Bokmål" });
    const warning = page.getByText("Brukers foretrukne språk er engelsk.");
    await expect(warning).toBeVisible();

    await page.getByTestId("språk-velger-select").selectOption({ label: "Engelsk (foretrukket språk)" });
    await expect(warning).not.toBeVisible();

    await page.getByTestId("språk-velger-select").selectOption({ label: "Bokmål" });
    await expect(warning).toBeVisible();
  });

  test("Saksinformasjon i subheader", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456", (route) => {
      return route.fulfill({
        json: {
          ...sak,
          sak: { ...sak.sak, foedselsdato: "1999-12-31" },
        },
        contentType: "application/json",
      });
    });

    await page.goto("/saksnummer/123456/brevvelger");
    await expect(page.getByText("Født: 31.12.1999")).toBeVisible();
    await expect(page.getByText("Død: 31.12.2014")).not.toBeVisible();
    await expect(page.getByText("Egen ansatt")).not.toBeVisible();
    await expect(page.getByText("Vergemål")).not.toBeVisible();
    await expect(page.getByText("Diskresjon")).not.toBeVisible();

    // Override routes for second visit
    await page.route("**/bff/skribenten-backend/sak/123456", (route) => {
      return route.fulfill({
        json: {
          ...sak,
          sak: { ...sak.sak, foedselsdato: "1999-12-31" },
        },
        contentType: "application/json",
      });
    });
    await page.route("**/bff/skribenten-backend/sak/**/brukerstatus", (route) => {
      return route.fulfill({
        json: {
          doedsfall: "2014-12-31",
          erSkjermet: true,
          vergemaal: true,
          adressebeskyttelse: true,
        },
      });
    });

    await page.goto("/saksnummer/123456/brevvelger");
    await expect(page.getByText("Født: 31.12.1999")).toBeVisible();
    await expect(page.getByText("Død: 31.12.2014")).toBeVisible();
    await expect(page.getByText("Egen ansatt")).toBeVisible();
    await expect(page.getByText("Vergemål")).toBeVisible();
    await expect(page.getByText("Diskresjon")).toBeVisible();
  });
});
