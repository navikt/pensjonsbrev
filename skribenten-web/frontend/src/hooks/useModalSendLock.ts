import { type ReactEventHandler, useRef, useState } from "react";

/**
 * Runs one send action at a time and keeps the modal open while it runs. Spread `modalProps` on the Modal and
 * hide the close button and disable Avbryt while `sending`.
 */
export function useModalSendLock() {
  const [sending, setSending] = useState(false);
  // The state updates after rendering; the ref also stops a second click or Esc in the same render.
  const sendingRef = useRef(false);

  const run = async (action: () => Promise<void>) => {
    if (sendingRef.current) return;
    sendingRef.current = true;
    setSending(true);
    try {
      await action();
    } finally {
      sendingRef.current = false;
      setSending(false);
    }
  };

  const modalProps: { onBeforeClose: () => boolean; onCancel: ReactEventHandler<HTMLDialogElement> } = {
    onBeforeClose: () => !sendingRef.current,
    onCancel: (event) => {
      if (sendingRef.current) event.preventDefault();
    },
  };

  return { sending, run, modalProps };
}
