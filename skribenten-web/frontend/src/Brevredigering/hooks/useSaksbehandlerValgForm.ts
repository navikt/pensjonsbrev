import isEqual from "lodash/isEqual";
import { useEffect, useMemo, useRef } from "react";
import { useForm, useFormState } from "react-hook-form";

import { hasInvalidNumber } from "~/Brevredigering/ModelEditor/validation";
import { useManagedLetterEditorContext } from "~/components/ManagedLetterEditor/ManagedLetterEditorContext";
import { type SaksbehandlerValg } from "~/types/brev";

export interface SaksbehandlerValgFormData {
  saksbehandlerValg: SaksbehandlerValg;
}

// Unset form fields are `undefined` keys, which are dropped when sent; compare the choices as they are sent.
const isSameValg = (a: SaksbehandlerValg, b: SaksbehandlerValg) =>
  isEqual(JSON.parse(JSON.stringify(a)), JSON.parse(JSON.stringify(b)));

/**
 * Keeps the form for tekstvalg and overstyringer in sync with the letter editor. Valid changes are handed to
 * the editor, which debounces and merges them into the letter. Choices applied by the editor (merge, undo/redo,
 * reset) are written back to the form without overwriting values the user has changed since.
 */
export function useSaksbehandlerValgForm({
  numberFields,
  isLocked,
  onBeforeChange,
}: {
  /** Autosave skips changes while any of these fields holds an invalid number. */
  numberFields: string[];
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
  const previousEditorValg = useRef(editorValg);

  const applyValgChange = (updatedValg: SaksbehandlerValg) => {
    if (!isSameValg(updatedValg, editorValg)) {
      onBeforeChange(updatedValg);
      updateSaksbehandlerValg(updatedValg);
    }
  };

  const onValgChange = () => {
    if (isLocked()) return;
    const updatedValg = structuredClone(form.getValues().saksbehandlerValg);
    if (!hasInvalidNumber(numberFields, updatedValg)) applyValgChange(updatedValg);
  };

  const flushPendingChange = (valg: SaksbehandlerValg): boolean => {
    if (!isEqual(valg, form.getValues().saksbehandlerValg)) return false;
    applyValgChange(valg);
    return true;
  };

  useEffect(() => {
    const currentValg = structuredClone(form.getValues().saksbehandlerValg);
    const hasNewerFormValues =
      !isEqual(currentValg, previousEditorValg.current) && !isEqual(currentValg, defaultValues.saksbehandlerValg);
    const errorNames = Object.keys(errorsRef.current.saksbehandlerValg ?? {}).map(
      (key) => `saksbehandlerValg.${key}` as const,
    );
    // Keep errors and submit state so errors shown after Fortsett remain and revalidate on change.
    form.reset(defaultValues, {
      keepDirtyValues: hasNewerFormValues,
      keepErrors: true,
      keepFieldsRef: true,
      keepSubmitCount: true,
      keepIsSubmitted: true,
    });
    // Choices applied by the editor (e.g. undo/redo) may resolve or reintroduce errors.
    if (errorNames.length > 0) void form.trigger(errorNames);
    previousEditorValg.current = defaultValues.saksbehandlerValg;
  }, [defaultValues, form]);

  useEffect(() => {
    // Resetting to the template discards choices that are still only in the form, e.g. awaiting a field debounce.
    registerLetterResetHandler((response) => {
      previousEditorValg.current = response.saksbehandlerValg;
      form.reset({ saksbehandlerValg: { ...response.saksbehandlerValg } }, { keepFieldsRef: true });
    });
    return () => registerLetterResetHandler(null);
  }, [form, registerLetterResetHandler]);

  return { form, onValgChange, flushPendingChange };
}
