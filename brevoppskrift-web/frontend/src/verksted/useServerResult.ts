import { useCallback, useEffect, useRef, useState } from "react";

import { type ApiProblem, toApiProblem } from "./api";

export type ServerResult<T> = {
  data: T | undefined;
  error: ApiProblem | undefined;
  loading: boolean;
  stale: boolean;
  refresh: () => void;
};

export function useServerResult<T>(
  input: unknown,
  fetcher: () => Promise<T>,
  enabled: boolean,
  delayMs = 700,
): ServerResult<T> {
  const [state, setState] = useState<{
    data?: T;
    error?: ApiProblem;
    loading: boolean;
    forInput?: unknown;
    errorForInput?: unknown;
  }>({ loading: false });
  const sequence = useRef(0);
  const fetcherRef = useRef(fetcher);
  useEffect(() => {
    fetcherRef.current = fetcher;
  });
  const [tick, setTick] = useState(0);

  // biome-ignore lint/correctness/useExhaustiveDependencies: tick utløser eksplisitt ny henting
  useEffect(() => {
    if (!enabled) return;
    const id = ++sequence.current;
    const timer = setTimeout(() => {
      setState((previous) => ({ ...previous, error: undefined, loading: true }));
      Promise.resolve()
        .then(() => fetcherRef.current())
        .then((data) => {
          if (id === sequence.current) setState({ data, loading: false, forInput: input });
        })
        .catch((error: unknown) => {
          if (id === sequence.current) {
            setState((previous) => ({
              ...previous,
              error: toApiProblem(error),
              loading: false,
              errorForInput: input,
            }));
          }
        });
    }, delayMs);
    return () => {
      clearTimeout(timer);
      sequence.current++;
    };
  }, [input, enabled, delayMs, tick]);

  return {
    data: state.data,
    error: state.errorForInput === input ? state.error : undefined,
    loading: enabled && state.loading,
    stale: state.forInput !== input,
    refresh: useCallback(() => setTick((previous) => previous + 1), []),
  };
}
