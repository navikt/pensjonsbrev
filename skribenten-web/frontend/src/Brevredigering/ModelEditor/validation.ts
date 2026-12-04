import { createContext } from "react";
import { type FieldErrors, type RegisterOptions } from "react-hook-form";

export const missingEnum = "missingEnum";

export const ScalarAutosaveValidationContext = createContext<
  ((name: string, rules: RegisterOptions) => () => void) | undefined
>(undefined);

export function hasOnlyMissingEnums(errors: FieldErrors): boolean {
  const entries = Object.values(errors);
  return (
    entries.length > 0 &&
    entries.every((error) =>
      error && typeof error.type === "string"
        ? error.type === missingEnum
        : error != null && hasOnlyMissingEnums(error as FieldErrors),
    )
  );
}
