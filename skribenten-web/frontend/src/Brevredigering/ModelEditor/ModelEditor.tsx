import { VStack } from "@navikt/ds-react";
import { partition } from "lodash";
import { useMemo } from "react";
import { useFormContext } from "react-hook-form";

import { useModelSpecification } from "~/api/brev-queries";
import { ApiError } from "~/components/ApiError";
import { type FieldType, type LetterModelSpecification, type PropertyUsage } from "~/types/brevbakerTypes";

import { EnumEditor } from "./components/EnumEditor";
import { ScalarEditor } from "./components/ScalarEditor";
import { type EditableField, isBooleanField, isEditableField } from "./components/utils";

export const useModelSpecificationForm = (brevkode: string) => {
  const brevKodeSpecification = useModelSpecification(brevkode, (s) => s);

  const saksbehandlerValgType = brevKodeSpecification.specification
    ? findSaksbehandlerValgTypeName(brevKodeSpecification.specification)
    : undefined;

  const saksbehandlerValgSpecification = useModelSpecification(brevkode, (s) =>
    saksbehandlerValgType ? s.types[saksbehandlerValgType] : undefined,
  );

  return {
    status:
      brevKodeSpecification.status === "success" ? saksbehandlerValgSpecification.status : brevKodeSpecification.status,
    specification: saksbehandlerValgSpecification.specification,
    saksbehandlerValgType,
    error:
      brevKodeSpecification.status === "error" ? brevKodeSpecification.error : saksbehandlerValgSpecification.error,
  };
};

export const extractRelevantSaksbehandlerValgFields = (
  propertyUsage: PropertyUsage[],
  saksbehandlerValgType: string | undefined | null,
): Set<string> => {
  if (!saksbehandlerValgType) {
    return new Set();
  }
  return new Set(
    propertyUsage.filter((usage) => usage.typeName === saksbehandlerValgType).map((usage) => usage.propertyName),
  );
};

export const filterModelSpecificationByPropertyUsage = (
  specification: Record<string, FieldType> | undefined,
  propertyUsage: PropertyUsage[] | undefined,
  saksbehandlerValgType: string | undefined | null,
) => {
  if (!specification || propertyUsage === undefined || !saksbehandlerValgType) {
    return specification;
  }

  const relevantFields = extractRelevantSaksbehandlerValgFields(propertyUsage, saksbehandlerValgType);
  return Object.fromEntries(Object.entries(specification).filter(([field]) => relevantFields.has(field)));
};

export const useEditableModelSpecification = (brevkode: string, propertyUsage?: PropertyUsage[]) => {
  const { status, specification, error, saksbehandlerValgType } = useModelSpecificationForm(brevkode);

  const filteredSpecification = useMemo(
    () => filterModelSpecificationByPropertyUsage(specification, propertyUsage, saksbehandlerValgType),
    [specification, propertyUsage, saksbehandlerValgType],
  );

  const fields = Object.entries(filteredSpecification ?? {}).filter((entry): entry is [string, EditableField] =>
    isEditableField(entry[1]),
  );
  return { status, fields, error };
};

export const orderFieldsForEditing = (fields: [string, EditableField][]) => {
  const [enums, others] = partition(fields, ([, field]) => field.type === "enum");
  return [...enums, ...others];
};

/**
 * Brevvelgeren viser ingen saksbehandlervalg, men sender false som standardverdi for bryterne.
 */
export const SaksbehandlerValgStandardverdier = (props: { brevkode: string }) => {
  const { register } = useFormContext();
  const { status, fields, error } = useEditableModelSpecification(props.brevkode);

  if (status === "error") {
    return <ApiError error={error} title="Feil oppstod ved henting av alternativer for brevmal" />;
  }

  for (const [field, fieldType] of fields) {
    if (isBooleanField(fieldType)) {
      register(`saksbehandlerValg.${field}`, { value: false });
    }
  }
  return null;
};

export const SaksbehandlerValgModelEditor = (props: {
  fields: [string, EditableField][];
  submitOnChange?: () => void;
  readOnly?: boolean;
}) => {
  const submitOnChange = props.readOnly ? undefined : props.submitOnChange;

  return (
    <VStack gap="space-20" marginBlock="space-0 space-20">
      {orderFieldsForEditing(props.fields).map(([field, fieldType]) => {
        const fieldName = `saksbehandlerValg.${field}`;
        return fieldType.type === "enum" ? (
          <EnumEditor
            fieldName={fieldName}
            key={field}
            readOnly={props.readOnly}
            spec={fieldType}
            submitOnChange={submitOnChange}
          />
        ) : (
          <ScalarEditor
            fieldName={fieldName}
            fieldType={fieldType}
            key={field}
            readOnly={props.readOnly}
            submitOnChange={submitOnChange}
          />
        );
      })}
    </VStack>
  );
};

export function findSaksbehandlerValgTypeName(modelSpecification: LetterModelSpecification): string | null {
  const brevModel = modelSpecification?.letterModelTypeName
    ? modelSpecification.types[modelSpecification.letterModelTypeName]
    : null;

  const saksbehandlerValgModelSpec = brevModel?.saksbehandlerValg;

  return saksbehandlerValgModelSpec?.type === "object" ? saksbehandlerValgModelSpec.typeName : null;
}
