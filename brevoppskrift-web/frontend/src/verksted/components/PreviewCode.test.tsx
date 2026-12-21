import { act, cleanup, fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";

import { draft } from "~test/fixtures/workshop";

import { ApiProblem, workshopApi } from "../api";
import { CodePanel } from "./CodePanel";
import { PreviewPane } from "./PreviewPane";

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  vi.useRealTimers();
});
const load = () =>
  act(async () => {
    await vi.advanceTimersByTimeAsync(1000);
  });

describe("server preview and generated code", () => {
  it("keeps the previous sandboxed preview after an error and recovers explicitly", async () => {
    vi.useFakeTimers();
    const original = draft();
    const preview = vi
      .spyOn(workshopApi, "preview")
      .mockResolvedValueOnce({ html: "<p>Forrige</p>", warnings: [] })
      .mockRejectedValueOnce(new ApiProblem({ message: "Midlertidig feil", status: 503 }))
      .mockResolvedValueOnce({ html: "<p>Ny</p>", warnings: ["Et varsel"] });
    const view = render(<PreviewPane draft={original} language="NB" scenarioId={undefined} />);
    await load();
    const frame = screen.getByTitle("Forhåndsvisning av brev");
    expect(frame.getAttribute("sandbox")).toBe("");
    expect(frame.getAttribute("referrerpolicy")).toBe("no-referrer");
    view.rerender(<PreviewPane draft={original} language="NN" scenarioId="scenario" />);
    await load();
    expect(frame.getAttribute("srcdoc")).toBe("<p>Forrige</p>");
    expect(screen.getByText("Midlertidig feil")).toBeTruthy();
    expect(screen.getByText(/Oppdater for å prøve igjen/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Oppdater" }));
    await load();
    expect(frame.getAttribute("srcdoc")).toBe("<p>Ny</p>");
    expect(preview).toHaveBeenLastCalledWith(original, "NN", "scenario");
    expect(screen.getByText("Et varsel")).toBeTruthy();
  });
  it("renders code as text and reports clipboard failure instead of an unhandled rejection", async () => {
    vi.useFakeTimers();
    userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    const copy = vi
      .spyOn(navigator.clipboard, "writeText")
      .mockRejectedValueOnce(new Error("denied"))
      .mockResolvedValueOnce();
    vi.spyOn(workshopApi, "generate").mockResolvedValue({
      files: [{ path: "Mal.kt", content: "<script>not executable</script>" }],
      issues: [],
    });
    render(<CodePanel draft={draft()} />);
    await load();
    expect(screen.getByText("<script>not executable</script>")).toBeTruthy();
    expect(document.querySelector("script")).toBeNull();
    await act(async () => fireEvent.click(screen.getByRole("button", { name: "Kopier" })));
    expect(screen.getByRole("status").textContent).toContain("Last ned filen i stedet");
    await act(async () => fireEvent.click(screen.getByRole("button", { name: "Kopier" })));
    expect(copy).toHaveBeenLastCalledWith("<script>not executable</script>");
    expect(screen.getByRole("status").textContent).toContain("Kopierte Mal.kt");
  });
});
