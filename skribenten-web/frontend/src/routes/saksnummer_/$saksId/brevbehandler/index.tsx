import { createFileRoute, redirect } from "@tanstack/react-router";
import { z } from "zod";

const legacySearch = z.object({ brevId: z.coerce.number().optional() });

export const Route = createFileRoute("/saksnummer_/$saksId/brevbehandler/")({
  validateSearch: (search) => legacySearch.parse(search),
  beforeLoad: ({ search: { brevId, ...remainingSearch }, params: { saksId }, location }) => {
    if (brevId === undefined) return;
    throw redirect({
      to: "/saksnummer/$saksId/brevbehandler/brev/$brevId",
      params: { saksId, brevId },
      search: remainingSearch,
      hash: location.hash,
      replace: true,
    });
  },
});
