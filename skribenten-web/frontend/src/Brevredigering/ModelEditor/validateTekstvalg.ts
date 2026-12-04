import { type QueryClient } from "@tanstack/react-query";
import isEqual from "lodash/isEqual";

import { getBrev, getModelSpecification } from "~/api/brev-queries";
import { type BrevInfo, type BrevResponse } from "~/types/brev";
import { type FieldType, type ObjectTypeSpecifications } from "~/types/brevbakerTypes";

import { isVisibleNestedFieldForEditing } from "./components/utils";
import { filterModelSpecificationByPropertyUsage, findSaksbehandlerValgTypeName } from "./ModelEditor";

export const hasMissingEnumChoices = (specification: Record<string, FieldType>, values: Record<string, unknown>) =>
  Object.entries(specification).some(([key, fieldType]) => {
    if (fieldType.type !== "enum") return false;
    const value = values[key];
    return value == null || (typeof value === "string" && value.trim().length === 0);
  });

export function hasMissingNestedEnumChoices(
  fields: Record<string, FieldType>,
  values: Record<string, unknown>,
  types: ObjectTypeSpecifications,
  ancestors: Set<string> = new Set(),
): boolean {
  if (hasMissingEnumChoices(fields, values)) return true;

  for (const [name, field] of Object.entries(fields)) {
    if (field.type !== "object") continue;
    const value = values[name];
    if (field.nullable && value == null) continue;

    const nestedFields = types[field.typeName];
    if (!nestedFields || ancestors.has(field.typeName)) throw new Error("Kan ikke kontrollere nøstede tekstvalg");
    if (value != null && (typeof value !== "object" || Array.isArray(value))) {
      throw new Error("Ugyldige nøstede tekstvalg");
    }

    const visibleFields = Object.fromEntries(
      Object.entries(nestedFields).filter(([, nestedField]) => isVisibleNestedFieldForEditing(nestedField)),
    );
    if (
      hasMissingNestedEnumChoices(
        visibleFields,
        (value ?? {}) as Record<string, unknown>,
        types,
        new Set([...ancestors, field.typeName]),
      )
    ) {
      return true;
    }
  }
  return false;
}

export async function hasMissingTekstvalg(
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
  if (!fields || Object.keys(fields).length === 0) return false;

  const cached = cachedBrev ?? queryClient.getQueryData<BrevResponse>(getBrev.queryKey(brevInfo.id));
  const brev = await getBrev.queryFn(saksId, brevInfo.id, false);
  const usage = brev.propertyUsage ?? (kanGjenbrukePropertyUsage(cached, brev) ? cached.propertyUsage : undefined);
  const relevantFields = filterModelSpecificationByPropertyUsage(fields, usage ?? undefined, valgType) ?? fields;
  return hasMissingNestedEnumChoices(relevantFields, brev.saksbehandlerValg, specification.types);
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
