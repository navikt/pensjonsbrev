import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { draft } from "~test/fixtures/workshop";

import { indexFields, newField } from "../draftOps";
import { type Draft } from "../types";
import { EditorProvider } from "./EditorContext";
import { ReviewPanel } from "./ReviewPanel";
import { ScenariosPanel } from "./ScenariosPanel";

function Harness({
  initial,
  review = false,
  canEdit = true,
  observe,
}: {
  initial: Draft;
  review?: boolean;
  canEdit?: boolean;
  observe?: (value: Draft) => void;
}) {
  const [value, update] = useState(initial);
  const [selected, onSelect] = useState<string | undefined>(initial.scenarios[0]?.id);
  observe?.(value);
  return (
    <EditorProvider
      value={{
        draft: value,
        language: "NB",
        languages: value.metadata.languages,
        showAllLanguages: false,
        canEdit,
        canEditStructure: canEdit,
        aiEnabled: false,
        fieldIndex: indexFields(value.fields),
        issues: [],
        blockChanges: new Map(),
        commentCounts: new Map(),
        onComment: vi.fn(),
        typing: vi.fn(),
        moveTargets: () => [],
        onRelocate: vi.fn(),
      }}
    >
      <button onClick={() => update(initial)} type="button">
        Tilbakestill
      </button>
      {review ? (
        <ReviewPanel
          approving={false}
          canApproveBaseline={false}
          diff={undefined}
          draft={value}
          draftAnchor={{ type: "BLOCK", blockId: "removed" }}
          onApprove={vi.fn()}
          onChange={update}
          onClearAnchor={vi.fn()}
          scenarioId={selected}
        />
      ) : (
        <ScenariosPanel draft={value} onChange={update} onSelect={onSelect} selectedId={selected} />
      )}
    </EditorProvider>
  );
}
afterEach(cleanup);

describe("review and synthetic scenarios", () => {
  it.each(["STRING", "OBJECT", "LIST"] as const)(
    "clears nullable %s values to explicit null and can set them again",
    async (kind) => {
      const user = userEvent.setup();
      let current = draft({
        fields: [{ ...newField([]), id: "f", name: "Testfelt", kind, nullable: true }],
        scenarios: [
          {
            id: "s",
            name: "Scenario",
            values: { f: kind === "LIST" ? [] : kind === "OBJECT" ? {} : "Test" },
            choices: {},
          },
        ],
      });
      render(
        <Harness
          initial={current}
          observe={(value) => {
            current = value;
          }}
        />,
      );
      await user.click(screen.getByRole("button", { name: "Fjern verdi for Testfelt" }));
      expect(current.scenarios[0].values.f).toBeNull();
      expect(screen.queryByLabelText("Testfelt")).toBeNull();
      await user.click(screen.getByRole("button", { name: "Sett verdi for Testfelt" }));
      expect(current.scenarios[0].values.f).toEqual(kind === "LIST" ? [] : kind === "OBJECT" ? {} : "");
    },
  );

  it("initializes choices to false and stores month values as numbers from 1 through 12", async () => {
    const user = userEvent.setup();
    let current = draft({
      fields: [{ ...newField([]), id: "month", name: "Måned", kind: "MONTH" }],
      choices: [{ id: "choice", name: "valg", prompt: { NB: "Valg" } }],
    });
    render(
      <Harness
        initial={current}
        observe={(value) => {
          current = value;
        }}
      />,
    );
    await user.click(screen.getByRole("button", { name: "Nytt scenario" }));
    expect(current.scenarios[0].choices).toEqual({ choice: false });
    expect(current.scenarios[0].values.month).toBe(1);
    await user.selectOptions(screen.getByLabelText("Måned"), "12");
    expect(current.scenarios[0].values.month).toBe(12);
  });

  it.each([false, true])("protects scenarios referenced by comments, resolved=%s", async (resolved) => {
    const user = userEvent.setup();
    const initial = draft({
      scenarios: [{ id: "s", name: "Scenario", values: {}, choices: {} }],
      comments: [
        {
          id: "c",
          text: "Kommentar",
          scenarioId: "s",
          anchor: { type: "DOCUMENT" },
          replies: [],
          states: [{ id: "state", resolved }],
        },
      ],
    });
    let current = initial;
    render(
      <Harness
        initial={initial}
        observe={(value) => {
          current = value;
        }}
      />,
    );
    const remove = screen.getByRole("button", { name: "Slett scenario" });
    expect((remove as HTMLButtonElement).disabled).toBe(true);
    expect(screen.getByText(/kan ikke slettes.*kommentar/)).toBeTruthy();
    await user.click(remove);
    expect(current.scenarios).toEqual(initial.scenarios);
  });

  const initial = () =>
    draft({
      fields: [{ ...newField([]), id: "object", name: "Objektdata", kind: "OBJECT" }],
      scenarios: [
        { id: "a", name: "A", values: { object: { verdi: "A" }, unknown: { keep: true } }, choices: {} },
        { id: "b", name: "B", values: { object: { verdi: "B" } }, choices: {} },
      ],
    });
  it("shows the selected scenario JSON instead of reusing another scenario's local buffer", async () => {
    const user = userEvent.setup();
    render(<Harness initial={initial()} />);
    await user.selectOptions(screen.getByLabelText("Scenario"), "b");
    expect(JSON.parse((screen.getByLabelText("Objektdata") as HTMLTextAreaElement).value)).toEqual({ verdi: "B" });
  });
  it("preserves invalid input for correction, unknown values and external undo", async () => {
    const user = userEvent.setup();
    let current = initial();
    render(
      <Harness
        initial={current}
        observe={(value) => {
          current = value;
        }}
      />,
    );
    const input = screen.getByLabelText("Objektdata");
    await user.clear(input);
    await user.paste("{");
    expect(screen.getByText("Ugyldig JSON")).toBeTruthy();
    expect(current.scenarios[0].values.object).toEqual({ verdi: "A" });
    await user.clear(input);
    await user.paste('{"verdi":"Ny"}');
    expect(current.scenarios[0].values.unknown).toEqual({ keep: true });
    await user.click(screen.getByRole("button", { name: "Tilbakestill" }));
    expect(JSON.parse((input as HTMLTextAreaElement).value)).toEqual({ verdi: "A" });
  });
  it("adds anchored comments, replies and state history without client stamps", async () => {
    const user = userEvent.setup();
    let current = draft();
    render(
      <Harness
        initial={current}
        observe={(value) => {
          current = value;
        }}
        review
      />,
    );
    await user.type(screen.getByLabelText("Kommentar"), "Kontroller teksten");
    await user.click(screen.getByRole("button", { name: "Legg til kommentar" }));
    expect(current.comments[0]).toMatchObject({
      anchor: { blockId: "removed", language: "NB" },
      text: "Kontroller teksten",
    });
    expect(current.comments[0].author).toBeUndefined();
    expect(screen.getByText(/Foreldreløs/)).toBeTruthy();
    await user.type(screen.getByLabelText("Svar"), "Gjennomgått");
    await user.click(screen.getByRole("button", { name: "Send svar" }));
    await user.click(screen.getByRole("button", { name: "Marker som løst" }));
    await user.selectOptions(screen.getByLabelText("Vis"), "all");
    await user.click(screen.getByRole("button", { name: "Gjenåpne" }));
    expect(current.comments[0].states.map((state) => state.resolved)).toEqual([true, false]);
    expect(current.comments[0].replies).toMatchObject([{ text: "Gjennomgått" }]);
  });
  it("lets readers select scenarios and read review but not alter either", async () => {
    const view = render(<Harness canEdit={false} initial={initial()} />);
    expect((screen.getByLabelText("Objektdata") as HTMLTextAreaElement).readOnly).toBe(true);
    expect(screen.queryByRole("button", { name: "Nytt scenario" })).toBeNull();
    view.rerender(<Harness canEdit={false} initial={initial()} review />);
    expect(screen.queryByLabelText("Kommentar")).toBeNull();
    expect(screen.queryByRole("button", { name: "Godkjenn versjon som ny grunnlinje" })).toBeNull();
  });
});
