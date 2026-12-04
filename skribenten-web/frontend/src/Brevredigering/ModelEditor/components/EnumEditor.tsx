import { Radio, RadioGroup } from "@navikt/ds-react";
import { Controller, useFormContext } from "react-hook-form";

import { type TEnum } from "~/types/brevbakerTypes";

import { missingEnum } from "../validation";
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
  const { control, trigger } = useFormContext();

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
            if (fieldState.invalid) void trigger(fieldName);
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
        validate: {
          [missingEnum]: (value) => !!value || "Obligatorisk: du må velge et alternativ",
        },
      }}
    />
  );
};
