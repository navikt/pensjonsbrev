import { createFileRoute } from "@tanstack/react-router";

import BrevmalPanel from "./-components/BrevmalPanel";
import { useBrevvelger } from "./-components/BrevvelgerContext";
import { TemplateLoader } from "./-components/TemplateLoader";

export const Route = createFileRoute("/saksnummer_/$saksId/brevvelger/mal/$templateId")({
  component: MalPanel,
});

function MalPanel() {
  const { saksId, templateId } = Route.useParams();
  const { enhetsId } = Route.useSearch();
  const { brevmetadata, onAddFavorittSuccess } = useBrevvelger();
  const letterTemplate = brevmetadata[templateId];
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
