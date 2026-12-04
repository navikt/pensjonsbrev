import { DatePicker, Switch, TextField, useDatepicker } from "@navikt/ds-react";
import { useContext, useEffect, useMemo, useRef } from "react";
import { Controller, type RegisterOptions, useFormContext, useWatch } from "react-hook-form";

import { convertFieldToReadableLabel, getFieldDefaultValue } from "~/Brevredigering/ModelEditor/components/utils";
import { ScalarAutosaveValidationContext } from "~/Brevredigering/ModelEditor/validation";
import { FullWidthDatePickerWrapper } from "~/components/FullWidthDatePickerWrapper";
import { type TScalar } from "~/types/brevbakerTypes";
import { formatDateWithoutTimezone, parseDate } from "~/utils/dateUtils";

function useScalarAutosaveValidation(name: string, rules: RegisterOptions) {
  const registerScalar = useContext(ScalarAutosaveValidationContext);
  useEffect(() => registerScalar?.(name, rules), [name, registerScalar, rules]);
  return registerScalar !== undefined;
}

export const ScalarEditor = ({
  prependName,
  fieldType,
  field,
  submitOnChange,
  readOnly,
}: {
  prependName?: string;
  field: string;
  fieldType: TScalar;
  submitOnChange?: () => void;
  readOnly?: boolean;
}) => {
  switch (fieldType.kind) {
    case "NUMBER": {
      return (
        <AutoSavingTextField
          field={field}
          fieldType={fieldType}
          onSubmit={submitOnChange}
          prependName={prependName}
          readOnly={readOnly}
          step={1}
          timeoutTimer={2000}
          type="number"
        />
      );
    }
    case "DOUBLE": {
      return (
        <AutoSavingTextField
          field={field}
          fieldType={fieldType}
          onSubmit={submitOnChange}
          prependName={prependName}
          readOnly={readOnly}
          step={0.1}
          timeoutTimer={2500}
          type="number"
        />
      );
    }
    case "STRING": {
      return (
        <AutoSavingTextField
          field={field}
          fieldType={fieldType}
          onSubmit={submitOnChange}
          prependName={prependName}
          readOnly={readOnly}
          timeoutTimer={2500}
          type="text"
        />
      );
    }
    case "BOOLEAN": {
      return (
        <SwitchField
          field={field}
          fieldType={fieldType}
          onSubmit={submitOnChange}
          prependName={prependName}
          readOnly={readOnly}
        />
      );
    }
    case "DATE": {
      return (
        <ControlledDatePicker
          field={field}
          fieldType={fieldType}
          onSubmit={submitOnChange}
          prependName={prependName}
          readOnly={readOnly}
        />
      );
    }
  }
};

const SwitchField = (props: {
  prependName?: string;
  field: string;
  fieldType: TScalar;
  onSubmit?: () => void;
  readOnly?: boolean;
}) => {
  const { getFieldState, formState } = useFormContext();
  const fieldName = props.prependName ? `${props.prependName}.${props.field}` : props.field;
  const fieldState = getFieldState(fieldName, formState);

  /**
   * useEffekten er brukt kun i forbindelse med autolagring
   *
   * Vi gjør en submit ved onChange, og prøver på nytt hver 3 sekund dersom kallet feilet.
   */
  useEffect(() => {
    const onSubmit = props.onSubmit;
    if (fieldState.isDirty && onSubmit !== undefined) {
      const timeout = setTimeout(() => {
        onSubmit();
      }, 3000);

      return () => clearTimeout(timeout);
    }
  }, [fieldState.isDirty, props.onSubmit]);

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
              props.onSubmit?.();
            }}
            readOnly={props.readOnly}
            size="small"
          >
            {props.fieldType.displayText ?? convertFieldToReadableLabel(props.field)}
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
export const AutoSavingTextField = (props: {
  prependName?: string;
  field: string;
  fieldType: TScalar;
  type: "number" | "text";
  step?: number;
  timeoutTimer: number;
  onSubmit?: () => void;
  label?: string;
  autocomplete?: string;
  readOnly?: boolean;
}) => {
  const { getFieldState, watch, formState, trigger } = useFormContext();

  const fieldName = props.prependName ? `${props.prependName}.${props.field}` : props.field;
  const rules = useMemo(
    () => ({
      required: props.fieldType.nullable ? false : "Må oppgis",
      pattern: valideringsmoenster(props.fieldType.kind),
      validate:
        props.fieldType.kind === "DOUBLE"
          ? (value: string | number | null | undefined) =>
              value == null ||
              value === "" ||
              (String(value).trim() !== "" && Number.isFinite(Number(value))) ||
              "Må være et tall"
          : undefined,
    }),
    [props.fieldType.nullable, props.fieldType.kind],
  );
  const validateOnEdit = useScalarAutosaveValidation(fieldName, rules);
  const fieldState = getFieldState(fieldName, formState);
  const watchedValue = watch(fieldName);

  /**
   * useEffekten er brukt kun i forbindelse med autolagring
   */
  useEffect(() => {
    const onSubmit = props.onSubmit;
    if (fieldState.isDirty && (props.fieldType.nullable ? true : !!watchedValue) && onSubmit) {
      const timeout = setTimeout(() => {
        onSubmit();
      }, props.timeoutTimer);

      return () => clearTimeout(timeout);
    }
  }, [
    fieldState.isDirty,
    watchedValue,
    watch,
    props.timeoutTimer,
    props.onSubmit,
    props.field,
    props.fieldType.nullable,
  ]);

  return (
    <Controller
      name={fieldName}
      render={({ field, fieldState }) => (
        <TextField
          {...field}
          autoComplete={props.autocomplete ?? "off"}
          error={fieldState.error?.message}
          inputMode={props.type === "number" ? "numeric" : undefined}
          label={props.fieldType.displayText ?? props.label ?? convertFieldToReadableLabel(fieldName)}
          onChange={(e) => {
            field.onChange(e.target.value || null);
            if (validateOnEdit) void trigger(fieldName);
          }}
          readOnly={props.readOnly}
          size="small"
          step={props.step}
          value={field.value ?? ""}
        />
      )}
      rules={rules}
    />
  );
};

function valideringsmoenster(kind: TScalar["kind"]) {
  switch (kind) {
    case "NUMBER":
      return {
        value: /^\d+$/,
        message: "Må være et tall",
      };
    case "DOUBLE":
    case "STRING":
    case "BOOLEAN":
    case "DATE":
      return undefined;
  }
}

/**
 * Componenten har mulighet til å autolagre endringer i feltet etter en gitt timeout dersom onSubmit sendes med.
 * Ellers, kan den også brukes som et vanlig tekst felt.
 */
const ControlledDatePicker = (props: {
  prependName?: string;
  field: string;
  fieldType: TScalar;
  onSubmit?: () => void;
  readOnly?: boolean;
}) => {
  const {
    control,
    getFieldState,
    trigger,
    watch,
    formState: { defaultValues },
  } = useFormContext();

  const fieldName = props.prependName ? `${props.prependName}.${props.field}` : props.field;
  const invalidDate = useRef(false);
  const rules = useMemo(
    () => ({
      validate: (value: string | null | undefined) =>
        invalidDate.current ? "Skriv inn en gyldig dato" : props.fieldType.nullable || !!value || "Må oppgis",
    }),
    [props.fieldType.nullable],
  );
  const validateOnEdit = useScalarAutosaveValidation(fieldName, rules);
  const watchedValue = useWatch({ name: fieldName, control: control });
  const fieldState = getFieldState(fieldName);

  /**
   * useEffekten er brukt kun i forbindelse med autolagring
   */
  useEffect(() => {
    const onSubmit = props.onSubmit;
    if (fieldState.isDirty && watchedValue && onSubmit) {
      const timeout = setTimeout(() => {
        onSubmit();
      }, 500);

      return () => clearTimeout(timeout);
    }
  }, [fieldState.isDirty, watchedValue, watch, props.onSubmit, fieldName]);

  const defaultValue = getFieldDefaultValue(defaultValues, fieldName);

  return (
    <Controller
      control={control}
      name={fieldName}
      render={({ field, fieldState }) => (
        <DatePickerEditor
          defaultValue={defaultValue}
          error={fieldState.error?.message}
          label={props.fieldType.displayText ?? convertFieldToReadableLabel(fieldName)}
          onChange={field.onChange}
          onValidation={(invalid) => {
            invalidDate.current = invalid;
            if (validateOnEdit) void trigger(fieldName);
          }}
          readOnly={props.readOnly}
        />
      )}
      rules={rules}
    />
  );
};

/**
 * en basic datepicker som tar hånd om setup.
 */
function DatePickerEditor({
  error,
  defaultValue,
  onChange,
  onValidation,
  label,
  readOnly,
}: {
  error?: string;
  label: string;
  defaultValue?: string;
  onChange: (newDate: string) => void;
  onValidation: (invalid: boolean) => void;
  readOnly?: boolean;
}) {
  const datepicker = useDatepicker({
    defaultSelected: defaultValue ? parseDate(defaultValue) : undefined,
    onDateChange: (date) => {
      onChange(date ? formatDateWithoutTimezone(date) : "");
    },
    onValidate: (validation) => onValidation(!validation.isValidDate && !validation.isEmpty),
  });

  return (
    <FullWidthDatePickerWrapper>
      <DatePicker {...datepicker.datepickerProps}>
        <DatePicker.Input
          data-testid="datepicker-editor"
          {...datepicker.inputProps}
          error={error}
          label={label}
          readOnly={readOnly}
          size="small"
        />
      </DatePicker>
    </FullWidthDatePickerWrapper>
  );
}
