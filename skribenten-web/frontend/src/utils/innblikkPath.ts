import { type QueryClient } from "@tanstack/react-query";
import { type RegisteredRouter } from "@tanstack/react-router";

import { getBrevmetadata } from "~/api/brev-queries";
import { getMaltype, maltyper } from "~/utils/maltype";

const CATALOGUE_WAIT_MS = 500;

const referrerOrigins = {
  prod: new Set([
    "https://pensjon-psak.intern.nav.no",
    "https://pensjon-psak.nais.adeo.no",
    "https://pensjon-penny.intern.nav.no",
  ]),
  q2: new Set([
    "https://pensjon-psak-q2.intern.dev.nav.no",
    "https://pensjon-psak-q2.ansatt.dev.nav.no",
    "https://pensjon-penny-q2.intern.dev.nav.no",
    "https://pensjon-penny-q2.ansatt.dev.nav.no",
  ]),
};

export type ResolveInnblikkPath = (value: string, field: "url" | "referrer") => Promise<string>;

async function getTrackingCatalogue(queryClient: QueryClient) {
  // Only tracking times out; the shared query can still populate the chooser's cache.
  let timer: ReturnType<typeof setTimeout> | undefined;
  try {
    return await Promise.race([
      queryClient.query({ ...getBrevmetadata, staleTime: "static" }).catch(() => undefined),
      new Promise<undefined>((resolve) => {
        timer = setTimeout(() => resolve(undefined), CATALOGUE_WAIT_MS);
      }),
    ]);
  } finally {
    clearTimeout(timer);
  }
}

export function createInnblikkPathResolver(
  router: RegisteredRouter,
  queryClient: QueryClient,
  policy?: string,
): ResolveInnblikkPath {
  const allowedOrigins = policy === "prod" || policy === "q2" ? referrerOrigins[policy] : undefined;
  return async (value, field) => {
    if (!value) return field === "referrer" ? "" : "<ukjent>";
    const origin = globalThis.location.origin;
    if (!URL.canParse(value, origin)) return "<ukjent>";
    const url = new URL(value, origin);
    if (url.origin !== origin) {
      return field === "referrer" && url.protocol === "https:" && allowedOrigins?.has(url.origin)
        ? url.origin
        : "<ekstern>";
    }

    const [, params, route] = router.getMatchedRoutes(url.pathname);
    if (!route || params["**"]) return "<ukjent>";
    // A nested index represents its parent's URL, without the index marker's trailing slash.
    const path = route.path === "/" ? route.to : route.fullPath;
    const maskedPath = path.replace(/\/\$(\w+)/g, "/:$1");
    if (route.fullPath !== "/saksnummer/$saksId/brevvelger/mal/$maltype/$templateId") return maskedPath;

    const { templateId, maltype } = params;
    const knownType = maltyper.find((type) => type === maltype);
    if (!knownType) return maskedPath;
    const panelPath = maskedPath.replace(":maltype", knownType);
    if (!templateId || !/^[\w-]+$/.test(templateId)) return panelPath;

    const metadata = await getTrackingCatalogue(queryClient);
    const mal = metadata?.find(({ id }) => id === templateId);
    return mal && getMaltype(mal) === knownType ? panelPath.replace(":templateId", templateId) : panelPath;
  };
}
