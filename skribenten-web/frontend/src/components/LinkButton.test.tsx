import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { LinkButton } from "~/components/LinkButton";

const { navigate, trackClick } = vi.hoisted(() => ({ navigate: vi.fn(), trackClick: vi.fn() }));
vi.mock("@tanstack/react-router", () => ({ useNavigate: () => navigate }));
vi.mock("~/utils/clickTracking", () => ({ trackClick }));

beforeEach(() => {
  navigate.mockClear();
  trackClick.mockClear();
});

describe("LinkButton", () => {
  it("navigates with parameters but tracks only the route template", async () => {
    const user = userEvent.setup();
    const navigation = {
      to: "/saksnummer/$saksId/brevbehandler/brev/$brevId" as const,
      params: { saksId: "123456", brevId: 42 },
      search: { enhetsId: "1234", vedtaksId: "98765" },
    };
    render(<LinkButton label="Gå til brevbehandler" navigation={navigation} trackingComponent="brev låst" />);

    await user.click(screen.getByRole("button", { name: "Gå til brevbehandler" }));

    expect(trackClick).toHaveBeenCalledOnce();
    expect(trackClick).toHaveBeenCalledWith({
      lenketekst: "Gå til brevbehandler",
      komponent: "brev låst",
      destinasjon: "/saksnummer/:saksId/brevbehandler/brev/:brevId",
    });
    expect(navigate).toHaveBeenCalledWith(navigation);
  });

  it("does not track or navigate when disabled", async () => {
    const user = userEvent.setup();
    render(<LinkButton disabled label="Gå til forsiden" navigation={{ to: "/" }} trackingComponent="feilside" />);

    await user.click(screen.getByRole("button", { name: "Gå til forsiden" }));

    expect(trackClick).not.toHaveBeenCalled();
    expect(navigate).not.toHaveBeenCalled();
  });
});
