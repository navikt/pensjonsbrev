import { type BrowserContext, expect, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";

test.use({ timezoneId: "UTC" });

const COOKIE_NAME = "pensjon-psak-innblikk-uuid";
const WEBSITE_ID = "85abe8ab-e9d6-4179-b727-9c856715343f";
const PENNY_ID = "ec458791-8536-41b6-bf86-a5fe83226946";
const NEXT_ID = "f1b85a1a-86fe-4bcc-af02-a287defeb106";
const SCRIPT_URL = /^https:\/\/cdn\.nav\.no\/team-researchops\/sporing\/sporing(?:-dev)?\.js$/;

type AnalyticsEvent = {
  type: string;
  payload: {
    id?: string;
    website: string;
    url: string;
    referrer: string;
    name?: string;
    data?: Record<string, unknown>;
  };
};

async function interceptAnalytics(context: BrowserContext, baseURL: string, origin: string, policy: string) {
  const events: AnalyticsEvent[] = [];
  // Pinned copy of sporing.js: both variants use the same hook and payload.
  await context.route(SCRIPT_URL, (route) =>
    route.fulfill({ path: "test/e2e/fixtures/sporing.js.txt", contentType: "application/javascript" }),
  );
  await context.route("**/api/send", (route) => {
    if (route.request().method() !== "OPTIONS") {
      events.push(route.request().postDataJSON() as AnalyticsEvent);
    }
    return route.fulfill({
      headers: { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*" },
      json: { cache: "test-cache" },
    });
  });
  await context.route(`${origin}/**`, async (route) => {
    const url = new URL(route.request().url());
    const response = await route.fetch({ url: `${baseURL}${url.pathname}${url.search}` });
    if (route.request().isNavigationRequest()) {
      const html = (await response.text())
        .replace("{{UMAMI_WEBSITE_ID}}", WEBSITE_ID)
        .replace("{{UMAMI_HOST_URL}}", "https://reops-event-proxy.ekstern.dev.nav.no")
        .replace(
          /content="[^"]*" name="innblikk-referrer-policy"/,
          `content="${policy}" name="innblikk-referrer-policy"`,
        );
      return route.fulfill({ response, body: html });
    }
    return route.fulfill({ response });
  });
  return events;
}

test("sender oppstartshendelser etter forsinket skriptlasting uten å blokkere arbeidsflaten", async ({
  context,
  page,
  baseURL,
}) => {
  const origin = "https://pensjon-skribenten.intern.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  let releaseScript: () => void = () => {};
  const scriptReleased = new Promise<void>((resolve) => {
    releaseScript = resolve;
  });
  await context.route(SCRIPT_URL, async (route) => {
    await scriptReleased;
    await route.fallback();
  });
  await setupSakStubs(page);
  await page.goto(`${origin}/aapne/brev/ugyldig`, { waitUntil: "domcontentloaded" });
  try {
    await expect(page.getByRole("heading", { name: "Ugyldig lenke fra Pesys" })).toBeVisible();
    expect(events).toHaveLength(0);
  } finally {
    releaseScript();
  }

  await expect.poll(() => events.filter((event) => event.payload.name === "pesys feil").length).toBe(1);
  const startupEvent = events.find((event) => event.payload.name === "pesys feil");
  const cookie = (await context.cookies()).find((entry) => entry.name === COOKIE_NAME);
  expect(cookie).toBeDefined();
  expect(startupEvent).toMatchObject({
    type: "event",
    payload: {
      website: WEBSITE_ID,
      id: cookie?.value,
      url: "/aapne/brev/:brevId",
      data: { feiltype: "ugyldig brev-id", brevId: "ugyldig" },
    },
  });
});

for (const environment of [
  {
    policy: "prod",
    domain: "intern.nav.no",
    skribenten: "https://pensjon-skribenten.intern.nav.no",
    penny: "https://pensjon-penny.intern.nav.no",
  },
  {
    policy: "q2",
    domain: "dev.nav.no",
    skribenten: "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no",
    penny: "https://pensjon-penny-q2.intern.dev.nav.no",
  },
]) {
  test.describe(environment.domain, () => {
    test("første sidevisning beholder bare domenet når brukeren kommer fra Penny", async ({
      context,
      page,
      baseURL,
    }) => {
      const events = await interceptAnalytics(context, baseURL as string, environment.skribenten, environment.policy);
      await setupSakStubs(page);
      await page.goto(`${environment.skribenten}/personvern`, { referer: `${environment.penny}/sak/123?valg=42` });
      await expect
        .poll(() => events.find((event) => event.type === "event" && !event.payload.name))
        .toMatchObject({
          payload: { url: "/personvern", referrer: environment.penny },
        });
    });

    test("bruker Pennys cookie på sidevisninger og hendelser gjennom trackEvent", async ({
      context,
      page,
      baseURL,
    }) => {
      const events = await interceptAnalytics(context, baseURL as string, environment.skribenten, environment.policy);
      await setupSakStubs(page);
      await page.addInitScript(() => {
        window.open = () => null;
      });
      const now = new Date();
      const expires = Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 1, 1) / 1000;
      await context.addCookies([
        {
          name: COOKIE_NAME,
          value: PENNY_ID,
          domain: `.${environment.domain}`,
          path: "/",
          secure: true,
          sameSite: "Lax",
          expires,
        },
      ]);
      await page.route("**/sak/123456/bestillBrev/exstream/eblankett", (route) =>
        route.fulfill({ path: "test/e2e/fixtures/bestillBrevEblankett.json", contentType: "application/json" }),
      );

      await page.goto(`${environment.skribenten}/saksnummer/123456/brevvelger?templateId=E001&enhetsId=4815#fragment`);
      await expect(page).toHaveURL(/\/brevvelger\/mal\/E001\?enhetsId=%224815%22#fragment$/);
      await expect
        .poll(() =>
          events.find(
            (event) => event.type === "event" && !event.payload.name && event.payload.url.endsWith("/mal/E001"),
          ),
        )
        .toMatchObject({
          type: "event",
          payload: { url: "/saksnummer/:saksId/brevvelger/mal/E001", title: "/saksnummer/:saksId/brevvelger/mal/E001" },
        });
      await page.getByRole("textbox", { name: "Mottaker" }).fill("Testmottaker");
      await page.getByTestId("order-letter").click();
      await expect
        .poll(() => events.find((event) => event.payload.name === "brev opprettet"))
        .toMatchObject({
          type: "event",
          payload: {
            id: PENNY_ID,
            website: WEBSITE_ID,
            url: "/saksnummer/:saksId/brevvelger/mal/E001",
            data: { brevkode: "E001", brevsystem: "exstream", landkode: "NOR" },
          },
        });
      expect(events.every((event) => event.payload.id === PENNY_ID && event.payload.website === WEBSITE_ID)).toBe(true);
      const cookies = (await context.cookies()).filter((cookie) => cookie.name === COOKIE_NAME);
      expect(cookies).toHaveLength(1);
      expect(cookies[0].expires).toBe(expires);

      for (const [path, url, referrer] of [
        [
          "/saksnummer/123456/brevvelger/mal/UKJENT_KODE",
          "/saksnummer/:saksId/brevvelger/mal/:templateId",
          "/saksnummer/:saksId/brevvelger/mal/E001",
        ],
        [
          "/saksnummer/123456/brevvelger/kladd/987654",
          "/saksnummer/:saksId/brevvelger/kladd/:kladdId",
          "/saksnummer/:saksId/brevvelger/mal/:templateId",
        ],
        [
          "/saksnummer/123456/brev/987654/vedlegg/abc?enhetsId=4815#fragment",
          "/saksnummer/:saksId/brev/:brevId/vedlegg/:vedleggId",
          "/saksnummer/:saksId/brevvelger/kladd/:kladdId",
        ],
      ]) {
        await page.evaluate((path) => history.pushState({}, "", path), path);
        await expect
          .poll(() =>
            events.find((event) => event.type === "event" && !event.payload.name && event.payload.url === url),
          )
          .toMatchObject({ payload: { referrer } });
      }
    });

    test("lager felles cookie før første sidevisning og observerer endringer fra Penny", async ({
      context,
      page,
      baseURL,
    }) => {
      const events = await interceptAnalytics(context, baseURL as string, environment.skribenten, environment.policy);
      await setupSakStubs(page);
      const now = new Date();
      // Cookie expiry uses the real browser clock, so keep both simulated months in the future.
      const beforeRollover = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 2, 0, 12));
      const afterRollover = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 2, 1, 12));
      const initialExpiry = Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 2, 1) / 1000;
      const renewedExpiry = Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 3, 1) / 1000;
      await page.clock.setFixedTime(beforeRollover);
      await page.goto(`${environment.skribenten}/personvern`);
      await expect.poll(() => events.some((event) => event.type === "event" && !event.payload.name)).toBe(true);

      const cookies = (await context.cookies()).filter((cookie) => cookie.name === COOKIE_NAME);
      expect(cookies).toHaveLength(1);
      const cookie = cookies[0];
      expect(cookie).toMatchObject({
        domain: `.${environment.domain}`,
        path: "/",
        secure: true,
        sameSite: "Lax",
        httpOnly: false,
        expires: initialExpiry,
      });
      expect(cookie.value).toMatch(/^[0-9a-f-]{36}$/);
      const identifyIndex = events.findIndex((event) => event.type === "identify");
      const pageviewIndex = events.findIndex((event) => event.type === "event" && !event.payload.name);
      expect(identifyIndex).toBeGreaterThanOrEqual(0);
      expect(pageviewIndex).toBeGreaterThan(identifyIndex);
      expect(events[identifyIndex].payload.id).toBe(cookie.value);
      expect(events[pageviewIndex].payload.id).toBe(cookie.value);
      expect(events[pageviewIndex].payload.website).toBe(WEBSITE_ID);
      expect(events[pageviewIndex].payload.referrer).toBe("");

      await page.evaluate(() => {
        history.pushState({}, "", `${location.pathname}?innblikk-e2e=navigation`);
      });
      await expect
        .poll(() => events.filter((event) => event.type === "event" && !event.payload.name).length)
        .toBeGreaterThan(1);
      const navigationPageview = events.findLast((event) => event.type === "event" && !event.payload.name);
      expect(navigationPageview?.payload.id).toBe(cookie.value);

      await context.route(`${environment.penny}/**`, (route) =>
        route.fulfill({ contentType: "text/html", body: "<!doctype html><title>Penny cookie test</title>" }),
      );
      const penny = await context.newPage();
      await penny.goto(environment.penny);
      expect(await penny.evaluate(() => document.cookie)).toContain(`${COOKIE_NAME}=${cookie.value}`);
      await penny.evaluate(
        ({ name, value, domain }) => {
          // biome-ignore lint/suspicious/noDocumentCookie: Simulates Penny writing its shared-domain cookie.
          document.cookie = `${name}=${value}; Domain=${domain}; Path=/; Secure; SameSite=Lax`;
        },
        { name: COOKIE_NAME, value: NEXT_ID, domain: environment.domain },
      );
      await page.evaluate(() => globalThis.sporing?.track("tekst limt inn", { antallTegn: 12 }));
      await expect
        .poll(() => events.find((event) => event.payload.name === "tekst limt inn"))
        .toMatchObject({
          payload: { id: NEXT_ID, website: WEBSITE_ID, data: { antallTegn: 12 } },
        });
      const changedIdentityIndex = events.findIndex(
        (event) => event.type === "identify" && event.payload.id === NEXT_ID,
      );
      const changedEventIndex = events.findIndex((event) => event.payload.name === "tekst limt inn");
      expect(changedIdentityIndex).toBeGreaterThanOrEqual(0);
      expect(changedEventIndex).toBeGreaterThan(changedIdentityIndex);

      await page.evaluate(() => {
        const button = document.createElement("button");
        button.dataset.sporingEvent = "innblikk e2e dom tracking";
        document.body.append(button);
        button.click();
      });
      await expect
        .poll(() => events.find((event) => event.payload.name === "innblikk e2e dom tracking"))
        .toMatchObject({ type: "event", payload: { id: NEXT_ID, website: WEBSITE_ID } });

      // Simulate the browser expiring the cookie while Skribenten stays open across month-end.
      await context.clearCookies({ name: COOKIE_NAME });
      await page.clock.setFixedTime(afterRollover);
      await page.evaluate(() => globalThis.sporing?.track("tekst erstattet"));
      await expect.poll(() => events.find((event) => event.payload.name === "tekst erstattet")).toBeDefined();
      const renewed = (await context.cookies()).find((entry) => entry.name === COOKIE_NAME);
      expect(renewed?.value).not.toBe(cookie.value);
      expect(renewed?.value).not.toBe(NEXT_ID);
      expect(renewed?.expires).toBe(renewedExpiry);
      expect(events.find((event) => event.payload.name === "tekst erstattet")?.payload.id).toBe(renewed?.value);
      const renewedIdentityIndex = events.findIndex(
        (event) => event.type === "identify" && event.payload.id === renewed?.value,
      );
      const renewedEventIndex = events.findIndex((event) => event.payload.name === "tekst erstattet");
      expect(renewedIdentityIndex).toBeGreaterThanOrEqual(0);
      expect(renewedEventIndex).toBeGreaterThan(renewedIdentityIndex);
    });
  });
}
