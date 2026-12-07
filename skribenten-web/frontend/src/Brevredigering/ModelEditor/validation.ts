import { createContext } from "react";
import { type FieldErrors, type RegisterOptions } from "react-hook-form";

import { type SaksbehandlerValgFormData } from "~/Brevredigering/hooks/useSaksbehandlerValgForm";

export const missingEnum = "missingEnum";

export const ScalarAutosaveValidationContext = createContext<
  ((name: string, rules: RegisterOptions) => () => void) | undefined
>(undefined);

export function hasOnlyMissingEnums({
  saksbehandlerValg,
  ...otherErrors
}: FieldErrors<SaksbehandlerValgFormData>): boolean {
  const entries = Object.values(saksbehandlerValg ?? {});
  return (
    Object.keys(otherErrors).length === 0 && entries.length > 0 && entries.every((error) => error?.type === missingEnum)
  );
}
