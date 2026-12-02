import { createContext, useContext } from "react";

import { type LetterMetadata } from "~/types/apiTypes";

export interface SubmitTemplateOptions {
  onClick: () => void;
  label?: string;
}

export const BrevvelgerContext = createContext<{
  brevmetadata: Record<string, LetterMetadata>;
  onAddFavorittSuccess: (templateId: string) => void;
  registerSubmit: (action: SubmitTemplateOptions) => () => void;
} | null>(null);

export function useBrevvelger() {
  const context = useContext(BrevvelgerContext);
  if (!context) throw new Error("BrevvelgerContext mangler");
  return context;
}
