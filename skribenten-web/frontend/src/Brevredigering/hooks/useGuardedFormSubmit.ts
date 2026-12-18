import { useRef, useState } from "react";
import { type FieldErrors, type FieldValues, type UseFormReturn } from "react-hook-form";

import { type WarnModalKind } from "~/Brevredigering/LetterEditor/components/warnModal";

type Warning = { kind: WarnModalKind; count?: number } | null;

/**
 * Shared warn-modal-guarded submit flow: validates the form, checks `getWarning()` for a
 * blocking warning (e.g. unfilled fritekst / missing tekstvalg), and if present opens the warn
 * modal and stashes the pending values instead of submitting immediately. Confirming in the modal
 * ("Fortsett") replays the stashed submit; the actual submit action (autosave vs. attestering, and
 * where to navigate afterwards) stays fully at the call site via `onConfirmedSubmit`.
 */
export function useGuardedFormSubmit<TFormData extends FieldValues>({
  form,
  getWarning,
  beforeGetWarning,
  onConfirmedSubmit,
  onInvalidSubmit,
  canSubmitWithErrors,
  onWarnModalClosed,
}: {
  form: UseFormReturn<TFormData>;
  getWarning: (missingEnumErrors: boolean) => Warning | Promise<Warning>;
  beforeGetWarning?: (values: TFormData) => boolean | Promise<boolean>;
  onConfirmedSubmit: (values: TFormData) => void;
  onInvalidSubmit?: (errors: FieldErrors<TFormData>) => void;
  canSubmitWithErrors?: (errors: FieldErrors<TFormData>) => boolean;
  /** Called when the warn modal is dismissed without confirming (e.g. to restore focus to the first unedited fritekst). Receives the warning that was showing. */
  onWarnModalClosed?: (warn: Warning) => void;
}) {
  const [warnOpen, setWarnOpen] = useState(false);
  const [warn, setWarn] = useState<Warning>(null);
  const pendingSubmitValuesRef = useRef<TFormData | null>(null);

  const checkWarning = async (values: TFormData, missingEnumErrors = false) => {
    const shouldCheckWarning = await beforeGetWarning?.(values);
    if (shouldCheckWarning === false) return;
    const warning = await getWarning(missingEnumErrors);
    if (warning) {
      pendingSubmitValuesRef.current = values;
      setWarn(warning);
      setWarnOpen(true);
      return;
    }
    pendingSubmitValuesRef.current = null;
    onConfirmedSubmit(values);
  };

  const guardedSubmit = form.handleSubmit(
    (values) => checkWarning(values),
    async (errors) => {
      onInvalidSubmit?.(errors);
      if (canSubmitWithErrors?.(errors)) {
        await checkWarning(form.getValues(), true);
      }
    },
  );

  const warnModalProps = {
    open: warnOpen,
    kind: warn?.kind ?? ("fritekst" as WarnModalKind),
    count: warn?.count ?? 0,
    onClose: () => {
      pendingSubmitValuesRef.current = null;
      setWarnOpen(false);
      onWarnModalClosed?.(warn);
      setWarn(null);
    },
    onFortsett: () => {
      const values = pendingSubmitValuesRef.current;
      pendingSubmitValuesRef.current = null;
      setWarnOpen(false);
      setWarn(null);
      if (!values) return;
      onConfirmedSubmit(values);
    },
  };

  return { guardedSubmit, warnModalProps };
}
