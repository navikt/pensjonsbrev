import { expect, type Page, test } from "@playwright/test";

import { setupSakStubs } from "~test/e2e/support/helpers";
import { type AnalyticsEvent, interceptAnalytics } from "~test/e2e/support/innblikk";
import { brevInfo, brevResponse } from "~test/support/brevFixtures";

const origin = "https://pensjon-skribenten.intern.nav.no";
const chooser = "/saksnummer/:saksId/brevvelger";
const draft = `${chooser}/kladd/:kladdId`;
const handler = "/saksnummer/:saksId/brevbehandler";

function visibleEvents(events: AnalyticsEvent[]) {
  return events.filter(({ payload }) => payload.name === "synlig tid på side").map(({ payload }) => payload);
}

async function setTime(page: Page, time: number) {
  await page.evaluate((value) => {
    (globalThis as unknown as { testNow: number }).testNow = value;
  }, time);
}

async function navigate(page: Page, href: string) {
  await page.evaluate((value) => globalThis.window.__TSR_ROUTER__?.navigate({ href: value }), href);
}

async function installClock(page: Page) {
  await page.addInitScript(() => {
    const state = globalThis as unknown as { testNow: number; testVisibility: DocumentVisibilityState };
    state.testNow = 0;
    state.testVisibility = "visible";
    Object.defineProperty(performance, "now", { value: () => state.testNow });
    Object.defineProperty(document, "visibilityState", { get: () => state.testVisibility });
  });
}

async function visibility(page: Page, value: DocumentVisibilityState) {
  await page.evaluate((state) => {
    (globalThis as unknown as { testVisibility: DocumentVisibilityState }).testVisibility = state;
    document.dispatchEvent(new Event("visibilitychange"));
  }, value);
}

test("separates visits, hides, restores and back/forward without counting hidden time", async ({
  page,
  context,
  baseURL,
}) => {
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  await setupSakStubs(page);
  await installClock(page);
  await page.goto(`${origin}/saksnummer/123456/brevvelger`);
  await expect.poll(() => events.some(({ payload }) => payload.url === chooser)).toBe(true);
  await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));

  await setTime(page, 1000);
  await page.evaluate(async () => {
    const router = globalThis.window.__TSR_ROUTER__;
    await router?.preloadRoute({ to: "/personvern" });
    await router?.navigate({ href: `${location.pathname}?enhetsId=4815#fragment`, replace: true });
  });
  await visibility(page, "hidden");
  await page.evaluate(() => globalThis.dispatchEvent(new PageTransitionEvent("pagehide", { persisted: true })));
  await setTime(page, 11000);
  await page.evaluate(() => globalThis.dispatchEvent(new PageTransitionEvent("pageshow", { persisted: true })));
  await visibility(page, "visible");
  await setTime(page, 13000);
  await navigate(page, "/saksnummer/123456/brevvelger/kladd/1");
  await setTime(page, 14000);
  await navigate(page, "/saksnummer/123456/brevvelger/kladd/2");
  await setTime(page, 16000);
  await navigate(page, "/saksnummer/123456/brevbehandler");
  await setTime(page, 19000);
  await page.goBack();
  await expect.poll(() => events.filter(({ type, payload }) => type === "event" && !payload.name).length).toBe(5);
  await setTime(page, 20000);
  await page.goForward();
  await expect.poll(() => events.filter(({ type, payload }) => type === "event" && !payload.name).length).toBe(6);
  await setTime(page, 21000);
  await page.evaluate(() => {
    const fetch = globalThis.fetch;
    globalThis.fetch = (...args) => {
      const body = JSON.parse(String(args[1]?.body ?? "{}"));
      if (
        body.payload?.name === "synlig tid på side" &&
        body.payload.url === "/saksnummer/:saksId/brevbehandler" &&
        body.payload.referrer === "/saksnummer/:saksId/brevvelger/kladd/:kladdId"
      ) {
        sessionStorage.setItem(
          "test-exit-event",
          JSON.stringify({ data: body.payload.data, keepalive: args[1]?.keepalive }),
        );
      }
      return fetch(...args);
    };
  });
  await page.reload();
  // Playwright routing can lose requests from the discarded document; observe the SDK fetch at its boundary.
  expect(await page.evaluate(() => JSON.parse(sessionStorage.getItem("test-exit-event") ?? "null"))).toEqual({
    data: { side: "brevbehandler", varighetMs: 1000 },
    keepalive: true,
  });

  await expect
    .poll(() => visibleEvents(events).slice(0, 6))
    .toMatchObject([
      { url: chooser, referrer: "", data: { side: "brevvelger", varighetMs: 1000 } },
      { url: chooser, referrer: "", data: { side: "brevvelger", varighetMs: 2000 } },
      { url: draft, referrer: chooser, data: { side: "brevvelger", varighetMs: 1000 } },
      { url: draft, referrer: draft, data: { side: "brevvelger", varighetMs: 2000 } },
      { url: handler, referrer: draft, data: { side: "brevbehandler", varighetMs: 3000 } },
      { url: draft, referrer: handler, data: { side: "brevvelger", varighetMs: 1000 } },
    ]);
  expect(visibleEvents(events).length).toBeLessThanOrEqual(7);
  expect(JSON.stringify(visibleEvents(events))).not.toContain("123456");
});

test("keeps a template visit through preloads, query changes and a canceled navigation", async ({
  page,
  context,
  baseURL,
}) => {
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  await setupSakStubs(page);
  await installClock(page);
  await page.goto(`${origin}/saksnummer/123456/brevvelger/mal/eblankett/E001`);
  const template = `${chooser}/mal/eblankett/E001`;
  await expect.poll(() => events.some(({ payload }) => payload.url === template)).toBe(true);
  await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));
  const release = Promise.withResolvers<void>();
  const requested = Promise.withResolvers<void>();
  await page.route("**/sak/654321", async (route) => {
    requested.resolve();
    await release.promise;
    await route.fulfill({ status: 404 });
  });
  await setTime(page, 1000);
  await page.evaluate(async () => {
    const router = globalThis.window.__TSR_ROUTER__;
    await router?.preloadRoute({ to: "/personvern" });
    await router?.navigate({ href: `${location.pathname}?enhetsId=4815#fragment`, replace: true });
  });
  const pending = navigate(page, "/saksnummer/654321/brevvelger");
  try {
    await requested.promise;
    await setTime(page, 3000);
    await navigate(page, "/personvern");
  } finally {
    release.resolve();
  }
  await pending;
  await expect
    .poll(() => visibleEvents(events))
    .toMatchObject([{ url: template, referrer: "", data: { side: "brevvelger", varighetMs: 3000 } }]);
});

for (const { pageType, route, api } of [
  { pageType: "editor", route: "brev/1", api: "brev/1" },
  { pageType: "attestering", route: "attester/1/redigering", api: "brev/1/attestering" },
]) {
  test(`${pageType} starts only after the document is available`, async ({ page, context, baseURL }) => {
    const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
    await setupSakStubs(page);
    await installClock(page);
    const release = Promise.withResolvers<void>();
    const requested = Promise.withResolvers<void>();
    await page.route(`**/sak/123456/${api}?reserver=true`, async (route) => {
      requested.resolve();
      await release.promise;
      await route.fulfill({ json: brevResponse({ info: brevInfo({ saksId: 123456 }) }) });
    });
    await page.goto(`${origin}/saksnummer/123456/${route}`);
    await requested.promise;
    await setTime(page, 5000);
    await visibility(page, "hidden");
    expect(visibleEvents(events)).toHaveLength(0);
    await visibility(page, "visible");
    release.resolve();
    await expect(page.getByRole("button", { name: "Fortsett", exact: true })).toBeVisible();
    // Let React's readiness effect run before advancing the monotonic clock.
    await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));
    await setTime(page, 8000);
    await navigate(page, "/saksnummer/123456/brevbehandler");
    await expect.poll(() => visibleEvents(events).length).toBe(1);
    expect(visibleEvents(events)[0]).toMatchObject({ data: { side: pageType, varighetMs: 3000 } });
  });

  test(`${pageType} does not count an error view`, async ({ page, context, baseURL }) => {
    const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
    await setupSakStubs(page);
    await installClock(page);
    await page.route(`**/sak/123456/${api}?reserver=true`, (route) => route.fulfill({ status: 404, json: {} }));
    await page.goto(`${origin}/saksnummer/123456/${route}`);
    await expect(
      page.getByText(
        pageType === "editor" ? "Finner ikke brevet i databasen" : "En feil skjedde ved henting av vedtaksbrev",
      ),
    ).toBeVisible();
    await setTime(page, 5000);
    await navigate(page, "/saksnummer/123456/brevbehandler");
    expect(visibleEvents(events)).toHaveLength(0);
  });
}

test("waits for the selected attachment rather than counting its loading view", async ({ page, context, baseURL }) => {
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  await setupSakStubs(page);
  await installClock(page);
  await page.route("**/sak/123456/brev/1?reserver=true", (route) =>
    route.fulfill({ json: brevResponse({ info: brevInfo({ saksId: 123456 }) }) }),
  );
  await page.route("**/sak/123456/brev/1/redigerbareVedlegg", (route) =>
    route.fulfill({ json: [{ vedleggId: "private-attachment", tittel: "Attachment" }] }),
  );
  const release = Promise.withResolvers<void>();
  const requested = Promise.withResolvers<void>();
  await page.route("**/sak/123456/brev/1/redigerbareVedlegg/private-attachment", async (route) => {
    requested.resolve();
    await release.promise;
    await route.fulfill({
      json: {
        includeSakspart: false,
        title: {
          text: [{ type: "LITERAL", id: 1, text: "Attachment ready", editedText: null, tags: [] }],
          deletedContent: [],
        },
        blocks: [],
        deletedBlocks: [],
      },
    });
  });
  await page.goto(`${origin}/saksnummer/123456/brev/1`);
  await expect(page.getByRole("button", { name: "Fortsett", exact: true })).toBeVisible();
  await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));
  await setTime(page, 1000);
  await navigate(page, "/saksnummer/123456/brev/1/vedlegg/private-attachment");
  await requested.promise;
  await setTime(page, 6000);
  release.resolve();
  await expect(page.getByText("Attachment ready")).toBeVisible();
  await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));
  await setTime(page, 8000);
  await navigate(page, "/saksnummer/123456/brevbehandler");
  await expect.poll(() => visibleEvents(events).length).toBe(2);
  expect(visibleEvents(events)).toMatchObject([
    { url: "/saksnummer/:saksId/brev/:brevId", data: { side: "editor", varighetMs: 1000 } },
    {
      url: "/saksnummer/:saksId/brev/:brevId/vedlegg/:vedleggId",
      referrer: "/saksnummer/:saksId/brev/:brevId",
      data: { side: "editor", varighetMs: 2000 },
    },
  ]);
  expect(JSON.stringify(visibleEvents(events))).not.toContain("private-attachment");
});

test("does not reuse readiness from one editor while another draft loads", async ({ page, context, baseURL }) => {
  const events = await interceptAnalytics(context, baseURL as string, origin, "prod");
  await setupSakStubs(page);
  await installClock(page);
  const brev = brevResponse({ info: brevInfo({ saksId: 123456 }) });
  await page.route("**/sak/123456/brev/1?reserver=true", (route) => route.fulfill({ json: brev }));
  const release = Promise.withResolvers<void>();
  const requested = Promise.withResolvers<void>();
  await page.route("**/sak/123456/brev/2?reserver=true", async (route) => {
    requested.resolve();
    await release.promise;
    await route.fulfill({ json: { ...brev, info: { ...brev.info, id: 2 } } });
  });
  await page.goto(`${origin}/saksnummer/123456/brev/1`);
  await expect(page.getByRole("button", { name: "Fortsett", exact: true })).toBeVisible();
  await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));
  await setTime(page, 1000);
  await navigate(page, "/saksnummer/123456/brev/2");
  await requested.promise;
  await setTime(page, 6000);
  release.resolve();
  await expect(page.getByRole("button", { name: "Fortsett", exact: true })).toBeVisible();
  await page.evaluate(() => new Promise((resolve) => setTimeout(resolve, 50)));
  await setTime(page, 8000);
  await navigate(page, "/saksnummer/123456/brevbehandler");
  await expect.poll(() => visibleEvents(events).length).toBe(2);
  expect(visibleEvents(events)).toMatchObject([
    { url: "/saksnummer/:saksId/brev/:brevId", data: { side: "editor", varighetMs: 1000 } },
    {
      url: "/saksnummer/:saksId/brev/:brevId",
      referrer: "/saksnummer/:saksId/brev/:brevId",
      data: { side: "editor", varighetMs: 2000 },
    },
  ]);
});
