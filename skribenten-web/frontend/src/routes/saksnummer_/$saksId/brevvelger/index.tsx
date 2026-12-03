import { createFileRoute, redirect } from "@tanstack/react-router";

import { finnBrevmal } from "~/api/brev-queries";
import { getMaltype } from "~/utils/maltype";

export const Route = createFileRoute("/saksnummer_/$saksId/brevvelger/")({
  beforeLoad: async ({ search: { brevId, templateId }, params: { saksId }, location, context: { queryClient } }) => {
    const remainingSearch = { ...location.search, brevId: undefined, templateId: undefined };
    if (templateId) {
      const mal = await finnBrevmal(queryClient, templateId);
      if (!mal) return;
      throw redirect({
        to: "/saksnummer/$saksId/brevvelger/mal/$maltype/$templateId",
        params: { saksId, maltype: getMaltype(mal), templateId },
        search: remainingSearch,
        hash: location.hash,
        replace: true,
      });
    }
    if (brevId !== undefined) {
      throw redirect({
        to: "/saksnummer/$saksId/brevvelger/kladd/$kladdId",
        params: { saksId, kladdId: brevId },
        search: remainingSearch,
        hash: location.hash,
        replace: true,
      });
    }
  },
});
