import { expect, type Page, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";
import { type AnalyticsEvent, interceptAnalytics, SCRIPT_URL, WEBSITE_ID } from "~test/e2e/support/innblikk";
import { brevInfo, brevResponse } from "~test/support/brevFixtures";

test.use({ timezoneId: "UTC" });

const COOKIE_NAME = "pensjon-psak-innblikk-uuid";
const PENNY_ID = "ec458791-8536-41b6-bf86-a5fe83226946";
const NEXT_ID = "f1b85a1a-86fe-4bcc-af02-a287defeb106";

function visits(events: AnalyticsEvent[]) {
  return events
    .filter(({ type, payload }) => type === "event" && !payload.name)
    .map(({ payload: { url, referrer } }) => [url, referrer]);
}

function navigate(page: Page, href: string) {
  return page.evaluate((href) => globalThis.window.__TSR_ROUTER__?.navigate({ href }), href);
}

test("teller fullførte navigasjoner i rekkefølge, også ved bytte av kladd og tilbake/frem", async ({
  context,
  page,
  baseURL,
}) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  const source = "https://pensjon-psak-q2.intern.dev.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "q2");
  await setupSakStubs(page);
  const mal = "/saksnummer/:saksId/brevvelger/mal/eblankett/E001";
  const kladd = "/saksnummer/:saksId/brevvelger/kladd/:kladdId";
  await page.route("**/sak/123456/brev", (route) =>
    route.fulfill({ json: [brevInfo({ id: 1 }), brevInfo({ id: 2 })] }),
  );
  await page.goto(`${origin}/saksnummer/123456/brevvelger?templateId=E001`, { referer: source });
  await expect.poll(() => visits(events)).toEqual([[mal, source]]);

  await page.clock.install();
  await page.evaluate(async () => {
    const router = globalThis.window.__TSR_ROUTER__;
    if (!router) throw new Error("Ruteren mangler");
    await router.preloadRoute({ to: "/personvern" });
    await router.navigate({ href: `${location.pathname}?enhetsId=4815`, replace: true });
    await router.navigate({ href: `${location.pathname}${location.search}#fragment`, replace: true });
    await router.navigate({ href: "/saksnummer/123456/brevvelger/kladd/1" });
    await router.navigate({ href: "/saksnummer/123456/brevvelger/kladd/2" });
    await router.navigate({ to: "/personvern", replace: true });
  });
  const expected = [
    [mal, source],
    [kladd, mal],
    [kladd, kladd],
    ["/personvern", kladd],
  ];
  await expect.poll(() => visits(events)).toEqual(expected);
  await page.goBack();
  await expect.poll(() => visits(events)).toEqual([...expected, [kladd, "/personvern"]]);
  await page.evaluate(() => {
    const button = document.createElement("button");
    button.dataset.sporingEvent = "innblikk e2e dom tracking";
    button.dataset.sporingEventValg = "kladd";
    document.body.append(button);
    button.click();
  });
  await expect
    .poll(() => events.find(({ payload }) => payload.name === "innblikk e2e dom tracking")?.payload)
    .toMatchObject({ url: kladd, referrer: "/personvern", data: { valg: "kladd" } });
  await page.goForward();
  await expect(page).toHaveURL(`${origin}/personvern`);
  // Let the pinned SDK's own history timers expire before checking the final count.
  await page.clock.runFor(350);
  await expect.poll(() => visits(events)).toEqual([...expected, [kladd, "/personvern"], ["/personvern", kladd]]);
});

test("utelater en navigasjon som avbrytes mens saken lastes", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten.intern.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  await setupSakStubs(page);
  const release = Promise.withResolvers<void>();
  await page.route("**/sak/123456", async (route) => {
    await release.promise;
    await route.fallback();
  });
  await page.goto(`${origin}/personvern`);
  await expect.poll(() => visits(events)).toEqual([["/personvern", ""]]);
  const started = page.waitForRequest("**/sak/123456");
  const pending = navigate(page, "/saksnummer/123456/brevvelger");
  try {
    await started;
    await navigate(page, "/saksnummer");
  } finally {
    release.resolve();
  }
  await pending;
  await expect
    .poll(() => visits(events))
    .toEqual([
      ["/personvern", ""],
      ["/saksnummer/", "/personvern"],
    ]);
});

test("registrerer tiden i brevvelger og brevbehandler på siden brukeren forlater", async ({
  context,
  page,
  baseURL,
}) => {
  const origin = "https://pensjon-skribenten.intern.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  await setupSakStubs(page);
  const start = Date.now();
  await page.clock.setFixedTime(start);
  await page.goto(`${origin}/saksnummer/123456/brevvelger/mal/eblankett/E001`);
  const mal = "/saksnummer/:saksId/brevvelger/mal/eblankett/E001";
  const kladd = "/saksnummer/:saksId/brevvelger/kladd/:kladdId";
  const behandler = "/saksnummer/:saksId/brevbehandler";
  const valgtBrev = `${behandler}/brev/:brevId`;
  await expect.poll(() => visits(events)).toEqual([[mal, ""]]);

  await page.clock.setFixedTime(start + 60_000);
  await navigate(page, "/saksnummer/123456/brevvelger/kladd/1");
  await page.clock.setFixedTime(start + 95_000);
  await navigate(page, "/saksnummer/123456/brevbehandler");
  await page.clock.setFixedTime(start + 105_000);
  await navigate(page, "/saksnummer/123456/brevbehandler/brev/1");
  await expect.poll(() => visits(events).at(-1)).toEqual([valgtBrev, behandler]);
  await page.clock.setFixedTime(start + 120_000);
  await navigate(page, "/personvern");
  await page.goBack();
  await expect.poll(() => visits(events).at(-1)).toEqual([valgtBrev, "/personvern"]);
  await page.clock.setFixedTime(start + 160_000);
  await page.goForward();

  await expect
    .poll(() => events.map(({ payload }) => payload).filter(({ name }) => name?.startsWith("tid brukt i ")))
    .toMatchObject([
      {
        name: "tid brukt i brevvelger",
        url: kladd,
        referrer: mal,
        data: { varighetSekunder: 95, varighetMinutter: 2 },
      },
      {
        name: "tid brukt i brevbehandler",
        url: valgtBrev,
        referrer: behandler,
        data: { varighetSekunder: 25, varighetMinutter: 0 },
      },
      {
        name: "tid brukt i brevbehandler",
        url: valgtBrev,
        referrer: "/personvern",
        data: { varighetSekunder: 40, varighetMinutter: 1 },
      },
    ]);
});

for (const { name, editor, maskedEditor, attest } of [
  { name: "tid brukt i editor", editor: "brev/1", maskedEditor: "brev/:brevId", attest: false },
  {
    name: "tid brukt i attestering",
    editor: "attester/1/redigering",
    maskedEditor: "attester/:brevId/redigering",
    attest: true,
  },
]) {
  test(`${name} beholder redigeringssiden når brukeren går tilbake under lagring`, async ({
    page,
    context,
    baseURL,
  }) => {
    const events = await interceptAnalytics(context, baseURL as string);
    await setupSakStubs(page);
    const brev = brevResponse({ info: brevInfo({ saksId: 123456 }) });
    const api = `**/sak/123456/brev/1${attest ? "/attestering" : ""}`;
    await page.route(`${api}?reserver=true`, (route) => route.fulfill({ json: brev }));
    await page.route("**/redigertBrev?frigiReservasjon=false", (route) =>
      route.fulfill({ json: { ...brev, redigertBrev: route.request().postDataJSON() } }),
    );
    const releaseSave = Promise.withResolvers<void>();
    await page.route(`${api}?frigiReservasjon=true`, async (route) => {
      await releaseSave.promise;
      await route.fulfill({ json: { ...brev, ...route.request().postDataJSON() } });
    });

    // A failed lookup isn't cached, so Back starts a new loader while the editor is still mounted.
    const lookup = "**/brev/2/info";
    await page.route(lookup, (route) => route.fulfill({ status: 404, json: {} }));
    await page.goto("/aapne/brev/2");
    const referrer = "/aapne/brev/:brevId";
    await expect.poll(() => visits(events).at(-1)).toEqual([referrer, ""]);

    const start = Date.now();
    await page.clock.setFixedTime(start);
    await navigate(page, `/saksnummer/123456/${editor}`);
    const url = `/saksnummer/:saksId/${maskedEditor}`;
    await expect.poll(() => visits(events).at(-1)).toEqual([url, referrer]);
    if (attest) await page.getByRole("textbox", { name: "Underskrift" }).fill("Test Attestant");

    const releaseLookup = Promise.withResolvers<void>();
    await page.route(lookup, async (route) => {
      await releaseLookup.promise;
      await route.fallback();
    });
    try {
      const saving = page.waitForRequest(`${api}?frigiReservasjon=true`);
      await page.getByRole("button", { name: "Fortsett", exact: true }).click();
      await saving;
      const loading = page.waitForRequest(lookup);
      await page.goBack();
      await loading;
      expect(events.some(({ payload }) => payload.name === name)).toBe(false);
      await page.clock.setFixedTime(start + 95_000);
      releaseSave.resolve();
      await expect
        .poll(() => events.find(({ payload }) => payload.name === name)?.payload)
        .toMatchObject({
          url,
          referrer,
          data: {
            brevId: brev.info.id,
            brevkode: brev.info.brevkode,
            spraak: brev.info.spraak,
            varighetSekunder: 95,
            varighetMinutter: 2,
          },
        });
      if (attest) {
        await expect
          .poll(() => events.find(({ payload }) => payload.name === "brev attestert")?.payload)
          .toMatchObject({ url, referrer });
      }
    } finally {
      releaseSave.resolve();
      releaseLookup.resolve();
    }
  });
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
  await page.route("**/brev/42/info", (route) =>
    route.fulfill({ json: { ...brevInfo(), saksId: 123456, status: { type: "Klar" } } }),
  );
  await page.goto(`${origin}/aapne/brev/ugyldig`, { waitUntil: "domcontentloaded" });
  try {
    await expect(page.getByRole("heading", { name: "Ugyldig lenke fra Pesys" })).toBeVisible();
    await navigate(page, "/aapne/brev/42");
    await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler\/brev\/42(?:[?#]|$)/);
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
  await expect
    .poll(() => events.find(({ payload }) => payload.name === "pesys omdirigering")?.payload)
    .toMatchObject({
      url: "/aapne/brev/:brevId",
      referrer: "/aapne/brev/:brevId",
      data: { destinasjon: "brevbehandler" },
    });
  await expect
    .poll(() => visits(events))
    .toEqual([
      ["/aapne/brev/:brevId", ""],
      ["/saksnummer/:saksId/brevbehandler/brev/:brevId", "/aapne/brev/:brevId"],
    ]);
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
    test("første sidevisning bruker miljøets sporingsskript og henvisningsregler", async ({
      context,
      page,
      baseURL,
    }) => {
      const events = await interceptAnalytics(context, baseURL as string, environment.skribenten, environment.policy);
      const vite = process.env.E2E_UI_MODE === "true";
      const useDevScript = vite || environment.policy === "q2";
      const referrer = vite && environment.policy === "prod" ? "<ekstern>" : environment.penny;
      await setupSakStubs(page);
      const script = page.waitForRequest(SCRIPT_URL);
      await page.goto(`${environment.skribenten}/personvern`, { referer: `${environment.penny}/sak/123?valg=42` });
      expect((await script).url()).toBe(
        `https://cdn.nav.no/team-researchops/sporing/${useDevScript ? "sporing-dev" : "sporing"}.js`,
      );
      await expect
        .poll(() => events.find((event) => event.type === "event" && !event.payload.name))
        .toMatchObject({
          payload: { url: "/personvern", referrer },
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
      await expect(page).toHaveURL(/\/brevvelger\/mal\/eblankett\/E001\?enhetsId=%224815%22#fragment$/);
      const mal = "/saksnummer/:saksId/brevvelger/mal/eblankett/E001";
      await expect
        .poll(() => events.find((event) => event.type === "event" && !event.payload.name && event.payload.url === mal))
        .toMatchObject({
          type: "event",
          payload: { url: mal, title: mal },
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
            url: mal,
            data: { brevkode: "E001", brevsystem: "exstream", landkode: "NOR" },
          },
        });
      expect(events.every((event) => event.payload.id === PENNY_ID && event.payload.website === WEBSITE_ID)).toBe(true);
      const cookies = (await context.cookies()).filter((cookie) => cookie.name === COOKIE_NAME);
      expect(cookies).toHaveLength(1);
      expect(cookies[0].expires).toBe(expires);

      for (const [path, url, referrer] of [
        [
          "/saksnummer/123456/brevvelger/mal/eblankett/UKJENT_KODE",
          "/saksnummer/:saksId/brevvelger/mal/eblankett/:templateId",
          mal,
        ],
        [
          "/saksnummer/123456/brevvelger/kladd/987654",
          "/saksnummer/:saksId/brevvelger/kladd/:kladdId",
          "/saksnummer/:saksId/brevvelger/mal/eblankett/:templateId",
        ],
        [
          "/saksnummer/123456/brev/987654/vedlegg/abc?enhetsId=4815#fragment",
          "/saksnummer/:saksId/brev/:brevId/vedlegg/:vedleggId",
          "/saksnummer/:saksId/brevvelger/kladd/:kladdId",
        ],
      ]) {
        await navigate(page, path);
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

test("sends attribute and explicit clicks to Innblikk in the same format", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "q2");
  await setupSakStubs(page);
  const brevvelgerRoute = "/saksnummer/:saksId/brevvelger";
  await page.goto(`${origin}/saksnummer/123456/brevvelger`);
  const clicks = () => events.filter(({ payload }) => payload.name === "navigere").map(({ payload }) => payload);

  await page.getByRole("button", { name: "Vedtaksbrev" }).click();
  await expect
    .poll(clicks)
    .toEqual([
      expect.objectContaining({ url: brevvelgerRoute, data: { lenketekst: "Vedtaksbrev", komponent: "brevvelger" } }),
    ]);

  await page.evaluate(() => Object.assign(globalThis, { __noFullReload: true }));
  await page.getByRole("link", { name: "Skribenten" }).click();
  await expect.poll(clicks).toHaveLength(2);
  expect(clicks()[1]).toMatchObject({
    url: brevvelgerRoute,
    data: { lenketekst: "Skribenten", komponent: "toppmeny", destinasjon: "/" },
  });
  expect(Object.keys(clicks()[1])).toEqual(Object.keys(clicks()[0]));
  // The router link should still navigate without the tracking script reloading the page.
  await expect(page).not.toHaveURL(/brevvelger/);
  expect(await page.evaluate(() => "__noFullReload" in globalThis)).toBe(true);
});

test("sends the template name as lenketekst when selecting a brevmal", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "q2");
  await setupSakStubs(page);
  await page.goto(`${origin}/saksnummer/123456/brevvelger`);

  const template = page.getByTestId("brevmal-button").first();
  if (!(await template.isVisible())) {
    await page.locator(".aksel-accordion__header").first().click();
  }
  await expect(template).toBeVisible();
  const templateName = (await template.locator(".aksel-body-short").first().textContent())?.trim() ?? "";
  expect(templateName).not.toBe("");
  await template.click();

  await expect
    .poll(() => events.filter(({ payload }) => payload.name === "navigere").map(({ payload }) => payload.data))
    .toEqual([{ lenketekst: templateName, komponent: "brevvelger" }]);
});

test("tracks navigation buttons without route parameters or search values", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "q2");
  await setupSakStubs(page);
  await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
    route.fulfill({ status: 404 }),
  );
  await page.goto(`${origin}/saksnummer/123456/brev/1?enhetsId=1234&vedtaksId=98765`);
  await page.getByRole("button", { name: "Gå til brevbehandler" }).click();
  await expect(page).toHaveURL(/\/saksnummer\/123456\/brevbehandler/);
  await expect
    .poll(() => events.filter(({ payload }) => payload.name === "navigere").map(({ payload }) => payload.data))
    .toEqual([
      {
        lenketekst: "Gå til brevbehandler",
        komponent: "brev låst",
        destinasjon: "/saksnummer/:saksId/brevbehandler",
      },
    ]);
});

test("navigation buttons do not wait for tracking", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  await interceptAnalytics(context, baseURL as string, origin, "q2");
  await setupSakStubs(page);
  await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
    route.fulfill({ status: 404 }),
  );
  await page.goto(`${origin}/saksnummer/123456/brev/1`);
  await page.evaluate(() => {
    globalThis.sanitizeSkribentenInnblikkPayload = () => new Promise(() => {});
  });
  await page.getByRole("button", { name: "Gå til brevvelger" }).click();
  await expect(page).toHaveURL(/\/saksnummer\/123456\/brevvelger/);
});

test("buffers attribute clicks while the tracking script loads without tracking them twice", async ({
  context,
  page,
  baseURL,
}) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "q2");
  let releaseScript: () => void = () => {};
  const scriptReleased = new Promise<void>((resolve) => {
    releaseScript = resolve;
  });
  await context.route(SCRIPT_URL, async (route) => {
    await scriptReleased;
    await route.fallback();
  });
  await setupSakStubs(page);
  await page.goto(`${origin}/saksnummer/123456/brevvelger`, { waitUntil: "domcontentloaded" });
  const clicks = () => events.filter(({ payload }) => payload.name === "navigere").map(({ payload }) => payload);
  try {
    await page.getByRole("button", { name: "Vedtaksbrev" }).click();
    expect(clicks()).toHaveLength(0);
  } finally {
    releaseScript();
  }
  await expect.poll(clicks).toHaveLength(1);
  expect(clicks()[0]).toMatchObject({
    url: "/saksnummer/:saksId/brevvelger",
    data: { lenketekst: "Vedtaksbrev", komponent: "brevvelger" },
  });
  await page.getByRole("button", { name: "Vedtaksbrev" }).click();
  await expect.poll(clicks).toHaveLength(2);
});

test("tracks clearing search without sending the search text", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  const events = await interceptAnalytics(context, baseURL as string, origin, "q2");
  await setupSakStubs(page);
  await page.goto(`${origin}/saksnummer/123456/brevvelger`);
  await page.getByTestId("brevmal-search").fill("eksempel på privat søketekst");
  await page.getByRole("button", { name: "Tøm feltet" }).click();
  await expect
    .poll(() => events.filter(({ payload }) => payload.name === "navigere").map(({ payload }) => payload.data))
    .toEqual([{ lenketekst: "Tøm søk etter brevmal", komponent: "brevvelger" }]);
});

test("allows links to navigate when tracking does not respond", async ({ context, page, baseURL }) => {
  const origin = "https://pensjon-skribenten-web-q2.ansatt.dev.nav.no";
  await interceptAnalytics(context, baseURL as string, origin, "q2");
  await page.route("https://www.datatilsynet.no/", (route) => route.fulfill({ contentType: "text/html", body: "OK" }));
  await page.goto(`${origin}/personvern`);
  await page.evaluate(() => {
    globalThis.sanitizeSkribentenInnblikkPayload = () => new Promise(() => {});
  });
  await page.getByRole("link", { name: "Datatilsynet" }).click();
  await expect(page).toHaveURL("https://www.datatilsynet.no/");
});
