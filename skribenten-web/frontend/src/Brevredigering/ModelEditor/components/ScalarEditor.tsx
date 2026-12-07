import { Switch, TextField } from "@navikt/ds-react";
import { useContext, useEffect, useMemo } from "react";
import { Controller, type RegisterOptions, useFormContext } from "react-hook-form";

import { convertFieldToReadableLabel, type EditableScalar } from "~/Brevredigering/ModelEditor/components/utils";
import { ScalarAutosaveValidationContext } from "~/Brevredigering/ModelEditor/validation";

function useScalarAutosaveValidation(name: string, rules: RegisterOptions) {
  const registerScalar = useContext(ScalarAutosaveValidationContext);
  useEffect(() => registerScalar?.(name, rules), [name, registerScalar, rules]);
  return registerScalar !== undefined;
}

type ScalarEditorProps = {
  fieldName: string;
  fieldType: EditableScalar;
  submitOnChange?: () => void;
  readOnly?: boolean;
};

export const ScalarEditor = (props: ScalarEditorProps) =>
  props.fieldType.kind === "BOOLEAN" ? <SwitchField {...props} /> : <AutoSavingTextField {...props} />;

const SwitchField = ({ fieldName, fieldType, submitOnChange, readOnly }: ScalarEditorProps) => {
  const { getFieldState, formState } = useFormContext();
  const fieldState = getFieldState(fieldName, formState);

  /**
   * useEffekten er brukt kun i forbindelse med autolagring
   *
   * Vi gjør en submit ved onChange, og prøver på nytt hver 3 sekund dersom kallet feilet.
   */
  useEffect(() => {
    if (fieldState.isDirty && submitOnChange) {
      const timeout = setTimeout(submitOnChange, 3000);

      return () => clearTimeout(timeout);
    }
  }, [fieldState.isDirty, submitOnChange]);

  return (
    <div>
      <Controller
        defaultValue={false}
        name={fieldName}
        render={({ field }) => (
          <Switch
            {...field}
            checked={field.value ?? false}
            onChange={(v) => {
              field.onChange(v.target.checked);
              submitOnChange?.();
            }}
            readOnly={readOnly}
            size="small"
          >
            {fieldType.displayText ?? convertFieldToReadableLabel(fieldName)}
          </Switch>
        )}
      />
    </div>
  );
};

/**
 * Componenten har mulighet til å autolagre endringer i feltet etter en gitt timeout dersom onSubmit sendes med.
 * Ellers, kan den også brukes som et vanlig tekst felt.
 */
const AutoSavingTextField = ({ fieldName, fieldType, submitOnChange, readOnly }: ScalarEditorProps) => {
  const { getFieldState, watch, formState, trigger } = useFormContext();

  const isNumber = fieldType.kind === "NUMBER";
  const rules = useMemo(
    () => ({ pattern: isNumber ? { value: /^\d+$/, message: "Må være et tall" } : undefined }),
    [isNumber],
  );
  const validateOnEdit = useScalarAutosaveValidation(fieldName, rules);
  const fieldState = getFieldState(fieldName, formState);
  const watchedValue = watch(fieldName);

  /**
   * useEffekten er brukt kun i forbindelse med autolagring
   */
  useEffect(() => {
    if (fieldState.isDirty && submitOnChange) {
      const timeout = setTimeout(submitOnChange, isNumber ? 2000 : 2500);

      return () => clearTimeout(timeout);
    }
  }, [fieldState.isDirty, watchedValue, isNumber, submitOnChange]);

  return (
    <Controller
      name={fieldName}
      render={({ field, fieldState }) => (
        <TextField
          {...field}
          autoComplete="off"
          error={fieldState.error?.message}
          inputMode={isNumber ? "numeric" : undefined}
          label={fieldType.displayText ?? convertFieldToReadableLabel(fieldName)}
          onChange={(e) => {
            field.onChange(e.target.value || null);
            if (validateOnEdit) void trigger(fieldName);
          }}
          readOnly={readOnly}
          size="small"
          value={field.value ?? ""}
        />
      )}
      rules={rules}
    />
  );
};
