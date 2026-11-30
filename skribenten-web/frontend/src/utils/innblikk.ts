import { addMonths, startOfMonth } from "date-fns";
import Cookies from "js-cookie";

import { type ResolveInnblikkPath } from "./innblikkPath";
import { createVisibleTimeTracker, type VisibleTimePage } from "./visibleTime";

/** API-et sporingsskriptet til Innblikk eksponerer som `globalThis.sporing`. */
interface SporingApi {
  track: (
    event: string | ((defaults: InnblikkPayload) => InnblikkPayload),
    data?: Record<string, string | number | boolean>,
  ) => void | Promise<void>;
  identify: (id: string, data?: Record<string, string | number | boolean>) => void | Promise<void>;
}

export type RouteDurationEvent = "tid brukt i brevbehandler" | "tid brukt i brevvelger";

export type InnblikkEventName =
  | RouteDurationEvent
  | "attestering blokkert"
  | "brev attestert"
  | "brev distribusjonstype endret"
  | "brev klar status endret"
  | "brev opprettet"
  | "exstream brev valgt"
  | "brev sendt"
  | "endre mottaker klikket"
  | "pdfjs mangler nettleserstøtte"
  | "pesys feil"
  | "pesys omdirigering"
  | "samhandler valgt"
  | "tekst limt inn"
  | "tekst erstattet"
  | "tid brukt i attestering"
  | "tid brukt i editor"
  | "synlig tid på side"
  | "tilbakestill mottaker klikket"
  | "blokk beholdt"
  | "blokk slettet"
  | "diff modus endret";

export interface InnblikkEventData {
  [key: string]: string | number | boolean | undefined;
}

type InnblikkPayload = {
  website: string;
  screen: string;
  language: string;
  title: string;
  hostname: string;
  url: string;
  referrer: string;
  id?: string;
  name?: string;
  data?: Record<string, unknown>;
};

export type InnblikkVisit = Readonly<Pick<InnblikkPayload, "url" | "referrer">>;
type RecordedEvent = InnblikkVisit & Pick<InnblikkPayload, "name" | "data">;

declare global {
  var sporing: SporingApi | undefined;
  var sanitizeSkribentenInnblikkPayload:
    | ((type: string, payload: InnblikkPayload) => InnblikkPayload | false | Promise<InnblikkPayload | false>)
    | undefined;
}

const USER_ID_COOKIE = "pensjon-psak-innblikk-uuid";
const SCRIPT_ID = "skribenten-innblikk-sporing";
const DEV_PROXY = "https://reops-event-proxy.ekstern.dev.nav.no";
const PROD_PROXY = "https://reops-event-proxy.nav.no";
const SHARED_DOMAINS = ["intern.nav.no", "dev.nav.no"];

let activeRecorder: ReturnType<typeof createEventRecorder> | undefined;
let identifiedSporing: SporingApi | undefined;
let identifiedId: string | undefined;
const MAX_PENDING_EVENTS = 100;

export function captureInnblikkVisit(pathname?: string): InnblikkVisit | undefined {
  return activeRecorder?.currentVisit(pathname);
}

export function setVisibleTimeReady(path: string, ready: boolean): void {
  activeRecorder?.visibleTime.ready(path, ready);
}

export const trackEvent = (
  eventName: InnblikkEventName,
  eventData?: InnblikkEventData,
  visit?: InnblikkVisit,
): void => {
  activeRecorder?.recordNamedEvent(eventName, eventData, visit);
  if (import.meta.env.DEV && !globalThis.sporing) {
    console.info("[Innblikk]", eventName, eventData);
  }
};

export function getDomain(hostname = globalThis.location.hostname): string | undefined {
  return SHARED_DOMAINS.find((domain) => hostname.endsWith(`.${domain}`));
}

export function getOrCreateUserId(): string | undefined {
  try {
    const stored = Cookies.get(USER_ID_COOKIE);
    if (stored) {
      return stored;
    }

    const id = crypto.randomUUID();
    const domain = getDomain();
    Cookies.set(USER_ID_COOKIE, id, {
      expires: startOfMonth(addMonths(new Date(), 1)),
      sameSite: "lax",
      secure: globalThis.location.protocol === "https:",
      ...(domain ? { domain } : {}),
    });

    return Cookies.get(USER_ID_COOKIE) === id ? id : undefined;
  } catch {
    return undefined;
  }
}

export async function beforeSend(
  payload: InnblikkPayload,
  resolvePath: ResolveInnblikkPath,
  { id } = { id: getOrCreateUserId() },
): Promise<InnblikkPayload> {
  const [url, referrer] = await Promise.all([
    resolvePath(payload.url, "url"),
    resolvePath(payload.referrer, "referrer"),
  ]);
  return {
    ...payload,
    id,
    url,
    title: url,
    referrer,
  };
}

/**
 * Kaller `sporing.identify` når cookie-UUID-en ikke allerede er identitet for skriptet.
 * Skriptet holder identiteten kun i minnet, så den settes på nytt ved hver sidelasting og når cookien endres.
 */
function identify(id: string): void {
  const sporing = globalThis.sporing;
  if (typeof sporing?.identify !== "function" || (sporing === identifiedSporing && id === identifiedId)) {
    return;
  }
  identifiedSporing = sporing;
  identifiedId = id;
  try {
    void sporing.identify(id);
  } catch (error) {
    identifiedSporing = undefined;
    identifiedId = undefined;
    if (import.meta.env.DEV) {
      console.warn("[Innblikk] identify failed:", error);
    }
  }
}

function createEventRecorder(resolvePath: ResolveInnblikkPath) {
  const initialVisit = { url: location.origin + location.pathname, referrer: document.referrer };
  let visit: InnblikkVisit | undefined;
  let timer: { name: RouteDurationEvent; startedAt: number } | undefined;
  let pending: RecordedEvent[] | undefined = [];
  const owned = new WeakSet<InnblikkPayload>();
  const prepared = new WeakSet<InnblikkPayload>();
  let previous: Promise<unknown> = Promise.resolve();

  function contextAt(url: string): InnblikkVisit {
    return visit?.url === url ? visit : { url, referrer: visit?.url ?? initialVisit.referrer };
  }

  function currentVisit(pathname?: string): InnblikkVisit {
    return pathname === undefined ? (visit ?? initialVisit) : contextAt(location.origin + pathname);
  }

  const visibleTime = createVisibleTimeTracker(
    async (context) => {
      const [url, referrer] = await Promise.all([
        resolvePath(context.url, "url"),
        resolvePath(context.referrer, "referrer"),
      ]);
      return { url, referrer };
    },
    (context, page, varighetMs) => {
      if (!globalThis.sporing) return;
      try {
        void globalThis.sporing.track((defaults) => {
          const payload = {
            ...defaults,
            ...context,
            name: "synlig tid på side",
            data: { side: page, varighetMs },
          };
          prepared.add(payload);
          return payload;
        });
      } catch (error) {
        if (import.meta.env.DEV) console.warn("[Innblikk] tracking failed:", error);
      }
    },
  );

  function send(event: RecordedEvent) {
    try {
      void globalThis.sporing?.track((defaults) => {
        const payload = { ...defaults, ...event };
        owned.add(payload);
        return payload;
      });
    } catch (error) {
      if (import.meta.env.DEV) console.warn("[Innblikk] tracking failed:", error);
    }
  }

  function record(event: RecordedEvent) {
    if (!pending) send(event);
    else if (pending.length < MAX_PENDING_EVENTS) pending.push(event);
  }

  function preparePayload(type: string, payload: InnblikkPayload) {
    if (prepared.delete(payload)) {
      const id = getOrCreateUserId();
      if (id) identify(id);
      return { ...payload, id, title: payload.url };
    }
    // Keep the SDK's named click events, but discard its timer-based pageviews.
    const recorded = owned.delete(payload);
    if (type === "event" && !payload.name && !recorded) return false as const;
    const captured = recorded ? payload : { ...payload, ...currentVisit() };
    const id = getOrCreateUserId();
    if (type !== "identify" && id) {
      identify(id);
    }
    // Start lookups immediately, but release payloads to the SDK in occurrence order.
    const normalized = beforeSend(captured, resolvePath, { id }).catch(() => false as const);
    const ready = Promise.all([previous, normalized]).then(([, result]) => {
      if (import.meta.env.DEV && result && type === "event" && !result.name) {
        console.info("[Innblikk] Sidevisning", { type, payload: result });
      }
      return result;
    });
    previous = ready;
    return ready;
  }

  return {
    preparePayload,
    currentVisit,
    visibleTime,
    recordVisit(publicHref: string, durationEvent?: RouteDurationEvent, visibleTimePage?: VisibleTimePage) {
      // Child visits update the URL and referrer without restarting the parent route's timer.
      if (timer?.name !== durationEvent) {
        const now = Date.now();
        if (timer && visit) {
          const varighetSekunder = Math.round((now - timer.startedAt) / 1000);
          record({
            ...visit,
            name: timer.name,
            data: { varighetSekunder, varighetMinutter: Math.round(varighetSekunder / 60) },
          });
        }
        timer = durationEvent ? { name: durationEvent, startedAt: now } : undefined;
      }
      // Use the encoded browser path; even a path starting with "//" stays on this origin.
      const url = location.origin + publicHref.split(/[?#]/, 1)[0];
      if (visit?.url === url) return;
      visit = contextAt(url);
      visibleTime.visit(new URL(url).pathname, visibleTimePage, visit);
      record(visit);
    },
    recordNamedEvent(name: InnblikkEventName, data?: InnblikkEventData, eventVisit = currentVisit()) {
      record({
        ...eventVisit,
        name,
        data: data && Object.fromEntries(Object.entries(data).filter(([, value]) => value !== undefined)),
      });
    },
    flush() {
      const events = pending ?? [];
      pending = undefined;
      events.forEach(send);
    },
  };
}

function getInnblikkConfig() {
  // Vi bruker Vite lokalt og i Q2, ikke i produksjon. Utviklere har ikke tilgang til produksjonsmiljøet.
  if (import.meta.env.DEV) {
    return { websiteId: "85abe8ab-e9d6-4179-b727-9c856715343f", hostUrl: DEV_PROXY, referrerPolicy: "q2" };
  }
  const meta = (name: string) => document.querySelector<HTMLMetaElement>(`meta[name="innblikk-${name}"]`)?.content;
  const websiteId = meta("website-id");
  const hostUrl = meta("host-url");
  // The SDK chooses the proxy itself. Do not load it for an unrecognized destination.
  if (!websiteId || websiteId.includes("{{") || (hostUrl !== DEV_PROXY && hostUrl !== PROD_PROXY)) return;
  return { websiteId, hostUrl, referrerPolicy: meta("referrer-policy") };
}

export function initInnblikk(
  createPathResolver: (referrerPolicy?: string) => ResolveInnblikkPath,
  subscribeToVisits: (
    onVisit: (href: string, durationEvent?: RouteDurationEvent, visibleTimePage?: VisibleTimePage) => void,
  ) => () => void,
): void {
  const config = getInnblikkConfig();
  if (!config || document.getElementById(SCRIPT_ID)) return;

  const recorder = createEventRecorder(createPathResolver(config.referrerPolicy));
  globalThis.sanitizeSkribentenInnblikkPayload = recorder.preparePayload;
  activeRecorder = recorder;
  const unsubscribe = subscribeToVisits(recorder.recordVisit);
  const onVisibilityChange = () => recorder.visibleTime.visibilityChanged();
  const onPageHide = () => recorder.visibleTime.pagehide();
  const onPageShow = () => recorder.visibleTime.pageshow();
  document.addEventListener("visibilitychange", onVisibilityChange);
  globalThis.addEventListener("pagehide", onPageHide);
  globalThis.addEventListener("pageshow", onPageShow);

  const script = document.createElement("script");
  script.id = SCRIPT_ID;
  script.src =
    config.hostUrl === DEV_PROXY
      ? "https://cdn.nav.no/team-researchops/sporing/sporing-dev.js"
      : "https://cdn.nav.no/team-researchops/sporing/sporing.js";
  script.defer = true;
  script.dataset.websiteId = config.websiteId;
  script.dataset.hostUrl = config.hostUrl;
  script.dataset.beforeSend = "sanitizeSkribentenInnblikkPayload";
  script.addEventListener(
    "load",
    () => {
      const id = getOrCreateUserId();
      if (id) {
        identify(id);
      }
      recorder.flush();
    },
    { once: true },
  );
  script.addEventListener(
    "error",
    () => {
      unsubscribe();
      document.removeEventListener("visibilitychange", onVisibilityChange);
      globalThis.removeEventListener("pagehide", onPageHide);
      globalThis.removeEventListener("pageshow", onPageShow);
      activeRecorder = undefined;
      globalThis.sanitizeSkribentenInnblikkPayload = undefined;
      identifiedSporing = undefined;
      identifiedId = undefined;
      script.remove();
    },
    { once: true },
  );
  document.head.appendChild(script);
}
