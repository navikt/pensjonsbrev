import { QueryClient } from "@tanstack/react-query";
import { createMemoryHistory, createRouter } from "@tanstack/react-router";
import { expect, it } from "vitest";

import { getBrevmetadata } from "~/api/brev-queries";
import { routeTree } from "~/routeTree.gen";
import { createInnblikkPathResolver } from "~/utils/innblikkPath";

const queryClient = new QueryClient();
queryClient.setQueryData(getBrevmetadata.queryKey, [{ id: "E001" }, { id: "ugyldig/verdi" }]);
const router = createRouter({ routeTree, context: { queryClient }, history: createMemoryHistory() });
const resolvePath = createInnblikkPathResolver(router, queryClient);

it.each([
  ["", "<ukjent>"],
  ["https://[", "<ukjent>"],
  ["https://ekstern.example/personvern", "<ekstern>"],
  ["/ukjent/123", "<ukjent>"],
  ["/saksnummer/123/brevvelger/ukjent", "<ukjent>"],
  [`${location.origin}/personvern?skjult=verdi#fragment`, "/personvern"],
  ["/saksnummer/123/brevvelger/kladd/42", "/saksnummer/:saksId/brevvelger/kladd/:kladdId"],
  ["/saksnummer/123/brev/42/vedlegg/abc", "/saksnummer/:saksId/brev/:brevId/vedlegg/:vedleggId"],
  ["/saksnummer/123/brevvelger/mal/E001", "/saksnummer/:saksId/brevvelger/mal/E001"],
  ["/saksnummer/123/brevvelger/mal/e001", "/saksnummer/:saksId/brevvelger/mal/:templateId"],
  ["/saksnummer/123/brevvelger/mal/ugyldig%2Fverdi", "/saksnummer/:saksId/brevvelger/mal/:templateId"],
])("gjør %s om til %s", async (value, expected) => {
  expect(await resolvePath(value)).toBe(expected);
});
