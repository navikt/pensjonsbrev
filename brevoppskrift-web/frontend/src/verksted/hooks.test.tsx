import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, renderHook, waitFor } from "@testing-library/react";
import { type ReactNode } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { ApiProblem, workshopApi } from "./api";
import { useDraftsLoader } from "./hooks";

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

function mount() {
  const client = new QueryClient();
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={client}>{children}</QueryClientProvider>
  );
  return renderHook(useDraftsLoader, { wrapper });
}

describe("useDraftsLoader", () => {
  it("loads drafts only after authentication succeeds, including for readers", async () => {
    const me = Promise.withResolvers<{ navIdent: string; name: string; canEdit: boolean }>();
    vi.spyOn(workshopApi, "me").mockReturnValue(me.promise);
    const drafts = vi.spyOn(workshopApi, "drafts").mockResolvedValue([]);
    const { result } = mount();
    expect(drafts).not.toHaveBeenCalled();
    me.resolve({ navIdent: "Test", name: "Test", canEdit: false });
    await waitFor(() => expect(result.current.drafts.isSuccess).toBe(true));
    expect(drafts).toHaveBeenCalledTimes(1);
  });

  it.each([401, 503])("does not request drafts or retry automatically after /meg returns %s", async (status) => {
    const me = vi.spyOn(workshopApi, "me").mockRejectedValue(new ApiProblem({ message: "Avvist", status }));
    const drafts = vi.spyOn(workshopApi, "drafts");
    const { result } = mount();
    await waitFor(() => expect(result.current.me.isError).toBe(true));
    expect(me).toHaveBeenCalledTimes(1);
    expect(drafts).not.toHaveBeenCalled();
    expect(result.current.me.error).toMatchObject({ status });
  });
});
