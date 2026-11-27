import { describe, expect, it } from "vitest";

import { capabilityState } from "./capabilities";

describe("capabilityState", () => {
  it("requires the server's boolean true rather than guessing from truthy or unknown values", () => {
    expect(capabilityState(true).enabled).toBe(true);
    for (const value of [false, undefined, null, "true", "ENABLED", { enabled: true }, 1]) {
      expect(capabilityState(value).enabled).toBe(false);
    }
  });
});
