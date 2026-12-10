import { type QueryClient } from "@tanstack/react-query";
import isEqual from "lodash/isEqual";

import { getBrev, getModelSpecification } from "~/api/brev-queries";
import { type BrevInfo, type BrevResponse, type SaksbehandlerValg } from "~/types/brev";
import { type FieldType } from "~/types/brevbakerTypes";

import { filterModelSpecificationByPropertyUsage, findSaksbehandlerValgTypeName } from "./ModelEditor";

export const hasMissingEnumChoices = (specification: Record<string, FieldType>, values: SaksbehandlerValg) =>
  Object.entries(specification).some(([key, fieldType]) => {
    if (fieldType.type !== "enum") return false;
    const value = values[key];
    return value == null || (typeof value === "string" && value.trim().length === 0);
  });

export async function kontrollerTekstvalg(
  queryClient: QueryClient,
  saksId: string,
  brevInfo: BrevInfo,
  cachedBrev?: BrevResponse,
) {
  const specification = await queryClient.fetchQuery({
    queryKey: getModelSpecification.queryKey(brevInfo.brevkode),
    queryFn: () => getModelSpecification.queryFn(brevInfo.brevkode),
    staleTime: 0,
  });
  const valgType = findSaksbehandlerValgTypeName(specification);
  const fields = valgType ? specification.types[valgType] : undefined;
  if (valgType && !fields) throw new Error("Mangler modellspesifikasjon for saksbehandlervalg");

  const cached = cachedBrev ?? queryClient.getQueryData<BrevResponse>(getBrev.queryKey(brevInfo.id));
  const brev = await getBrev.queryFn(saksId, brevInfo.id, false);
  if (!fields || Object.keys(fields).length === 0) {
    return { harUbesvarteValg: false, redigertBrevHash: brev.redigertBrevHash };
  }

  const usage = brev.propertyUsage ?? (kanGjenbrukePropertyUsage(cached, brev) ? cached.propertyUsage : undefined);
  const relevantFields = filterModelSpecificationByPropertyUsage(fields, usage ?? undefined, valgType) ?? fields;
  return {
    harUbesvarteValg: hasMissingEnumChoices(relevantFields, brev.saksbehandlerValg),
    redigertBrevHash: brev.redigertBrevHash,
  };
}

// The cached propertyUsage is only valid for the same, unchanged letter.
function kanGjenbrukePropertyUsage(cached: BrevResponse | undefined, brev: BrevResponse): cached is BrevResponse {
  return (
    cached?.info.id === brev.info.id &&
    cached.info.sistredigert != null &&
    cached.info.sistredigert === brev.info.sistredigert &&
    isEqual(cached.saksbehandlerValg, brev.saksbehandlerValg)
  );
}
