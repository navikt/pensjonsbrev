import { css } from "@emotion/react";
import { Switch } from "@navikt/ds-react";
import { useState } from "react";
import { useFormContext } from "react-hook-form";

import { useModelSpecification } from "~/api/brev-queries";
import { EnumEditor } from "~/Brevredigering/ModelEditor/components/EnumEditor";
import { ScalarEditor } from "~/Brevredigering/ModelEditor/components/ScalarEditor";
import {
  convertFieldToReadableLabel,
  getFieldDefaultValue,
  isFieldNullableOrBoolean,
  isVisibleNestedFieldForEditing,
} from "~/Brevredigering/ModelEditor/components/utils";
import { type FieldType } from "~/types/brevbakerTypes";

export const FieldEditor = ({
  prependedName,
  brevkode,
  field,
  fieldType,
  submitOnChange,
  readOnly,
  includeOptionalNestedChoices,
}: {
  prependedName?: string;
  brevkode: string;
  field: string;
  fieldType: FieldType;
  submitOnChange?: () => void;
  readOnly?: boolean;
  includeOptionalNestedChoices?: boolean;
}) => {
  switch (fieldType.type) {
    case "object": {
      return fieldType.nullable ? (
        <ToggleableObjectEditor
          brevkode={brevkode}
          fieldType={fieldType}
          includeOptionalNestedChoices={includeOptionalNestedChoices}
          parentFieldName={prependedName ? `${prependedName}.${field}` : field}
          readOnly={readOnly}
          submitOnChange={submitOnChange}
          typeName={fieldType.typeName}
        />
      ) : (
        <ObjectEditor
          brevkode={brevkode}
          includeOptionalNestedChoices={includeOptionalNestedChoices}
          parentFieldName={prependedName ? `${prependedName}.${field}` : field}
          readOnly={readOnly}
          submitOnChange={submitOnChange}
          typeName={fieldType.typeName}
        />
      );
    }
    case "scalar": {
      return (
        <ScalarEditor
          field={field}
          fieldType={fieldType}
          prependName={prependedName}
          readOnly={readOnly}
          submitOnChange={submitOnChange}
        />
      );
    }
    case "array": {
      return null;
    }
    case "enum": {
      return (
        <EnumEditor
          fieldName={prependedName ? `${prependedName}.${field}` : field}
          readOnly={readOnly}
          spec={fieldType}
          submitOnChange={submitOnChange}
        />
      );
    }
  }
};

export type ObjectEditorProperties = {
  brevkode: string;
  typeName: string;
  parentFieldName?: string;
  submitOnChange?: () => void;
  readOnly?: boolean;
  includeOptionalNestedChoices?: boolean;
};

export const ObjectEditor = ({
  brevkode,
  typeName,
  parentFieldName,
  submitOnChange,
  readOnly,
  includeOptionalNestedChoices,
}: ObjectEditorProperties) => {
  const { specification: objectTypeSpecification } = useModelSpecification(brevkode, (s) => s.types[typeName]);

  return (
    <>
      {Object.entries(objectTypeSpecification ?? {})
        .filter(([, fieldType]) =>
          includeOptionalNestedChoices
            ? isVisibleNestedFieldForEditing(fieldType)
            : !isFieldNullableOrBoolean(fieldType),
        )
        .map(([field, fieldType]) => {
          const fieldName = parentFieldName ? `${parentFieldName}.${field}` : field;
          return (
            <FieldEditor
              brevkode={brevkode}
              field={fieldName}
              fieldType={fieldType}
              includeOptionalNestedChoices={includeOptionalNestedChoices}
              key={field}
              readOnly={readOnly}
              submitOnChange={submitOnChange}
            />
          );
        })}
    </>
  );
};

function ToggleableObjectEditor({
  brevkode,
  parentFieldName,
  typeName,
  fieldType,
  submitOnChange,
  readOnly,
  includeOptionalNestedChoices,
}: ObjectEditorProperties & { parentFieldName: string; fieldType: FieldType }) {
  const {
    formState: { defaultValues },
    unregister,
  } = useFormContext();
  const defaultValue = getFieldDefaultValue(defaultValues, parentFieldName);
  const [open, setOpen] = useState(defaultValue !== null && defaultValue !== undefined);

  const handleToggle = () => {
    if (open) {
      unregister(parentFieldName, { keepDefaultValue: true });
    }
    //TODO - kaller på timeout for å sørge for at requestSubmit blir kalt etter at the togglebare feltene er blitt registert
    setTimeout(() => {
      submitOnChange?.();
    }, 500);
    setOpen(!open);
  };

  return (
    <>
      <Switch checked={open} onChange={handleToggle} readOnly={readOnly}>
        {fieldType.displayText ?? convertFieldToReadableLabel(parentFieldName)}
      </Switch>

      {open && (
        <div
          css={css`
            display: contents;

            > * {
              margin-left: var(--ax-space-16);
            }
          `}
        >
          <ObjectEditor
            brevkode={brevkode}
            includeOptionalNestedChoices={includeOptionalNestedChoices}
            parentFieldName={parentFieldName}
            readOnly={readOnly}
            submitOnChange={submitOnChange}
            typeName={typeName}
          />
        </div>
      )}
    </>
  );
}
