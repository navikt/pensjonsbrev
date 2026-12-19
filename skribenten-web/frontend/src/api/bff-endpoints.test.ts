import axios from "axios";
import { afterEach, describe, expect, it, vi } from "vitest";

import { krypterPid } from "~/api/bff-endpoints";

describe("krypterPid", () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("sends the PID to the backend encryption route and returns the encrypted value", async () => {
    vi.spyOn(axios, "post").mockResolvedValueOnce({ data: "encrypted-pid" });

    await expect(krypterPid("12345678910")).resolves.toBe("encrypted-pid");
    expect(axios.post).toHaveBeenCalledExactlyOnceWith("/bff/skribenten-backend/krypter", '"12345678910"', {
      headers: { "Content-Type": "application/json" },
    });
  });
});
