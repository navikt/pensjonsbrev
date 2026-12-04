import get from "lodash/get";
import isEqual from "lodash/isEqual";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  type FieldErrors,
  type FieldPath,
  type FieldValues,
  type RegisterOptions,
  useForm,
  useFormState,
} from "react-hook-form";

import { useManagedLetterEditorContext } from "~/components/ManagedLetterEditor/ManagedLetterEditorContext";
import { type SaksbehandlerValg } from "~/types/brev";

export interface SaksbehandlerValgFormData {
  saksbehandlerValg: SaksbehandlerValg;
}

// Unset form fields are `undefined` keys, which are dropped when sent; compare the choices as they are sent.
const isSameValg = (a: SaksbehandlerValg, b: SaksbehandlerValg) =>
  isEqual(JSON.parse(JSON.stringify(a)), JSON.parse(JSON.stringify(b)));

function errorFieldNames(errors: FieldErrors, prefix = ""): string[] {
  return Object.entries(errors).flatMap(([key, error]) => {
    const name = prefix ? `${prefix}.${key}` : key;
    if (!error) return [];
    return typeof error.type === "string" ? [name] : errorFieldNames(error as FieldErrors, name);
  });
}

/**
 * Keeps the form for tekstvalg and overstyringer in sync with the letter editor. Valid changes are handed to
 * the editor, which debounces and merges them into the letter. Choices applied by the editor (merge, undo/redo,
 * reset) are written back to the form without overwriting values the user has changed since.
 */
export function useSaksbehandlerValgForm({
  isLocked,
  onBeforeChange,
}: {
  /** While locked, e.g. during the final submit, form changes are not handed to the editor. */
  isLocked: () => boolean;
  onBeforeChange: (valg: SaksbehandlerValg) => void;
}) {
  const { editorState, updateSaksbehandlerValg, registerLetterResetHandler } = useManagedLetterEditorContext();
  const editorValg = editorState.saksbehandlerValg;
  const defaultValues = useMemo(() => ({ saksbehandlerValg: { ...editorValg } }), [editorValg]);
  const form = useForm<SaksbehandlerValgFormData>({ defaultValues });
  const { errors } = useFormState({ control: form.control });
  const errorsRef = useRef(errors);
  errorsRef.current = errors;
  // Autosave must check all scalar values without validating untouched fields in the visible form.
  const scalarValidationForm = useForm<FieldValues>();
  const [resetVersion, setResetVersion] = useState(0);
  const registerScalar = useCallback(
    (name: string, rules: RegisterOptions) => {
      scalarValidationForm.register(name, rules);
      return () => scalarValidationForm.unregister(name);
    },
    [scalarValidationForm],
  );

  // Only the latest validation may update the editor; an older one could otherwise apply outdated values.
  const validationRevision = useRef(0);
  const previousEditorValg = useRef(editorValg);

  const applyValgChange = (updatedValg: SaksbehandlerValg) => {
    if (isEqual(updatedValg, form.getValues().saksbehandlerValg) && !isSameValg(updatedValg, editorValg)) {
      onBeforeChange(updatedValg);
      updateSaksbehandlerValg(updatedValg);
    }
  };

  const onValgChange = () => {
    if (isLocked()) return;
    const revision = ++validationRevision.current;
    const updatedValg = structuredClone(form.getValues().saksbehandlerValg);
    scalarValidationForm.reset({ saksbehandlerValg: updatedValg }, { keepFieldsRef: true });
    scalarValidationForm.trigger().then((isValid) => {
      if (
        !isLocked() &&
        isValid &&
        revision === validationRevision.current &&
        isEqual(updatedValg, form.getValues().saksbehandlerValg)
      ) {
        applyValgChange(updatedValg);
      }
    });
  };

  const flushPendingChange = (valg: SaksbehandlerValg): boolean => {
    validationRevision.current++;
    if (!isEqual(valg, form.getValues().saksbehandlerValg)) return false;
    applyValgChange(valg);
    return true;
  };

  const cancelPendingChange = () => {
    validationRevision.current++;
  };

  useEffect(() => {
    const currentValg = structuredClone(form.getValues().saksbehandlerValg);
    const hasNewerFormValues =
      !isEqual(currentValg, previousEditorValg.current) && !isEqual(currentValg, defaultValues.saksbehandlerValg);
    const errorNames = errorFieldNames(errorsRef.current);
    form.reset(defaultValues, {
      keepDirtyValues: hasNewerFormValues,
      keepErrors: true,
      keepFieldsRef: true,
      keepSubmitCount: true,
      keepIsSubmitted: true,
    });
    const updatedValg = form.getValues().saksbehandlerValg;
    const changedErrors = errorNames.filter(
      (name) => !isEqual(get({ saksbehandlerValg: currentValg }, name), get({ saksbehandlerValg: updatedValg }, name)),
    ) as FieldPath<SaksbehandlerValgFormData>[];
    if (changedErrors.length > 0) void form.trigger(changedErrors);
    previousEditorValg.current = defaultValues.saksbehandlerValg;
  }, [defaultValues, form]);

  useEffect(() => {
    // Resetting to the template discards choices that are still only in the form, e.g. awaiting a field debounce.
    registerLetterResetHandler((response) => {
      validationRevision.current++;
      previousEditorValg.current = response.saksbehandlerValg;
      form.reset({ saksbehandlerValg: { ...response.saksbehandlerValg } });
      setResetVersion((version) => version + 1);
    });
    return () => registerLetterResetHandler(null);
  }, [form, registerLetterResetHandler]);

  return { form, onValgChange, flushPendingChange, cancelPendingChange, registerScalar, resetVersion };
}
