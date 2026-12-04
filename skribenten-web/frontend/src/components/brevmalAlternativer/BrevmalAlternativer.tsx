import { Heading, VStack } from "@navikt/ds-react";

import {
  SaksbehandlerValgModelEditor,
  usePartitionedModelSpecification,
} from "~/Brevredigering/ModelEditor/ModelEditor";
import { type PropertyUsage } from "~/types/brevbakerTypes";

import { ApiError } from "../ApiError";

const BrevmalAlternativer = (props: {
  brevkode: string;
  propertyUsage?: PropertyUsage[];
  submitOnChange?: () => void;
  onlyShowRequired?: boolean;
  readOnly?: boolean;
}) => {
  const specificationFormElements = usePartitionedModelSpecification(props.brevkode, props.propertyUsage);

  switch (specificationFormElements.status) {
    case "error":
      return (
        <ApiError
          error={specificationFormElements.error}
          title="Feil oppstod ved henting av alternativer for brevmal"
        />
      );
    case "success": {
      const { optionalFields, requiredFields } = specificationFormElements;
      if (optionalFields.length === 0 && requiredFields.length === 0) return null;

      return (
        <VStack gap="space-12">
          {!props.onlyShowRequired && (
            <Heading level="3" size="xsmall">
              Tekststyring
            </Heading>
          )}
          <SaksbehandlerValgModelEditor
            brevkode={props.brevkode}
            fieldsToRender={props.onlyShowRequired ? "required" : "all"}
            readOnly={props.readOnly}
            specificationFormElements={specificationFormElements}
            submitOnChange={props.submitOnChange}
          />
        </VStack>
      );
    }
    default:
      return null;
  }
};

export default BrevmalAlternativer;
