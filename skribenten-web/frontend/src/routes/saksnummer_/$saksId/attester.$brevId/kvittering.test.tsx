import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import axios from "axios";
import { afterEach, describe, expect, it, vi } from "vitest";

import { NavButtons } from "./kvittering";

function renderNavButtons() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <NavButtons enhetsId="enhet-1" penny="https://penny.example" pid="12345678910" saksId="sak-1" />
    </QueryClientProvider>,
  );
}

describe("<NavButtons />", () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("uses the encrypted PID in the brukeroversikt link", async () => {
    vi.spyOn(axios, "post").mockResolvedValueOnce({ data: "encrypted pid/with?chars" });

    renderNavButtons();

    const brukeroversiktLink = await screen.findByRole("button", { name: "Gå til brukeroversikt" });
    const brukeroversiktHref = brukeroversiktLink.getAttribute("href");
    expect(brukeroversiktHref).toBe(
      "https://penny.example/brukeroversikt/encrypted%20pid%2Fwith%3Fchars?saksbehandlerValgtEnhet=enhet-1&vmctx=BRU1",
    );
    expect(brukeroversiktHref).not.toContain("12345678910");
    await waitFor(() => {
      expect(axios.post).toHaveBeenCalledExactlyOnceWith("/bff/skribenten-backend/krypter", '"12345678910"', {
        headers: { "Content-Type": "application/json" },
      });
    });
  });

  it("shows a clear error if the PID cannot be encrypted", async () => {
    vi.spyOn(axios, "post").mockRejectedValueOnce(new Error("Encryption failed"));

    renderNavButtons();

    expect((await screen.findByRole("alert")).textContent).toBe("Kunne ikke klargjøre lenken til brukeroversikten.");
    expect(screen.queryByRole("button", { name: "Gå til brukeroversikt" })).toBeNull();
    expect(screen.getByRole("button", { name: "Gå til dokumentoversikt" })).toBeTruthy();
  });
});
