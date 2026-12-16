import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { type ComponentProps } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { record } from "~test/fixtures/workshop";

import { ApiProblem, workshopApi, workshopKeys } from "../api";
import { type DraftRecord } from "../types";
import { DeliveryPanel } from "./DeliveryPanel";

function mount(overrides: Partial<ComponentProps<typeof DeliveryPanel>> = {}) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  const props: ComponentProps<typeof DeliveryPanel> = {
    draftId: record().id,
    revision: 1,
    status: "READY",
    dirty: false,
    canEdit: true,
    blocking: false,
    integrations: {
      formatVersion: 1,
      validation: true,
      persistence: true,
      generation: true,
      ai: false,
      slack: false,
      pullRequests: false,
    },
    onRecord: vi.fn(),
    onArchived: vi.fn(),
    ...overrides,
  };
  const element = (next: typeof props) => (
    <QueryClientProvider client={client}>
      <DeliveryPanel {...next} />
    </QueryClientProvider>
  );
  const view = render(element(props));
  return {
    client,
    props,
    user: userEvent.setup(),
    rerender: (patch: Partial<typeof props>) => view.rerender(element({ ...props, ...patch })),
  };
}
afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe("saved-revision delivery", () => {
  it("refreshes the original PR job after edits made while creation is pending", async () => {
    const job = { id: "job", status: "SUCCEEDED" as const, prUrl: "https://github.com/navikt/pensjonsbrev/pull/1" };
    const get = vi.spyOn(workshopApi, "pullRequest").mockResolvedValueOnce(null).mockResolvedValue(job);
    const pending = Promise.withResolvers<Awaited<ReturnType<typeof workshopApi.createPullRequest>>>();
    vi.spyOn(workshopApi, "createPullRequest").mockReturnValue(pending.promise);
    const view = mount({ integrations: { formatVersion: 1, pullRequests: true } });
    await waitFor(() => expect(view.client.getQueryData(workshopKeys.pullRequest(view.props.draftId))).toBeNull());
    await view.user.click(screen.getByRole("button", { name: "Opprett utkast til pull request" }));
    view.rerender({ dirty: true });
    await act(async () => pending.resolve({ id: "job", status: "PENDING" }));
    expect((await screen.findByRole("link", { name: "Åpne pull request" })).getAttribute("href")).toBe(job.prUrl);
    expect(get).toHaveBeenCalledTimes(2);
    expect(view.props.onRecord).not.toHaveBeenCalled();
  });

  it("locks archive confirmation when local edits appear after opening it", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const archive = vi.spyOn(workshopApi, "archive").mockResolvedValue();
    const view = mount();
    await view.user.click(screen.getByRole("button", { name: "Arkiver utkastet" }));
    view.rerender({ dirty: true });
    expect((screen.getByRole("button", { name: "Bekreft arkivering" }) as HTMLButtonElement).disabled).toBe(true);
    await view.user.click(screen.getByRole("button", { name: "Bekreft arkivering" }));
    expect(archive).not.toHaveBeenCalled();
  });
  it("does not adopt a late status record over edits made during the request", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const pending = Promise.withResolvers<DraftRecord>();
    vi.spyOn(workshopApi, "setStatus").mockReturnValue(pending.promise);
    const view = mount();
    await view.user.click(screen.getByRole("button", { name: "Sett tilbake til under arbeid" }));
    view.rerender({ dirty: true });
    await act(async () => pending.resolve(record(undefined, 2)));
    await waitFor(() => expect(view.props.onRecord).not.toHaveBeenCalled());
  });
  it("does not navigate away on late archive success after draft switching", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const pending = Promise.withResolvers<void>();
    vi.spyOn(workshopApi, "archive").mockReturnValue(pending.promise);
    const view = mount();
    await view.user.click(screen.getByRole("button", { name: "Arkiver utkastet" }));
    await view.user.click(screen.getByRole("button", { name: "Bekreft arkivering" }));
    view.rerender({ draftId: "other" });
    await act(async () => pending.resolve());
    expect(view.props.onArchived).not.toHaveBeenCalled();
  });
  it("requires literal capability true and does not show write actions to readers", () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const view = mount();
    expect(
      (screen.getByRole("button", { name: "Opprett utkast til pull request" }) as HTMLButtonElement).disabled,
    ).toBe(true);
    view.rerender({ canEdit: false });
    expect(screen.queryByRole("button", { name: "Arkiver utkastet" })).toBeNull();
    expect(screen.queryByRole("button", { name: "Opprett utkast til pull request" })).toBeNull();
  });
  it("preserves 401 recovery with login in a new tab instead of navigating the editor", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    vi.spyOn(workshopApi, "setStatus").mockRejectedValue(new ApiProblem({ message: "Logg inn", status: 401 }));
    const view = mount();
    await view.user.click(screen.getByRole("button", { name: "Sett tilbake til under arbeid" }));
    const login = await screen.findByRole("link", { name: /Logg inn på nytt/ });
    expect(login.getAttribute("target")).toBe("_blank");
    expect(login.getAttribute("rel")).toContain("noopener");
    expect(view.props.onRecord).not.toHaveBeenCalled();
  });
  it("uses the saved revision and blocks concurrent delivery actions", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const pending = Promise.withResolvers<DraftRecord>();
    const status = vi.spyOn(workshopApi, "setStatus").mockReturnValue(pending.promise);
    const view = mount({ revision: 7 });
    await view.user.click(screen.getByRole("button", { name: "Sett tilbake til under arbeid" }));
    expect(status).toHaveBeenCalledExactlyOnceWith(view.props.draftId, 7, "WORK");
    expect((screen.getByRole("button", { name: "Arkiver utkastet" }) as HTMLButtonElement).disabled).toBe(true);
    await act(async () => pending.resolve(record(undefined, 8)));
    expect(view.props.onRecord).toHaveBeenCalledExactlyOnceWith(record(undefined, 8));
  });
  it("does not cache a late PR result against a different draft", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const pending = Promise.withResolvers<Awaited<ReturnType<typeof workshopApi.createPullRequest>>>();
    vi.spyOn(workshopApi, "createPullRequest").mockReturnValue(pending.promise);
    const view = mount({ integrations: { formatVersion: 1, pullRequests: true } });
    await view.user.click(screen.getByRole("button", { name: "Opprett utkast til pull request" }));
    view.rerender({ draftId: "other" });
    await act(async () => pending.resolve({ id: "job", status: "PENDING" }));
    expect(view.client.getQueryData(workshopKeys.pullRequest("other"))).toBeNull();
  });
});
