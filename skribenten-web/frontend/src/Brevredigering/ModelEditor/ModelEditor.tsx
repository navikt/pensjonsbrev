import { VStack } from "@navikt/ds-react";
import { partition } from "lodash";
import { useMemo } from "react";
import { useFormContext } from "react-hook-form";

import { useModelSpecification } from "~/api/brev-queries";
import { type FieldType, type LetterModelSpecification, type PropertyUsage } from "~/types/brevbakerTypes";

import { FieldEditor } from "./components/ObjectEditor";
import { isBooleanField, isFieldNullableOrBoolean } from "./components/utils";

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

export const usePartitionedModelSpecification = (brevkode: string, propertyUsage?: PropertyUsage[]) => {
  const { status, specification, error, saksbehandlerValgType } = useModelSpecificationForm(brevkode);

  const filteredSpecification = useMemo(
    () => filterModelSpecificationByPropertyUsage(specification, propertyUsage, saksbehandlerValgType),
    [specification, propertyUsage, saksbehandlerValgType],
  );

  const allFields = Object.entries(filteredSpecification ?? {});
  const [optionalFields, requiredFields] = filteredSpecification
    ? partition(allFields, (spec) => isFieldNullableOrBoolean(spec[1]))
    : [[], []];
  return { status, allFields, optionalFields, requiredFields, error };
};

export const orderFieldsForEditing = (fields: [string, FieldType][]) => {
  const [required, optional] = partition(
    fields,
    ([, field]) => field.type === "enum" || (!field.nullable && !isBooleanField(field)),
  );
  return [...required, ...optional];
};

export const createFormElementsFromSpecification = (args: {
  specificationFormElements: {
    allFields: [string, FieldType][];
    optionalFields: [string, FieldType][];
    requiredFields: [string, FieldType][];
  };
  brevkode: string;
  submitOnChange?: () => void;
  readOnly?: boolean;
  includeOptionalNestedChoices?: boolean;
}) => {
  const toFormElement = ([field, fieldType]: [string, FieldType]) => ({
    field: field,
    fieldType: fieldType,
    element: (
      <FieldEditor
        brevkode={args.brevkode}
        field={field}
        fieldType={fieldType}
        includeOptionalNestedChoices={args.includeOptionalNestedChoices}
        key={field}
        prependedName="saksbehandlerValg"
        readOnly={args.readOnly}
        submitOnChange={args.readOnly ? undefined : args.submitOnChange}
      />
    ),
  });

  return {
    allFields: orderFieldsForEditing(args.specificationFormElements.allFields).map(toFormElement),
    optionalFields: args.specificationFormElements.optionalFields.map(toFormElement),
    requiredFields: args.specificationFormElements.requiredFields.map(toFormElement),
  };
};

export const SaksbehandlerValgModelEditor = (props: {
  brevkode: string;
  specificationFormElements: {
    allFields: [string, FieldType][];
    optionalFields: [string, FieldType][];
    requiredFields: [string, FieldType][];
  };
  fieldsToRender: "required" | "optional" | "all";
  submitOnChange?: () => void;
  readOnly?: boolean;
}) => {
  const { register } = useFormContext();
  const fieldsWithElements = createFormElementsFromSpecification({
    specificationFormElements: props.specificationFormElements,
    brevkode: props.brevkode,
    submitOnChange: props.submitOnChange,
    readOnly: props.readOnly,
    includeOptionalNestedChoices: props.fieldsToRender === "all",
  });

  if (props.fieldsToRender === "required") {
    /**
     * Boolean felter har spesialbehandling. De er (nesten) alltid non-nullable og er flagg som styrer tekstvalg i malene
     * som regnes som utenfor normen. Vi ønsker derfor ikke å vise dem i Brevvelger, da det ikke er særlig relevant der.
     *
     * Siden disse feltene er non-nullable så betyr det at vi må sende med en verdi for dem i Saksbehandlervalg-objektet,
     * og derfor må de registreres i form-et med false som verdi.
     */
    for (const field of fieldsWithElements.optionalFields) {
      if (isBooleanField(field.fieldType)) {
        register(`saksbehandlerValg.${field.field}`, { value: false });
      }
    }
  }

  return (
    <VStack gap="space-20" marginBlock="space-0 space-20">
      {fieldsWithElements[`${props.fieldsToRender}Fields`].map((field) => field.element)}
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
