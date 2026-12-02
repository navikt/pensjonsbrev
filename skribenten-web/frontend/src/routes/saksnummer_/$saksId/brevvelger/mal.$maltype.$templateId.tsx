import { createFileRoute, redirect } from "@tanstack/react-router";

import { getBrevmetadata } from "~/api/brev-queries";
import { getMaltype } from "~/utils/maltype";

import BrevmalPanel from "./-components/BrevmalPanel";
import { useBrevvelger } from "./-components/BrevvelgerContext";
import { TemplateLoader } from "./-components/TemplateLoader";

export const Route = createFileRoute("/saksnummer_/$saksId/brevvelger/mal/$maltype/$templateId")({
  loader: async ({ context: { queryClient }, params, location }) => {
    const catalogue = await queryClient.query({ ...getBrevmetadata, staleTime: "static" });
    const mal = catalogue.find(({ id }) => id === params.templateId);
    if (!mal) return null;
    const maltype = getMaltype(mal);
    if (params.maltype !== maltype) {
      throw redirect({
        to: "/saksnummer/$saksId/brevvelger/mal/$maltype/$templateId",
        params: { ...params, maltype },
        search: location.search,
        hash: location.hash,
        replace: true,
      });
    }
    return mal;
  },
  component: MalPanel,
});

function MalPanel() {
  const { saksId, templateId } = Route.useParams();
  const { enhetsId } = Route.useSearch();
  const { onAddFavorittSuccess } = useBrevvelger();
  const letterTemplate = Route.useLoaderData();
  if (!letterTemplate) return null;

  return (
    <BrevmalPanel>
      <TemplateLoader
        enhetsId={enhetsId ?? ""}
        letterTemplate={letterTemplate}
        onAddFavorittSuccess={onAddFavorittSuccess}
        saksId={saksId}
        templateId={templateId}
      />
    </BrevmalPanel>
  );
}
