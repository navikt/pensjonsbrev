import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { ApiProblem, workshopApi } from "~/verksted/api";

import { TemplateStatistics } from "./TemplateStatistics";

function renderStatistics() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={queryClient}>
      <TemplateStatistics brevkode="BREV_1" />
    </QueryClientProvider>,
  );
}

describe("TemplateStatistics", () => {
  beforeEach(() => {
    vi.spyOn(workshopApi, "me").mockResolvedValue({ navIdent: "Z123456", name: "Test Testesen", canEdit: false });
  });

  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it("shows a successful count", async () => {
    vi.spyOn(workshopApi, "statistics").mockResolvedValue({ antallRegistreringer: 3 });
    renderStatistics();

    expect(await screen.findByText("Antall registreringer i Skribenten: 3")).toBeTruthy();
  });

  it("does not request statistics when the user is not logged in", async () => {
    vi.spyOn(workshopApi, "me").mockRejectedValue(new ApiProblem({ message: "Unauthorized", status: 401 }));
    const request = vi.spyOn(workshopApi, "statistics");
    renderStatistics();

    await waitFor(() => expect(workshopApi.me).toHaveBeenCalled());
    expect(request).not.toHaveBeenCalled();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it.each([401, 403])("does not reveal a count when access is denied with status %s", async (status) => {
    vi.spyOn(workshopApi, "statistics").mockRejectedValue(new ApiProblem({ message: "Forbidden", status }));
    renderStatistics();

    await waitFor(() => expect(workshopApi.statistics).toHaveBeenCalledWith("BREV_1"));
    expect(screen.queryByText(/Antall registreringer/)).toBeNull();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("shows a retryable technical error instead of treating failure as zero", async () => {
    const request = vi
      .spyOn(workshopApi, "statistics")
      .mockRejectedValueOnce(new ApiProblem({ message: "Unavailable", status: 503, unavailable: true }))
      .mockResolvedValue({ antallRegistreringer: 5 });
    renderStatistics();

    await screen.findByText("Statistikken for malen er midlertidig utilgjengelig");
    fireEvent.click(screen.getByRole("button", { name: "Prøv igjen" }));

    expect(await screen.findByText("Antall registreringer i Skribenten: 5")).toBeTruthy();
    expect(request).toHaveBeenCalledTimes(2);
  });
});
