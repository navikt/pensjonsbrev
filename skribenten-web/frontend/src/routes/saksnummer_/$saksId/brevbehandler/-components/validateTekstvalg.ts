import { type QueryClient } from "@tanstack/react-query";
import isEqual from "lodash/isEqual";

import { getBrev, getModelSpecification } from "~/api/brev-queries";
import {
  filterModelSpecificationByPropertyUsage,
  findSaksbehandlerValgTypeName,
} from "~/Brevredigering/ModelEditor/ModelEditor";
import { hasMissingEnumChoices } from "~/hooks/useBrevEditorWarnings";
import { type BrevInfo, type BrevResponse } from "~/types/brev";

export async function hasMissingTekstvalg(queryClient: QueryClient, saksId: string, brevInfo: BrevInfo) {
  const specification = await queryClient.fetchQuery({
    queryKey: getModelSpecification.queryKey(brevInfo.brevkode),
    queryFn: () => getModelSpecification.queryFn(brevInfo.brevkode),
    staleTime: 0,
  });
  const valgType = findSaksbehandlerValgTypeName(specification);
  const fields = valgType ? specification.types[valgType] : undefined;
  if (valgType && !fields) throw new Error("Mangler modellspesifikasjon for saksbehandlervalg");
  if (!fields || !Object.values(fields).some((field) => field.type === "enum")) return false;

  const cached = queryClient.getQueryData<BrevResponse>(getBrev.queryKey(brevInfo.id));
  const brev = await getBrev.queryFn(saksId, brevInfo.id, false);
  const usage =
    brev.propertyUsage ??
    (cached?.info?.sistredigert != null &&
    cached.info.sistredigert === brev.info.sistredigert &&
    isEqual(cached?.saksbehandlerValg, brev.saksbehandlerValg)
      ? cached?.propertyUsage
      : undefined);
  const relevantFields = filterModelSpecificationByPropertyUsage(fields, usage ?? undefined, valgType) ?? fields;
  return hasMissingEnumChoices(relevantFields, brev.saksbehandlerValg);
}
