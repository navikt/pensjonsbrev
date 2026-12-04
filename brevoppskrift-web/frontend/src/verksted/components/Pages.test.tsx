import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { createMemoryHistory, createRouter, RouterProvider } from "@tanstack/react-router";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";

import { routeTree } from "~/routeTree.gen";
import { record } from "~test/fixtures/workshop";

import { workshopApi } from "../api";
import { normalizeDraft } from "../normalize";
import { type DraftRecord } from "../types";
import { validateDraft } from "../validate";

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

async function mount(canEdit = true) {
  vi.spyOn(workshopApi, "me").mockResolvedValue({ navIdent: "Z1", name: "Test", canEdit });
  vi.spyOn(workshopApi, "catalog").mockResolvedValue([]);
  vi.spyOn(workshopApi, "integrations").mockResolvedValue({
    formatVersion: 1,
    validation: true,
    persistence: true,
    generation: true,
    ai: false,
    slack: false,
    pullRequests: false,
  });
  vi.spyOn(workshopApi, "preview").mockResolvedValue({ html: "<p>Forhåndsvisning</p>", warnings: [] });
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  const router = createRouter({
    routeTree,
    context: { queryClient },
    history: createMemoryHistory({ initialEntries: ["/opprett"] }),
  });
  await router.load();
  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );
  return userEvent.setup();
}

it("creates, explicitly saves and reopens a draft through the registered routes", async () => {
  let saved: DraftRecord | undefined;
  vi.spyOn(workshopApi, "drafts").mockImplementation(async () =>
    saved
      ? [
          {
            id: saved.id,
            metadata: saved.draft.metadata,
            revision: saved.revision,
            status: saved.status,
            updatedAt: saved.updatedAt,
            updatedBy: saved.updatedBy,
          },
        ]
      : [],
  );
  const create = vi.spyOn(workshopApi, "create").mockImplementation(async (request) => {
    if (!request.draft) throw new Error("Expected a new draft");
    expect(validateDraft(normalizeDraft(request.draft)).filter((issue) => issue.severity === "error")).toEqual([]);
    expect(request.draft.title).toEqual({ NB: "Tittel", NN: "Tittel nynorsk", EN: "Title" });
    saved = record(normalizeDraft(request.draft));
    return saved;
  });
  vi.spyOn(workshopApi, "draft").mockImplementation(async () => {
    if (!saved) throw new Error("No saved draft");
    return saved;
  });
  const save = vi.spyOn(workshopApi, "save").mockImplementation(async (_id, revision, draft) => {
    saved = record(draft, revision + 1);
    return saved;
  });
  const user = await mount();
  await user.type(await screen.findByLabelText("Navn på malen"), "Rutetest");
  expect((screen.getByRole("button", { name: "Opprett" }) as HTMLButtonElement).disabled).toBe(true);
  await user.type(screen.getByLabelText("Tittel (Bokmål)"), "Tittel");
  await user.type(screen.getByLabelText("Tittel (Nynorsk)"), "Tittel nynorsk");
  await user.type(screen.getByLabelText("Tittel (Engelsk)"), "Title");
  await user.click(screen.getByRole("button", { name: "Opprett" }));
  const title = await screen.findByLabelText("Tittel");
  await user.clear(title);
  await user.type(title, "Lagret tittel");
  expect(create).toHaveBeenCalledOnce();
  expect(save).not.toHaveBeenCalled();
  await user.click(screen.getByRole("button", { name: "Lagre" }));
  await screen.findByText("Lagret (rev. 2)");
  await user.click(screen.getByRole("button", { name: "Arbeidsutkast" }));
  await user.click(await screen.findByRole("link", { name: "Rutetest" }));
  await waitFor(() => expect((screen.getByLabelText("Tittel") as HTMLInputElement).value).toBe("Lagret tittel"));
  expect(save).toHaveBeenCalledOnce();
}, 15000);

it("requires a nonblank title for every selected language and retains titles when toggling languages", async () => {
  vi.spyOn(workshopApi, "drafts").mockResolvedValue([]);
  const create = vi.spyOn(workshopApi, "create");
  const user = await mount();
  await user.type(await screen.findByLabelText("Navn på malen"), "Testbrev");
  const submit = screen.getByRole("button", { name: "Opprett" }) as HTMLButtonElement;
  expect(submit.disabled).toBe(true);
  await user.type(screen.getByLabelText("Tittel (Bokmål)"), "Bokmål");
  await user.click(screen.getByRole("checkbox", { name: "Nynorsk" }));
  await user.click(screen.getByRole("checkbox", { name: "Engelsk" }));
  expect(submit.disabled).toBe(false);
  await user.click(screen.getByRole("checkbox", { name: "Nynorsk" }));
  expect(submit.disabled).toBe(true);
  await user.type(screen.getByLabelText("Tittel (Nynorsk)"), " ");
  expect(submit.disabled).toBe(true);
  expect((screen.getByLabelText("Tittel (Bokmål)") as HTMLInputElement).value).toBe("Bokmål");
  expect(create).not.toHaveBeenCalled();
});

it("allows readers into the workshop but not the creation form", async () => {
  vi.spyOn(workshopApi, "drafts").mockResolvedValue([]);
  const create = vi.spyOn(workshopApi, "create");
  await mount(false);
  expect(await screen.findByText(/Du har kun lesetilgang og kan ikke opprette/)).toBeTruthy();
  expect(screen.queryByLabelText("Navn på malen")).toBeNull();
  expect(create).not.toHaveBeenCalled();
});
