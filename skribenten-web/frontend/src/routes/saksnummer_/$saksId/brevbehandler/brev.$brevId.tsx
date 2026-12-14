import { createFileRoute } from "@tanstack/react-router";
import { z } from "zod";

import BrevForhåndsvisning from "./-components/BrevForhåndsvisning";

export const Route = createFileRoute("/saksnummer_/$saksId/brevbehandler/brev/$brevId")({
  params: { parse: ({ brevId }) => ({ brevId: z.coerce.number().parse(brevId) }) },
  component: ValgtBrev,
});

function ValgtBrev() {
  const { saksId, brevId } = Route.useParams();
  return <BrevForhåndsvisning brevId={brevId} key={brevId} saksId={saksId} />;
}
