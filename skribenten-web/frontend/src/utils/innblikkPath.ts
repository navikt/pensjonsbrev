import { type QueryClient } from "@tanstack/react-query";
import { type RegisteredRouter } from "@tanstack/react-router";

import { getBrevmetadata } from "~/api/brev-queries";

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

    const metadata = await queryClient.ensureQueryData(getBrevmetadata).catch(() => []);
    return metadata.some((mal) => mal.id === templateId) ? maskedPath.replace(":templateId", templateId) : maskedPath;
  };
}
