import { test as base, expect } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";
import { interceptAnalytics } from "~test/e2e/support/innblikk";

import avtaleland from "../fixtures/avtaleland.json" with { type: "json" };

const test = base.extend<{ creationEvents: () => { name?: string; data?: Record<string, unknown> }[] }>({
  creationEvents: [
    async ({ context, baseURL }, use) => {
      const events = await interceptAnalytics(context, baseURL as string);
      await use(() =>
        events
          .filter(({ payload }) => payload.name === "brev opprettet")
          .map(({ payload: { name, data } }) => ({ name, data })),
      );
    },
    { auto: true },
  ],
});

const orderUrl = "**/bff/skribenten-backend/sak/123456/bestillBrev/exstream/eblankett";

test.beforeEach(async ({ page }) => {
  await setupSakStubs(page);
  await page.addInitScript(() => {
    globalThis.open = () => null;
  });
});

for (const landkode of ["NOR", "GBR"]) {
  test(`E-blankett bestiller og sporer valgt land ${landkode}`, async ({ page, creationEvents }) => {
    let releaseOrder: () => void = () => {};
    const orderReady = new Promise<void>((resolve) => {
      releaseOrder = resolve;
    });
    await page.route(orderUrl, async (route) => {
      await orderReady;
      await route.fulfill({ path: "test/e2e/fixtures/bestillBrevEblankett.json", contentType: "application/json" });
    });

    await page.goto("/saksnummer/123456/brevvelger?templateId=E001&enhetsId=4815");
    const eblankettTag = page.getByText("E-blankett", { exact: true });
    await expect(eblankettTag).toHaveAttribute("data-color", "neutral");
    await expect(eblankettTag.locator("..").locator(".aksel-tag")).toHaveText(["Exstream", "E-blankett"]);
    const country = page.getByRole("combobox", { name: "Land", exact: true });
    await expect(country).toHaveValue("NOR");
    await expect(country.locator("option")).toHaveText([
      "Velg land",
      "Norge",
      ...avtaleland.filter((land) => land.kode !== "NOR").map((land) => land.navn),
    ]);
    await expect(page.getByRole("combobox", { name: "Avsenderenhet" })).toHaveValue("4815");
    if (landkode !== "NOR") {
      await country.selectOption(landkode);
    }
    const mottakerText = landkode === "NOR" ? "Testmottaker\nPostboks 123\n0123 Oslo" : "Testmottaker";
    await page.getByRole("textbox", { name: "Mottaker" }).fill(mottakerText);
    expect(creationEvents()).toEqual([]);

    const orderRequest = page.waitForRequest(
      (request) => request.url().endsWith("/bestillBrev/exstream/eblankett") && request.method() === "POST",
    );
    await page.getByTestId("order-letter").click();
    expect((await orderRequest).postDataJSON()).toEqual({
      brevkode: "E001",
      landkode,
      mottakerText,
      enhetsId: "4815",
    });
    expect(creationEvents()).toEqual([]);
    releaseOrder();
    await expect(page.getByTestId("order-letter-success-message")).toBeVisible();
    await expect.poll(creationEvents).toEqual([
      {
        name: "brev opprettet",
        data: {
          brevkode: "E001",
          brevtittel: "E 001 - Anmodning om opplysninger",
          brevsystem: "exstream",
          dokumentkategori: "E_BLANKETT",
          landkode,
        },
      },
    ]);
  });
}

test("E-blankett validerer tomt land og enhet og sporer ikke feil", async ({ page, creationEvents }) => {
  let orders = 0;
  await page.route(orderUrl, async (route) => {
    orders++;
    await route.fulfill({ status: 500, json: { message: "Bestilling feilet" } });
  });
  await page.goto("/saksnummer/123456/brevvelger?templateId=E001");
  const country = page.getByRole("combobox", { name: "Land", exact: true });
  const enhet = page.getByRole("combobox", { name: "Avsenderenhet" });
  await expect(country).toHaveValue("NOR");
  await expect(enhet).toHaveValue("");
  await country.selectOption("");
  await page.getByTestId("order-letter").click();
  await expect(country).toHaveAttribute("aria-invalid", "true");
  await expect(enhet).toHaveAttribute("aria-invalid", "true");
  await expect(page.getByRole("textbox", { name: "Mottaker" })).toHaveAttribute("aria-invalid", "true");
  expect(orders).toBe(0);
  expect(creationEvents()).toEqual([]);

  await country.selectOption("GBR");
  await enhet.selectOption("4405");
  await page.getByRole("textbox", { name: "Mottaker" }).fill("Testmottaker");
  await page.getByTestId("order-letter").click();
  await expect(page.getByRole("heading", { name: "Bestilling feilet" })).toBeVisible();
  expect(orders).toBe(1);
  expect(creationEvents()).toEqual([]);
});

test("E-blankett synkroniserer enhet uten å nullstille andre felt", async ({ page }) => {
  await page.goto("/saksnummer/123456/brevvelger?templateId=E001&enhetsId=4815");
  const enhet = page.getByRole("combobox", { name: "Avsenderenhet" });
  const country = page.getByRole("combobox", { name: "Land", exact: true });
  const mottaker = page.getByRole("textbox", { name: "Mottaker" });
  await expect(enhet).toHaveValue("4815");
  await country.selectOption("GBR");
  await mottaker.fill("Testmottaker");
  await enhet.selectOption("4405");
  await expect(page).toHaveURL((url) => JSON.parse(url.searchParams.get("enhetsId") ?? "null") === "4405");
  await expect(country).toHaveValue("GBR");
  await expect(mottaker).toHaveValue("Testmottaker");

  for (const enhetsId of ["4808", ""]) {
    await page.evaluate((id) => {
      const url = new URL(location.href);
      if (id) {
        url.searchParams.set("enhetsId", id);
      } else {
        url.searchParams.delete("enhetsId");
      }
      history.pushState({}, "", url);
      dispatchEvent(new PopStateEvent("popstate"));
    }, enhetsId);
    await expect(enhet).toHaveValue(enhetsId);
    await expect(country).toHaveValue("GBR");
    await expect(mottaker).toHaveValue("Testmottaker");
    expect(new URL(page.url()).searchParams.get("enhetsId")).toBe(enhetsId || null);
  }

  await enhet.selectOption("4815");
  await page.getByTestId("brevmal-search").fill("E 204");
  await page.getByTestId("brevmal-button").filter({ hasText: "E 204" }).click();
  await expect(country).toHaveValue("NOR");
  await expect(mottaker).toHaveValue("");
  await expect(enhet).toHaveValue("4815");
});

test("E-blankett blokkerer bestilling til landene er lastet inn", async ({ page, creationEvents }) => {
  let orders = 0;
  await page.route(orderUrl, async (route) => {
    orders++;
    await route.fulfill({ path: "test/e2e/fixtures/bestillBrevEblankett.json", contentType: "application/json" });
  });
  let releaseOptions: () => void = () => {};
  const optionsReady = new Promise<void>((resolve) => {
    releaseOptions = resolve;
  });
  await page.route("**/bff/skribenten-backend/kodeverk/avtaleland", async (route) => {
    await optionsReady;
    await route.fallback();
  });
  await page.goto("/saksnummer/123456/brevvelger?templateId=E001&enhetsId=4815");
  await page.getByRole("textbox", { name: "Mottaker" }).fill("Testmottaker");
  await expect(page.getByRole("combobox", { name: "Avsenderenhet" })).toHaveValue("4815");
  const country = page.getByRole("combobox", { name: "Land", exact: true });
  await expect(country.locator("option")).toHaveText(["Laster land..."]);
  await page.getByTestId("order-letter").click();
  await expect(country).toHaveAttribute("aria-invalid", "true");
  expect(orders).toBe(0);
  expect(creationEvents()).toEqual([]);

  releaseOptions();
  await expect(country).toHaveValue("NOR");
  await expect(page.getByRole("combobox", { name: "Avsenderenhet" })).toHaveValue("4815");
  await page.getByTestId("order-letter").click();
  await expect(page.getByTestId("order-letter-success-message")).toBeVisible();
  expect(orders).toBe(1);
});

for (const response of ["feil", "tom liste", "mangler Norge"]) {
  test(`E-blankett blokkerer ugyldig land ved ${response}`, async ({ page, creationEvents }) => {
    let orders = 0;
    await page.route(orderUrl, async (route) => {
      orders++;
      await route.fulfill({ path: "test/e2e/fixtures/bestillBrevEblankett.json", contentType: "application/json" });
    });
    await page.route("**/bff/skribenten-backend/kodeverk/avtaleland", async (route) => {
      await route.fulfill({
        status: response === "feil" ? 500 : 200,
        json: response === "mangler Norge" ? avtaleland.filter((land) => land.kode !== "NOR") : [],
      });
    });
    await page.goto("/saksnummer/123456/brevvelger?templateId=E001&enhetsId=4815");
    const country = page.getByRole("combobox", { name: "Land", exact: true });
    await expect(country.locator("option").first()).toHaveText("Velg land");
    if (response === "feil") {
      await expect(page.getByRole("heading", { name: "Klarte ikke å hente land", exact: true })).toBeVisible();
    }
    await expect(page.getByRole("combobox", { name: "Avsenderenhet" })).toHaveValue("4815");
    await page.getByRole("textbox", { name: "Mottaker" }).fill("Testmottaker");
    await page.getByTestId("order-letter").click();
    await expect(country).toHaveAttribute("aria-invalid", "true");
    expect(orders).toBe(0);
    expect(creationEvents()).toEqual([]);

    if (response === "mangler Norge") {
      await country.selectOption("GBR");
      await page.getByTestId("order-letter").click();
      await expect(page.getByTestId("order-letter-success-message")).toBeVisible();
      expect(orders).toBe(1);
    }
  });
}
