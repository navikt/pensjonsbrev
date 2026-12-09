import { Radio, RadioGroup } from "@navikt/ds-react";
import { Controller, useFormContext } from "react-hook-form";

import { type TEnum } from "~/types/brevbakerTypes";

import { convertFieldToReadableLabel } from "./utils";

export const EnumEditor = ({
  fieldName,
  spec,
  submitOnChange,
  readOnly,
}: {
  fieldName: string;
  spec: TEnum;
  submitOnChange?: () => void;
  readOnly?: boolean;
}) => {
  const { control } = useFormContext();

  return (
    <Controller
      control={control}
      name={fieldName}
      render={({ field, fieldState }) => (
        <RadioGroup
          {...field}
          error={fieldState.error?.message}
          legend={spec.displayText ?? convertFieldToReadableLabel(fieldName)}
          name={fieldName}
          onChange={(value) => {
            field.onChange(value);
            submitOnChange?.();
          }}
          readOnly={readOnly}
          size="small"
          value={field.value ?? null}
        >
          {spec.values.map((value) => (
            <Radio key={value.value} value={value.value}>
              {value.displayText ?? value.value}
            </Radio>
          ))}
        </RadioGroup>
      )}
      rules={{
        required: spec.nullable ? false : "Obligatorisk: du må velge et alternativ",
      }}
    />
  );
};
