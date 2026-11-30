import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import {
  beforeSend,
  captureInnblikkVisit,
  getDomain,
  getOrCreateUserId,
  initInnblikk,
  trackEvent,
} from "~/utils/innblikk";
import { type ResolveInnblikkPath } from "~/utils/innblikkPath";

declare const jsdom: { reconfigure(options: { url: string }): void };

const { getCookie, setCookie } = vi.hoisted(() => ({ getCookie: vi.fn(), setCookie: vi.fn() }));
vi.mock("js-cookie", () => ({ default: { get: getCookie, set: setCookie } }));

const cookieName = "pensjon-psak-innblikk-uuid";
const id = "ec458791-8536-41b6-bf86-a5fe83226946";
const payload = {
  website: "skribenten-website",
  screen: "1200x800",
  language: "nb",
  title: "/personvern",
  hostname: "pensjon-skribenten.intern.nav.no",
  url: "/personvern",
  referrer: "",
};
const resolvePath = vi.fn<ResolveInnblikkPath>();
const createResolver = vi.fn<Parameters<typeof initInnblikk>[0]>(() => resolvePath);
const subscribe = vi.fn<Parameters<typeof initInnblikk>[1]>(() => vi.fn());
const init = () => initInnblikk(createResolver, subscribe);
const devProxy = "https://reops-event-proxy.ekstern.dev.nav.no";
const prodProxy = "https://reops-event-proxy.nav.no";

function installSdk() {
  const identify = vi.fn();
  const received = vi.fn();
  const track = vi.fn<NonNullable<typeof globalThis.sporing>["track"]>((event, data) => {
    received(typeof event === "string" ? { ...payload, name: event, data } : event(payload));
  });
  globalThis.sporing = { identify, track };
  return { identify, track, received };
}

beforeEach(() => {
  vi.stubEnv("DEV", false);
  createResolver.mockClear();
  subscribe.mockClear();
  resolvePath.mockReset().mockImplementation(async (_value, field) => (field === "url" ? "/personvern" : ""));
  getCookie.mockReset();
  setCookie.mockReset();
  vi.spyOn(console, "info").mockImplementation(() => {});
});

afterEach(() => {
  document.getElementById("skribenten-innblikk-sporing")?.dispatchEvent(new Event("error"));
  vi.useRealTimers();
  vi.restoreAllMocks();
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  jsdom.reconfigure({ url: "http://localhost:3000" });
  for (const node of document.querySelectorAll('meta[name^="innblikk-"], #skribenten-innblikk-sporing')) {
    node.remove();
  }
  globalThis.sanitizeSkribentenInnblikkPayload = undefined;
  globalThis.sporing = undefined;
});

function configure(hostUrl = prodProxy, referrerPolicy = "prod") {
  document.head.insertAdjacentHTML(
    "beforeend",
    `<meta name="innblikk-website-id" content="skribenten-website"><meta name="innblikk-host-url" content="${hostUrl}"><meta name="innblikk-referrer-policy" content="${referrerPolicy}">`,
  );
}

describe("felles cookie med Penny", () => {
  it.each([
    ["pensjon-skribenten.intern.nav.no", "intern.nav.no"],
    ["pensjon-skribenten-web-q2.intern.dev.nav.no", "dev.nav.no"],
    ["pensjon-skribenten-web-q2.ansatt.dev.nav.no", "dev.nav.no"],
    ["localhost", undefined],
    ["notintern.nav.no", undefined],
    ["intern.nav.no.example.com", undefined],
  ])("velger riktig cookiedomene for %s", (hostname, domain) => {
    expect(getDomain(hostname)).toBe(domain);
  });

  it("bruker eksisterende UUID uten å fornye utløpet", () => {
    getCookie.mockReturnValue(id);
    expect(getOrCreateUserId()).toBe(id);
    expect(getCookie).toHaveBeenCalledWith(cookieName);
    expect(setCookie).not.toHaveBeenCalled();
  });

  it.each([
    [new Date(2026, 10, 30, 12), new Date(2026, 11, 1)],
    [new Date(2026, 11, 31, 12), new Date(2027, 0, 1)],
  ])("lager en UUID som utløper ved neste månedsskifte (%s)", (now, expires) => {
    vi.useFakeTimers();
    vi.setSystemTime(now);
    jsdom.reconfigure({ url: "https://pensjon-skribenten.intern.nav.no" });
    vi.spyOn(crypto, "randomUUID").mockReturnValue(id);
    getCookie.mockReturnValueOnce(undefined).mockReturnValueOnce(id);

    expect(getOrCreateUserId()).toBe(id);
    expect(setCookie).toHaveBeenCalledWith(cookieName, id, {
      domain: "intern.nav.no",
      expires,
      sameSite: "lax",
      secure: true,
    });
  });

  it("bruker host-only uten Secure på lokal HTTP", () => {
    jsdom.reconfigure({ url: "http://localhost:5173" });
    vi.spyOn(crypto, "randomUUID").mockReturnValue(id);
    getCookie.mockReturnValueOnce(undefined).mockReturnValueOnce(id);

    expect(getOrCreateUserId()).toBe(id);
    expect(setCookie).toHaveBeenCalledWith(cookieName, id, expect.objectContaining({ sameSite: "lax", secure: false }));
    expect(setCookie.mock.calls[0][2]).not.toHaveProperty("domain");
  });

  it("returnerer ingen UUID når nettleseren blokkerer lagring", () => {
    expect(getOrCreateUserId()).toBeUndefined();
    expect(setCookie).toHaveBeenCalledOnce();
  });

  it("lar ikke feil ved cookie-tilgang påvirke sporing eller applikasjonen", async () => {
    getCookie.mockImplementation(() => {
      throw new DOMException("Blocked", "SecurityError");
    });
    expect(await beforeSend(payload, resolvePath)).toEqual({ ...payload, id: undefined });
  });

  it("gir sidevisninger og egendefinerte hendelser samme identitet uten å endre innholdet", async () => {
    getCookie.mockReturnValue(id);
    const event = { ...payload, name: "brev opprettet", data: { brevkode: "E001" } };
    expect(await beforeSend(payload, resolvePath)).toEqual({ ...payload, id });
    expect(await beforeSend(event, resolvePath)).toEqual({ ...event, id });
    expect(payload).not.toHaveProperty("id");
  });

  it("leser cookien på nytt for hver hendelse, også etter endring eller sletting", async () => {
    getCookie.mockReturnValueOnce(id).mockReturnValueOnce("changed").mockReturnValue(undefined);
    expect((await beforeSend(payload, resolvePath)).id).toBe(id);
    expect((await beforeSend(payload, resolvePath)).id).toBe("changed");
    expect((await beforeSend(payload, resolvePath)).id).toBeUndefined();
  });
});

describe("sanitering av sporingsdata", () => {
  it("sender ikke neste sidevisning før den første er ferdig med å maskere URL-en", async () => {
    vi.useFakeTimers();
    configure();
    init();
    const sdk = installSdk();
    document.getElementById("skribenten-innblikk-sporing")?.dispatchEvent(new Event("load"));
    const slow = Promise.withResolvers<string>();
    resolvePath.mockImplementation(async (value, field) => {
      const path = new URL(value, location.origin).pathname;
      return field === "url" && path === "/first" ? slow.promise : path;
    });
    const sent: string[] = [];
    const sendVisit = async (path: string) => {
      subscribe.mock.calls[0][0](path);
      const event = sdk.received.mock.lastCall?.[0];
      const result = await globalThis.sanitizeSkribentenInnblikkPayload?.("event", event);
      if (result) sent.push(result.url);
    };
    const first = sendVisit("/first");
    const second = sendVisit("/second");
    await vi.advanceTimersByTimeAsync(0);
    expect(sent).toEqual([]);
    slow.resolve("/first");
    await Promise.all([first, second]);
    expect(sent).toEqual(["/first", "/second"]);
  });

  it("bruker sporingsstiene for URL, tittel og henvisningsside", async () => {
    const url = "/saksnummer/123/brevvelger/kladd/42";
    const referrer = "/saksnummer/123/brevvelger";
    resolvePath
      .mockResolvedValueOnce("/saksnummer/:saksId/brevvelger/kladd/:kladdId")
      .mockResolvedValueOnce("/saksnummer/:saksId/brevvelger");

    expect(await beforeSend({ ...payload, url, title: "Privat tittel", referrer }, resolvePath)).toMatchObject({
      url: "/saksnummer/:saksId/brevvelger/kladd/:kladdId",
      title: "/saksnummer/:saksId/brevvelger/kladd/:kladdId",
      referrer: "/saksnummer/:saksId/brevvelger",
    });
    expect(resolvePath.mock.calls).toEqual([
      [url, "url"],
      [referrer, "referrer"],
    ]);
  });
});

describe("oppstart av Innblikk", () => {
  it.each([true, false])("logger bare sidevisninger i utviklingsmodus (DEV=%s)", async (dev) => {
    vi.stubEnv("DEV", dev);
    configure();
    getCookie.mockReturnValue(id);
    init();
    const { received } = installSdk();
    document.getElementById("skribenten-innblikk-sporing")?.dispatchEvent(new Event("load"));

    const callback = globalThis.sanitizeSkribentenInnblikkPayload;
    expect(await callback?.("event", payload)).toBe(false);
    subscribe.mock.calls[0][0]("/personvern?skjult=verdi#fragment");
    const pageview = await callback?.("event", received.mock.calls[0][0]);
    await callback?.("event", { ...payload, name: "brev opprettet" });
    await callback?.("identify", payload);

    expect(pageview).toMatchObject({ url: "/personvern" });
    if (dev) {
      expect(console.info).toHaveBeenCalledExactlyOnceWith("[Innblikk] Sidevisning", {
        type: "event",
        payload: pageview,
      });
    } else {
      expect(console.info).not.toHaveBeenCalled();
    }
  });

  it.each([true, false])(
    "Vite bruker utviklingssporing uavhengig av produksjonsmetadata (med metadata: %s)",
    (withMeta) => {
      jsdom.reconfigure({ url: "https://pensjon-skribenten.intern.nav.no" });
      vi.stubEnv("DEV", true);
      if (withMeta) configure();
      init();
      const script = document.querySelector<HTMLScriptElement>("#skribenten-innblikk-sporing");
      expect(script?.src).toBe("https://cdn.nav.no/team-researchops/sporing/sporing-dev.js");
      expect(script?.dataset).toMatchObject({ websiteId: "85abe8ab-e9d6-4179-b727-9c856715343f", hostUrl: devProxy });
      expect(createResolver).toHaveBeenCalledWith("q2");
    },
  );

  it.each([
    [prodProxy, "prod", "sporing.js"],
    [devProxy, "q2", "sporing-dev.js"],
  ])(
    "bruker %s i bygget frontend og installerer callback én gang før %s-skriptet kjører",
    async (hostUrl, policy, scriptName) => {
      configure(hostUrl, policy);
      getCookie.mockReturnValue(id);
      const append = vi.spyOn(document.head, "appendChild");
      let callbackResult: ReturnType<NonNullable<typeof globalThis.sanitizeSkribentenInnblikkPayload>> | undefined;
      append.mockImplementationOnce((node) => {
        callbackResult = globalThis.sanitizeSkribentenInnblikkPayload?.("event", { ...payload, name: "brev sendt" });
        return node;
      });

      init();
      expect(await callbackResult).toMatchObject({ id });
      const script = append.mock.calls[0][0] as HTMLScriptElement;
      expect(script.src).toBe(`https://cdn.nav.no/team-researchops/sporing/${scriptName}`);
      expect(script.dataset).toMatchObject({
        websiteId: "skribenten-website",
        hostUrl,
        beforeSend: "sanitizeSkribentenInnblikkPayload",
      });
      document.head.appendChild(script);
      init();
      expect(document.querySelectorAll("#skribenten-innblikk-sporing")).toHaveLength(1);
      expect(append).toHaveBeenCalledTimes(2);
      expect(subscribe).toHaveBeenCalledOnce();
      expect(createResolver).toHaveBeenCalledExactlyOnceWith(policy);
    },
  );

  it.each(["", "{{INNBLIKK_WEBSITE_ID}}"])("laster ikke skriptet uten ferdig konfigurasjon (%s)", (websiteId) => {
    configure();
    const meta = document.querySelector<HTMLMetaElement>('meta[name="innblikk-website-id"]');
    if (meta) meta.content = websiteId;
    init();
    expect(document.getElementById("skribenten-innblikk-sporing")).toBeNull();
  });

  it("laster ikke skriptet når konfigurasjonen mangler", () => {
    init();
    expect(document.getElementById("skribenten-innblikk-sporing")).toBeNull();
    const { track } = installSdk();
    trackEvent("brev sendt");
    expect(track).not.toHaveBeenCalled();
    expect(subscribe).not.toHaveBeenCalled();
  });

  it.each(["", "{{INNBLIKK_HOST_URL}}", "https://ukjent.example"])(
    "laster ikke skriptet med ukjent proxy (%s)",
    (hostUrl) => {
      configure(hostUrl);
      init();
      expect(subscribe).not.toHaveBeenCalled();
      expect(document.getElementById("skribenten-innblikk-sporing")).toBeNull();
    },
  );

  it.each(["load", "error"])("avslutter køen når skriptet melder %s", (event) => {
    configure();
    init();
    trackEvent("pesys feil");
    const { received } = installSdk();
    document.getElementById("skribenten-innblikk-sporing")?.dispatchEvent(new Event(event));
    if (event === "load") {
      expect(received).toHaveBeenCalledWith(expect.objectContaining({ name: "pesys feil" }));
    } else {
      expect(received).not.toHaveBeenCalled();
      expect(subscribe.mock.results[0].value).toHaveBeenCalledOnce();
      expect(document.getElementById("skribenten-innblikk-sporing")).toBeNull();
    }
  });
});

describe("hendelser under lasting av sporingsskriptet", () => {
  function startLoading() {
    configure();
    init();
    return document.getElementById("skribenten-innblikk-sporing") as HTMLScriptElement;
  }

  it("bruker siste fullførte besøk for UI-hendelser mens nettleseren viser neste URL", async () => {
    resolvePath.mockImplementation(async (value) => value);
    const script = startLoading();
    const { received } = installSdk();
    script.dispatchEvent(new Event("load"));
    const onVisit = subscribe.mock.calls[0][0];
    const editor = "/saksnummer/123/brev/1";
    const next = "/saksnummer/456/brevvelger";
    onVisit("/personvern");
    onVisit(editor);
    history.replaceState(null, "", next);

    trackEvent("tekst limt inn");
    const editorVisit = { url: location.origin + editor, referrer: `${location.origin}/personvern` };
    expect(received.mock.lastCall?.[0]).toMatchObject({ name: "tekst limt inn", ...editorVisit });
    expect(
      await globalThis.sanitizeSkribentenInnblikkPayload?.("event", {
        ...payload,
        url: location.href,
        name: "klikk i editor",
      }),
    ).toMatchObject(editorVisit);

    onVisit(next);
    trackEvent("brev opprettet");
    expect(received.mock.lastCall?.[0]).toMatchObject({
      name: "brev opprettet",
      url: location.origin + next,
      referrer: editorVisit.url,
    });
  });

  it("sender klargjort synlig tid uten å vente på en eldre normalisering", async () => {
    const blocked = Promise.withResolvers<string>();
    resolvePath.mockImplementation(async (value, field) => {
      if (field === "url" && value.endsWith("/blocked")) return blocked.promise;
      return field === "url" ? "/safe" : "/previous";
    });
    const clock = vi.spyOn(performance, "now").mockReturnValue(0);
    const script = startLoading();
    const sent: unknown[] = [];
    globalThis.sporing = {
      identify: vi.fn(),
      track: (event) => {
        const eventPayload = typeof event === "string" ? { ...payload, name: event } : event(payload);
        sent.push(globalThis.sanitizeSkribentenInnblikkPayload?.("event", eventPayload));
      },
    };
    script.dispatchEvent(new Event("load"));
    const onVisit = subscribe.mock.calls[0][0];
    onVisit("/blocked");
    onVisit("/safe", "tid brukt i brevvelger", "brevvelger");
    await Promise.resolve();
    await Promise.resolve();
    await Promise.resolve();
    clock.mockReturnValue(1000);
    globalThis.dispatchEvent(new Event("pagehide"));

    expect(sent.at(-1)).toMatchObject({
      name: "synlig tid på side",
      url: "/safe",
      referrer: "/previous",
      title: "/safe",
      data: { side: "brevvelger", varighetMs: 1000 },
    });
    blocked.resolve("/blocked");
  });

  it("beholder vedleggets URL og henvisningsside etter ny navigasjon og forsinket skriptlasting", () => {
    const script = startLoading();
    const onVisit = subscribe.mock.calls[0][0];
    const brev = "/saksnummer/123/brev/1";
    const vedlegg = `${brev}/vedlegg/test`;
    onVisit(brev);
    onVisit(vedlegg);
    const submitVisit = captureInnblikkVisit();
    onVisit("/personvern");
    trackEvent("tid brukt i editor", { varighetSekunder: 12 }, submitVisit);

    const { received } = installSdk();
    script.dispatchEvent(new Event("load"));
    expect(received.mock.lastCall?.[0]).toMatchObject({
      name: "tid brukt i editor",
      url: location.origin + vedlegg,
      referrer: location.origin + brev,
    });
  });

  it("sender køen i rekkefølge én gang, med opprinnelige data uten undefined", () => {
    const script = startLoading();
    const data = { feiltype: "ugyldig brev-id", brevId: undefined };
    trackEvent("pesys feil", data);
    data.feiltype = "endret";
    trackEvent("pesys omdirigering");
    const { received } = installSdk();

    script.dispatchEvent(new Event("load"));
    script.dispatchEvent(new Event("load"));

    expect(received.mock.calls).toEqual([
      [expect.objectContaining({ name: "pesys feil", data: { feiltype: "ugyldig brev-id" } })],
      [expect.objectContaining({ name: "pesys omdirigering", data: undefined })],
    ]);
  });

  it("forkaster hendelser ved lastefeil og tar dem ikke med ved nytt forsøk", () => {
    const script = startLoading();
    trackEvent("pesys feil");
    script.dispatchEvent(new Event("error"));
    trackEvent("pesys feil");
    init();
    const track = vi.fn();
    globalThis.sporing = { identify: vi.fn(), track };
    document.getElementById("skribenten-innblikk-sporing")?.dispatchEvent(new Event("load"));
    expect(track).not.toHaveBeenCalled();
  });

  it("lagrer ikke hendelser når sporing ikke lastes", () => {
    trackEvent("pesys feil");
    const script = startLoading();
    const { received } = installSdk();
    script.dispatchEvent(new Event("load"));
    trackEvent("brev sendt");
    expect(received.mock.calls).toEqual([[expect.objectContaining({ name: "brev sendt" })]]);
  });

  it("begrenser køen hvis skriptet aldri blir ferdig lastet", () => {
    const script = startLoading();
    for (let i = 0; i < 150; i++) {
      trackEvent("pesys feil");
    }
    const track = vi.fn();
    globalThis.sporing = { identify: vi.fn(), track };
    script.dispatchEvent(new Event("load"));
    expect(track).toHaveBeenCalledTimes(100);
  });

  it("identifiserer med cookie-UUID før køen sendes etter skriptlasting", () => {
    const script = startLoading();
    getCookie.mockReturnValue(id);
    trackEvent("pesys feil");
    const { identify, received } = installSdk();

    script.dispatchEvent(new Event("load"));
    expect(identify).toHaveBeenCalledWith(id);
    expect(received).toHaveBeenCalledWith(expect.objectContaining({ name: "pesys feil" }));
    expect(identify.mock.invocationCallOrder[0]).toBeLessThan(received.mock.invocationCallOrder[0]);
  });

  it("identifiserer endret cookie før hendelsen og hopper over gjentatt identifikasjon", async () => {
    configure();
    getCookie.mockReturnValue(id);
    const identify = vi.fn();
    globalThis.sporing = { identify, track: vi.fn() };
    init();

    const callback = globalThis.sanitizeSkribentenInnblikkPayload;
    const event = { ...payload, name: "brev sendt" };
    expect(await callback?.("event", event)).toMatchObject({ id });
    expect(await callback?.("event", event)).toMatchObject({ id });
    expect(identify).toHaveBeenCalledOnce();

    getCookie.mockReturnValue("changed-id");
    expect(await callback?.("event", event)).toMatchObject({ id: "changed-id" });
    expect(identify.mock.calls).toEqual([[id], ["changed-id"]]);
  });

  it("sender ikke identify med en UUID som ikke kunne lagres", async () => {
    configure();
    getCookie.mockReturnValue(undefined);
    const identify = vi.fn();
    globalThis.sporing = { identify, track: vi.fn() };
    init();

    await globalThis.sanitizeSkribentenInnblikkPayload?.("event", { ...payload, name: "brev sendt" });
    expect(identify).not.toHaveBeenCalled();
  });

  it("identifiserer ikke på nytt fra en identify-hendelse", async () => {
    configure();
    getCookie.mockReturnValue(id);
    const identify = vi.fn();
    globalThis.sporing = { identify, track: vi.fn() };
    init();

    expect(await globalThis.sanitizeSkribentenInnblikkPayload?.("identify", payload)).toMatchObject({ id });
    expect(identify).not.toHaveBeenCalled();
  });
});
