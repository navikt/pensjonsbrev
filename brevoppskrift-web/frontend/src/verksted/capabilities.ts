export type CapabilityState = { enabled: boolean; label: string };

export function capabilityState(value: unknown): CapabilityState {
  return {
    enabled: value === true,
    label: value === true ? "Aktiv" : value === false ? "Ikke aktiv" : "Ukjent",
  };
}
