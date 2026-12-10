import { Heading, VStack } from "@navikt/ds-react";

import { SaksbehandlerValgModelEditor, useEditableModelSpecification } from "~/Brevredigering/ModelEditor/ModelEditor";
import { type PropertyUsage } from "~/types/brevbakerTypes";

import { ApiError } from "../ApiError";

const BrevmalAlternativer = (props: {
  brevkode: string;
  propertyUsage?: PropertyUsage[];
  submitOnChange?: () => void;
  readOnly?: boolean;
}) => {
  const { status, fields, error } = useEditableModelSpecification(props.brevkode, props.propertyUsage);

  switch (status) {
    case "error":
      return <ApiError error={error} title="Feil oppstod ved henting av alternativer for brevmal" />;
    case "success": {
      if (fields.length === 0) return null;

      return (
        <VStack gap="space-12">
          <Heading level="3" size="xsmall">
            Tekststyring
          </Heading>
          <SaksbehandlerValgModelEditor
            fields={fields}
            readOnly={props.readOnly}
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
