import { type QueryClient } from "@tanstack/react-query";
import { type RegisteredRouter } from "@tanstack/react-router";

import { getBrevmetadata } from "~/api/brev-queries";
import { type LetterMetadata } from "~/types/apiTypes";

const CATALOGUE_WAIT_MS = 500;

async function getTrackingCatalogue(queryClient: QueryClient) {
  const cached = queryClient.getQueryData<LetterMetadata[]>(getBrevmetadata.queryKey);
  if (cached) return cached;

  // Only tracking times out; the shared query can still populate the chooser's cache.
  let timer: ReturnType<typeof setTimeout> | undefined;
  try {
    return await Promise.race([
      queryClient.ensureQueryData(getBrevmetadata).catch(() => undefined),
      new Promise<undefined>((resolve) => {
        timer = setTimeout(() => resolve(undefined), CATALOGUE_WAIT_MS);
      }),
    ]);
  } finally {
    clearTimeout(timer);
  }
}

export function createInnblikkPathResolver(router: RegisteredRouter, queryClient: QueryClient) {
  return async (value: string): Promise<string> => {
    const origin = globalThis.location.origin;
    if (!value || !URL.canParse(value, origin)) return "<ukjent>";
    const url = new URL(value, origin);
    if (url.origin !== origin) return "<ekstern>";

    const [, params, route] = router.getMatchedRoutes(url.pathname);
    if (!route || params["**"]) return "<ukjent>";
    const maskedPath = route.fullPath.replace(/\/\$(\w+)/g, "/:$1");
    const { templateId } = params;
    if (
      route.fullPath !== "/saksnummer/$saksId/brevvelger/mal/$templateId" ||
      !templateId ||
      !/^[\w-]+$/.test(templateId)
    ) {
      return maskedPath;
    }

    const metadata = await getTrackingCatalogue(queryClient);
    return metadata?.some((mal) => mal.id === templateId) ? maskedPath.replace(":templateId", templateId) : maskedPath;
  };
}
