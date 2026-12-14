import { createFileRoute } from "@tanstack/react-router";
import { z } from "zod";

import { BrevmalBrevbakerKladd } from "./-components/BrevmalBrevbakerKladd";
import BrevmalPanel from "./-components/BrevmalPanel";
import { useBrevvelger } from "./-components/BrevvelgerContext";

export const Route = createFileRoute("/saksnummer_/$saksId/brevvelger/kladd/$kladdId")({
  params: { parse: ({ kladdId }) => ({ kladdId: z.coerce.number().parse(kladdId) }) },
  component: KladdPanel,
});

function KladdPanel() {
  const { saksId, kladdId } = Route.useParams();
  const { brevmetadata } = useBrevvelger();
  return (
    <BrevmalPanel>
      <BrevmalBrevbakerKladd brevId={kladdId} brevmetadata={brevmetadata} saksId={saksId} />
    </BrevmalPanel>
  );
}
