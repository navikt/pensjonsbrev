import { createContext, useContext, useLayoutEffect, useRef } from "react";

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

export function useFooterSubmitForm(label?: string) {
  const { registerSubmit } = useBrevvelger();
  const formRef = useRef<HTMLFormElement>(null);
  useLayoutEffect(
    () => registerSubmit({ onClick: () => formRef.current?.requestSubmit(), label }),
    [registerSubmit, label],
  );
  return formRef;
}
