import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { type ComponentProps } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { record } from "~test/fixtures/workshop";

import { ApiProblem, workshopApi, workshopKeys } from "../api";
import { type ArchiveReason, type DraftStatus } from "../types";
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
    writing: false,
    onSetStatus: vi.fn<(next: DraftStatus) => Promise<boolean>>().mockResolvedValue(true),
    onArchive: vi.fn<(reason: ArchiveReason) => Promise<boolean>>().mockResolvedValue(true),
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
  });

  it("locks archive confirmation when local edits appear after opening it", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const view = mount();
    await view.user.click(screen.getByRole("button", { name: "Arkiver utkastet" }));
    view.rerender({ dirty: true });
    expect((screen.getByRole("button", { name: "Bekreft arkivering" }) as HTMLButtonElement).disabled).toBe(true);
    await view.user.click(screen.getByRole("button", { name: "Bekreft arkivering" }));
    expect(view.props.onArchive).not.toHaveBeenCalled();
  });
  it("navigates after archiving the current draft", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const view = mount();
    await view.user.click(screen.getByRole("button", { name: "Arkiver utkastet" }));
    await view.user.click(screen.getByRole("button", { name: "Bekreft arkivering" }));
    expect(view.props.onArchive).toHaveBeenCalledExactlyOnceWith("DONE");
    await waitFor(() => expect(view.props.onArchived).toHaveBeenCalledOnce());
  });
  it("does not navigate when the session did not apply the archive", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const view = mount({ onArchive: vi.fn().mockResolvedValue(false) });
    await view.user.click(screen.getByRole("button", { name: "Arkiver utkastet" }));
    await view.user.click(screen.getByRole("button", { name: "Bekreft arkivering" }));
    await waitFor(() => expect(view.props.onArchive).toHaveBeenCalled());
    expect(view.props.onArchived).not.toHaveBeenCalled();
  });
  it("does not navigate away on late archive success after draft switching", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const pending = Promise.withResolvers<boolean>();
    const view = mount({ onArchive: vi.fn().mockReturnValue(pending.promise) });
    await view.user.click(screen.getByRole("button", { name: "Arkiver utkastet" }));
    await view.user.click(screen.getByRole("button", { name: "Bekreft arkivering" }));
    view.rerender({ draftId: "other" });
    await act(async () => pending.resolve(true));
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
    const view = mount({
      onSetStatus: vi.fn().mockRejectedValue(new ApiProblem({ message: "Logg inn", status: 401 })),
    });
    await view.user.click(screen.getByRole("button", { name: "Sett tilbake til under arbeid" }));
    const login = await screen.findByRole("link", { name: /Logg inn på nytt/ });
    expect(login.getAttribute("target")).toBe("_blank");
    expect(login.getAttribute("rel")).toContain("noopener");
  });
  it("delegates status to the session and blocks concurrent delivery actions", async () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    const pending = Promise.withResolvers<boolean>();
    const view = mount({ onSetStatus: vi.fn().mockReturnValue(pending.promise) });
    await view.user.click(screen.getByRole("button", { name: "Sett tilbake til under arbeid" }));
    expect(view.props.onSetStatus).toHaveBeenCalledExactlyOnceWith("WORK");
    expect((screen.getByRole("button", { name: "Arkiver utkastet" }) as HTMLButtonElement).disabled).toBe(true);
    await act(async () => pending.resolve(true));
    await waitFor(() =>
      expect((screen.getByRole("button", { name: "Arkiver utkastet" }) as HTMLButtonElement).disabled).toBe(false),
    );
  });
  it("blocks delivery actions while another session write is pending", () => {
    vi.spyOn(workshopApi, "pullRequest").mockResolvedValue(null);
    mount({ writing: true });
    expect((screen.getByRole("button", { name: "Sett tilbake til under arbeid" }) as HTMLButtonElement).disabled).toBe(
      true,
    );
    expect((screen.getByRole("button", { name: "Arkiver utkastet" }) as HTMLButtonElement).disabled).toBe(true);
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
