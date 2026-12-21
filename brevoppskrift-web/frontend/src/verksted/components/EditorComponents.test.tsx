import { act, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { type ReactNode, useState } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { workshopApi } from "../api";
import { blockMoveTargets, collectTranslations, indexFields, newDraft, newField, relocateBlock } from "../draftOps";
import { type Block, type Draft, type Inline, type Language } from "../types";
import { BlockList } from "./BlockEditor";
import { type EditorContextValue, EditorProvider } from "./EditorContext";
import { ChoicesPanel, FieldsPanel } from "./FieldsPanel";
import { InlineSequenceEditor } from "./InlineEditor";
import { MetadataPanel } from "./MetadataPanel";
import { FieldSelect, PredicateEditor } from "./PredicateEditor";

const text = (value = "Hei"): Extract<Inline, { type: "TEXT" }> => ({
  type: "TEXT",
  text: { NB: value, NN: "Nynorsk", EN: "English" },
  fontType: "PLAIN",
});
const paragraph = (id: string, value = "Hei"): Block => ({ type: "PARAGRAPH", id, text: [text(value)] });
const draft = (): Draft => ({
  ...newDraft({ name: "Testbrev", type: "REDIGERBAR", targetModule: "PENSJON", languages: ["NB", "NN", "EN"] }),
  outline: [paragraph("p1")],
});

type Options = Partial<Pick<EditorContextValue, "canEdit" | "canEditStructure" | "aiEnabled">>;
type RenderEditor = (value: Draft, update: (next: Draft) => void) => ReactNode;

function Harness({
  initial,
  options,
  children,
  onChange,
  observe,
}: {
  initial: Draft;
  options: Options;
  children: RenderEditor;
  onChange: (value: Draft) => void;
  observe: (value: Draft) => void;
}) {
  const [value, setValue] = useState(initial);
  const [language, setLanguage] = useState<Language>("NB");
  const [showAllLanguages, setShowAllLanguages] = useState(false);
  observe(value);
  const update = (next: Draft) => {
    onChange(next);
    setValue(next);
  };
  return (
    <EditorProvider
      value={{
        draft: value,
        languages: value.metadata.languages,
        language,
        showAllLanguages,
        canEdit: true,
        canEditStructure: true,
        aiEnabled: false,
        ...options,
        fieldIndex: indexFields(value.fields),
        issues: [],
        blockChanges: new Map(),
        commentCounts: new Map(),
        onComment: vi.fn(),
        typing: vi.fn(),
        moveTargets: (id) => blockMoveTargets(value.outline, id),
        onRelocate: (id, target) =>
          update({
            ...value,
            outline: relocateBlock(value.outline, id, { ...target, index: Number.MAX_SAFE_INTEGER }) ?? value.outline,
          }),
      }}
    >
      {(["NB", "NN", "EN"] as const).map((lang) => (
        <button key={lang} onClick={() => setLanguage(lang)} type="button">
          {lang}
        </button>
      ))}
      <label>
        <input checked={showAllLanguages} onChange={(e) => setShowAllLanguages(e.target.checked)} type="checkbox" />
        Vis alle språk
      </label>
      {children(value, update)}
    </EditorProvider>
  );
}

function mount(children: RenderEditor, initial = draft(), options: Options = {}) {
  let current = initial;
  const onChange = vi.fn();
  render(
    <Harness
      initial={initial}
      observe={(value) => {
        current = value;
      }}
      onChange={onChange}
      options={options}
    >
      {children}
    </Harness>,
  );
  return { user: userEvent.setup(), current: () => current, onChange };
}

const blocks = (value: Draft, update: (next: Draft) => void) => (
  <BlockList
    blocks={value.outline}
    label="Brevinnhold"
    onChange={(outline) => update({ ...value, outline })}
    scope={[]}
  />
);

afterEach(() => vi.restoreAllMocks());

describe("editor components", () => {
  it("only offers plain heading content, including inside inline conditions", () => {
    const initial = draft();
    initial.outline = [
      {
        type: "HEADING",
        id: "h",
        level: 2,
        text: [
          text(),
          { type: "CONDITIONAL", predicate: { type: "IS_NOT_NULL", fieldId: "" }, ifTrue: [text()], ifFalse: [] },
        ],
      },
    ];
    mount(blocks, initial);
    expect(screen.queryAllByRole("button", { name: "+ Linjeskift" })).toHaveLength(0);
    expect(screen.queryAllByRole("button", { name: "+ Fritekst" })).toHaveLength(0);
    expect(screen.queryAllByRole("radio", { name: "Fet" })).toHaveLength(0);
    expect(screen.queryAllByRole("radio", { name: "Kursiv" })).toHaveLength(0);
    expect(screen.getAllByRole("button", { name: "+ Variabel" })).toHaveLength(3);
  });

  it.each(["AUTOBREV", "VEDLEGG"] as const)("never offers free text in %s", (type) => {
    const initial = draft();
    initial.metadata.type = type;
    mount(blocks, initial);
    expect(screen.queryByRole("button", { name: "+ Fritekst" })).toBeNull();
  });

  it("updates every editable language map atomically without changing baseline or attachment languages", async () => {
    const initial = draft();
    initial.title = { NB: "Tittel", NN: "", EN: "" };
    initial.choices = [{ id: "choice", name: "valg", prompt: { NB: "Spørsmål", NN: "", EN: "" } }];
    initial.outline = [
      {
        type: "TABLE",
        id: "t",
        header: [{ NB: "Kolonne", NN: "", EN: "" }],
        rows: [
          [
            [
              {
                type: "CONDITIONAL",
                predicate: { type: "IS_NOT_NULL", fieldId: "" },
                ifTrue: [
                  { type: "TEXT", text: { NB: "Tekst", NN: "", EN: "" }, fontType: "PLAIN" },
                  { type: "FREE_TEXT", prompt: { NB: "Veiledning", NN: "", EN: "" } },
                  { type: "FIELD", fieldId: "", formatter: "DEFAULT", fallback: { NB: "", NN: "", EN: "" } },
                ],
                ifFalse: [],
              },
            ],
          ],
        ],
      },
    ];
    initial.baseline = { kind: "APPROVED", draft: draft() };
    initial.attachments = [{ id: "a", revision: 1, draft: draft() }];
    const snapshot = structuredClone(initial);
    const view = mount((value, update) => <MetadataPanel draft={value} onChange={update} />, initial);
    await view.user.click(screen.getByRole("checkbox", { name: "Nynorsk (NN)" }));
    expect(view.current().metadata.languages).toEqual(["NB", "EN"]);
    for (const { t } of collectTranslations(view.current())) expect(Object.keys(t)).toEqual(["NB", "EN"]);
    await view.user.click(screen.getByRole("checkbox", { name: "Nynorsk (NN)" }));
    for (const { t } of collectTranslations(view.current())) expect(t.NN).toBe("");
    expect(view.current().baseline).toEqual(initial.baseline);
    expect(view.current().attachments).toEqual(initial.attachments);
    expect(initial).toEqual(snapshot);
  });

  it("protects fields and choices used only by scenarios or attachment bindings", async () => {
    const initial = draft();
    initial.fields = [
      { ...newField([]), id: "scenario", name: "scenario" },
      {
        ...newField([]),
        id: "bound",
        name: "bound",
        kind: "OBJECT",
        children: [{ ...newField([]), id: "child", name: "child" }],
      },
    ];
    initial.choices = [{ id: "choice", name: "valg", prompt: { NB: "Valg" } }];
    initial.scenarios = [{ id: "s", name: "Scenario", values: { scenario: null }, choices: { choice: false } }];
    initial.attachments = [{ id: "a", revision: 1, fieldId: "bound", draft: draft() }];
    const view = mount(
      (value, update) => (
        <>
          <FieldsPanel draft={value} onChange={update} />
          <ChoicesPanel draft={value} onChange={update} />
        </>
      ),
      initial,
    );
    for (const control of [
      ...screen.getAllByRole("button", { name: "Slett felt" }),
      screen.getByRole("button", { name: "Slett valg" }),
      ...screen.getAllByLabelText("Type"),
    ]) {
      expect((control as HTMLButtonElement).disabled).toBe(true);
    }
    await view.user.click(screen.getByRole("button", { name: "Slett valg" }));
    expect(view.onChange).not.toHaveBeenCalled();
  });

  it("uses a numeric comparison literal for month fields", async () => {
    const initial = draft();
    initial.fields = [{ ...newField([]), id: "month", name: "maaned", kind: "MONTH" }];
    initial.outline = [
      {
        type: "CONDITIONAL",
        id: "c",
        predicate: {
          type: "COMPARE",
          fieldId: "",
          operator: "EQUAL",
          value: { type: "TEXT", value: "" },
        },
        ifTrue: [],
        ifFalse: [],
      },
    ];
    const view = mount(blocks, initial);
    await view.user.selectOptions(screen.getByLabelText("Felt"), "month");
    expect(view.current().outline[0]).toMatchObject({ predicate: { value: { type: "NUMBER", value: 0 } } });
  });

  it("preserves translations when switching and editing individual languages", async () => {
    const view = mount(blocks);
    await view.user.type(screen.getByLabelText("Tekst"), " bokmål");
    await view.user.click(screen.getByRole("button", { name: "NN" }));
    await view.user.type(screen.getByLabelText("Tekst"), " endret");
    await view.user.click(screen.getByLabelText("Vis alle språk"));
    expect((screen.getByLabelText("Tekst (Bokmål)") as HTMLTextAreaElement).value).toBe("Hei bokmål");
    expect((screen.getByLabelText("Tekst (Nynorsk)") as HTMLTextAreaElement).value).toBe("Nynorsk endret");
    expect((screen.getByLabelText("Tekst (Engelsk)") as HTMLTextAreaElement).value).toBe("English");
    expect(screen.getByLabelText("Tekst (Nynorsk)").getAttribute("lang")).toBe("nn");
  });

  it("duplicates and moves blocks without changing original IDs or translations", async () => {
    const view = mount(blocks);
    await view.user.click(screen.getByRole("button", { name: "Kopier avsnitt" }));
    const original = view.current().outline[0];
    const copy = view.current().outline[1];
    expect(original.id).toBe("p1");
    expect(copy).toEqual({ ...original, id: expect.any(String) });
    expect(copy.id).not.toBe(original.id);
    await view.user.click(
      within(screen.getByRole("group", { name: "Avsnitt 2" })).getByRole("button", { name: "Flytt avsnitt opp" }),
    );
    expect(view.current().outline.map((block) => block.id)).toEqual([copy.id, "p1"]);
  });

  it("relocates a block into a condition with unchanged identity and translations", async () => {
    const initial = draft();
    initial.outline.push({
      type: "CONDITIONAL",
      id: "c1",
      predicate: { type: "IS_NOT_NULL", fieldId: "" },
      ifTrue: [],
      ifFalse: [],
    });
    const view = mount(blocks, initial);
    const select = screen.getByLabelText("Flytt avsnitt til");
    await view.user.selectOptions(select, within(select).getByRole("option", { name: /hvis sant/ }));
    expect(view.current().outline[0]).toMatchObject({ type: "CONDITIONAL", id: "c1", ifTrue: [initial.outline[0]] });
    expect(
      (within(screen.getByRole("group", { name: "Blokker hvis sant" })).getByLabelText("Tekst") as HTMLTextAreaElement)
        .value,
    ).toBe("Hei");
  });

  it("splits and merges paragraphs without losing translated content", async () => {
    const initial = draft();
    initial.outline = [{ type: "PARAGRAPH", id: "p1", text: [text("Første"), text("Andre")] }];
    const view = mount(blocks, initial);
    await view.user.click(screen.getByRole("button", { name: "Del avsnittet etter dette elementet" }));
    expect(view.current().outline).toHaveLength(2);
    expect(view.current().outline[0].id).toBe("p1");
    expect(view.current().outline[1].id).not.toBe("p1");
    await view.user.click(screen.getByRole("button", { name: "Slå sammen med neste" }));
    expect(view.current().outline).toEqual(initial.outline);
  });

  it("keeps table rows rectangular when adding and removing columns", async () => {
    const initial = draft();
    initial.outline = [{ type: "TABLE", id: "table", header: [{ NB: "Overskrift" }], rows: [[[text("Celle")]]] }];
    const view = mount(blocks, initial);
    await view.user.click(screen.getByRole("button", { name: "Legg til kolonne" }));
    await view.user.click(screen.getByRole("button", { name: "Legg til rad" }));
    const table = view.current().outline[0];
    expect(table).toMatchObject({ id: "table", header: [{ NB: "Overskrift" }, { NB: "", NN: "", EN: "" }] });
    if (table.type !== "TABLE") throw new Error("Expected table");
    expect(table.rows.map((row) => row.length)).toEqual([2, 2]);
    await view.user.click(screen.getByRole("button", { name: "Fjern kolonne 2" }));
    const reduced = view.current().outline[0];
    if (reduced.type !== "TABLE") throw new Error("Expected table");
    expect(reduced.rows.map((row) => row.length)).toEqual([1, 1]);
    expect(reduced.rows[0][0]).toEqual([text("Celle")]);
    expect(screen.queryByRole("button", { name: "Fjern kolonne 1" })).toBeNull();
  });
  it("keeps locked source subtrees immovable as well as undeletable and uncopyable", () => {
    const initial = draft();
    initial.outline.push({
      type: "CONDITIONAL",
      id: "c1",
      predicate: { type: "IS_NOT_NULL", fieldId: "" },
      ifTrue: [{ type: "LOCKED_SOURCE", id: "locked", bindingId: "source" }],
      ifFalse: [],
    });
    mount(blocks, initial);
    const wrapper = within(screen.getByRole("group", { name: "Vilkår 2" }));
    expect(wrapper.queryByRole("button", { name: "Slett vilkår" })).toBeNull();
    expect(wrapper.queryByRole("button", { name: "Kopier vilkår" })).toBeNull();
    expect(wrapper.queryByLabelText("Flytt vilkår til")).toBeNull();
    expect((wrapper.getByRole("button", { name: "Flytt vilkår opp" }) as HTMLButtonElement).disabled).toBe(true);
  });

  it("allows source text edits but locks metadata and choice definitions", () => {
    const initial = draft();
    initial.choices = [
      { id: "choice", name: "valg", prompt: { NB: "Et spørsmål", NN: "Eit spørsmål", EN: "A question" } },
    ];
    mount(
      (value, update) => (
        <>
          <MetadataPanel draft={value} onChange={update} />
          <ChoicesPanel draft={value} onChange={update} />
          {blocks(value, update)}
        </>
      ),
      initial,
      { canEditStructure: false },
    );
    expect((screen.getByLabelText("Tekst") as HTMLTextAreaElement).readOnly).toBe(false);
    expect((screen.getByLabelText("Navn") as HTMLInputElement).readOnly).toBe(true);
    expect((screen.getByLabelText("Spørsmål til saksbehandler") as HTMLInputElement).readOnly).toBe(true);
    expect(screen.queryByRole("button", { name: "+ Avsnitt" })).toBeNull();
  });

  it("makes reader text and style controls read-only and never requests AI", async () => {
    const ai = vi.spyOn(workshopApi, "aiKlarsprak");
    const view = mount(blocks, draft(), { canEdit: false, canEditStructure: false, aiEnabled: true });
    expect((screen.getByLabelText("Tekst") as HTMLTextAreaElement).readOnly).toBe(true);
    const italic = screen.getByRole("radio", { name: "Kursiv" });
    expect((italic as HTMLButtonElement).disabled).toBe(true);
    await view.user.click(italic);
    expect(view.onChange).not.toHaveBeenCalled();
    expect(screen.queryByRole("button", { name: "Foreslå klarspråk" })).toBeNull();
    expect(ai).not.toHaveBeenCalled();
  });

  it("does not delete a container or discard children that are referenced", async () => {
    const initial = draft();
    const child = { ...newField([]), id: "child", name: "barn" };
    initial.fields = [{ ...newField([]), id: "parent", name: "forelder", kind: "OBJECT", children: [child] }];
    initial.outline = [
      { type: "PARAGRAPH", id: "p1", text: [{ type: "FIELD", fieldId: child.id, formatter: "DEFAULT" }] },
    ];
    const view = mount((value, update) => <FieldsPanel draft={value} onChange={update} />, initial);
    expect(
      screen.getAllByRole("button", { name: "Slett felt" }).every((button) => (button as HTMLButtonElement).disabled),
    ).toBe(true);
    await view.user.selectOptions(screen.getAllByLabelText("Type")[0], "STRING");
    expect(view.current().fields[0].kind).toBe("OBJECT");
    expect(view.current().fields[0].children).toEqual([child]);
  });

  it("shows an existing out-of-scope field without silently selecting another field", () => {
    const initial = draft();
    initial.fields = [{ ...newField([]), id: "list", kind: "LIST", children: [{ ...newField([]), id: "child" }] }];
    mount(() => <FieldSelect label="Variabel" onChange={vi.fn()} scope={[]} value="child" />, initial);
    expect((screen.getByLabelText("Variabel") as HTMLSelectElement).value).toBe("child");
    expect(screen.getByText("Feltet er ikke tilgjengelig her")).toBeTruthy();
  });

  it("keeps at least one language selected even in an empty draft", () => {
    const initial = newDraft({ name: "Tomt", type: "AUTOBREV", targetModule: "PENSJON", languages: ["NB"] });
    mount((value, update) => <MetadataPanel draft={value} onChange={update} />, initial);
    expect((screen.getByRole("checkbox", { name: "Bokmål (NB)" }) as HTMLInputElement).disabled).toBe(true);
  });

  it("updates comparison literals to the selected field type within repeat scope", async () => {
    const initial = draft();
    initial.fields = [
      {
        ...newField([]),
        id: "list",
        name: "rader",
        kind: "LIST",
        children: [{ ...newField([]), id: "number", name: "belop", kind: "NUMBER" }],
      },
    ];
    initial.outline = [
      {
        type: "CONDITIONAL",
        id: "c1",
        predicate: { type: "COMPARE", fieldId: "", operator: "EQUAL", value: { type: "TEXT", value: "Før" } },
        ifTrue: [],
        ifFalse: [],
      },
    ];
    const view = mount((value, update) => {
      const block = value.outline[0];
      return block.type === "CONDITIONAL" ? (
        <PredicateEditor
          onChange={(predicate) => update({ ...value, outline: [{ ...block, predicate }] })}
          predicate={block.predicate}
          scope={["list"]}
        />
      ) : null;
    }, initial);
    await view.user.selectOptions(screen.getByLabelText("Felt"), "number");
    expect(view.current().outline[0]).toMatchObject({
      predicate: { fieldId: "number", value: { type: "NUMBER", value: 0 } },
    });
  });
});

describe("AI proposals in the inline editor", () => {
  const inlineEditor = (value: Draft, update: (next: Draft) => void) => {
    const block = value.outline[0];
    return block.type === "PARAGRAPH" ? (
      <InlineSequenceEditor
        inlines={block.text}
        label="Tekstinnhold"
        onChange={(next) => update({ ...value, outline: [{ ...block, text: next }] })}
        scope={[]}
      />
    ) : null;
  };

  it("only sends on demand, applies once on acceptance and preserves other languages", async () => {
    const ai = vi.spyOn(workshopApi, "aiNynorsk").mockResolvedValue({ text: "Nytt forslag" });
    const view = mount(inlineEditor, draft(), { aiEnabled: true });
    expect(ai).not.toHaveBeenCalled();
    await view.user.click(screen.getByRole("button", { name: "Foreslå nynorsk" }));
    expect(ai).toHaveBeenCalledExactlyOnceWith("Hei", "NB");
    await screen.findByRole("button", { name: "Godta forslag" });
    expect(view.onChange).not.toHaveBeenCalled();
    await view.user.click(screen.getByRole("button", { name: "Godta forslag" }));
    expect(view.onChange).toHaveBeenCalledTimes(1);
    expect(view.current().outline[0]).toMatchObject({
      text: [{ text: { NB: "Hei", NN: "Nytt forslag", EN: "English" } }],
    });
  });

  it("discards a late proposal after switching language away and back", async () => {
    const pending = Promise.withResolvers<{ text: string }>();
    vi.spyOn(workshopApi, "aiKlarsprak").mockReturnValue(pending.promise);
    const view = mount(inlineEditor, draft(), { aiEnabled: true });
    await view.user.click(screen.getByRole("button", { name: "Foreslå klarspråk" }));
    await view.user.click(screen.getByRole("button", { name: "NN" }));
    await view.user.click(screen.getByRole("button", { name: "NB" }));
    await act(async () => pending.resolve({ text: "Gammelt forslag" }));
    expect(screen.queryByRole("button", { name: "Godta forslag" })).toBeNull();
    expect(view.onChange).not.toHaveBeenCalled();
  });

  it("does not transfer a pending proposal to an identical sibling after deletion", async () => {
    const pending = Promise.withResolvers<{ text: string }>();
    vi.spyOn(workshopApi, "aiKlarsprak").mockReturnValue(pending.promise);
    const initial = draft();
    initial.outline = [{ type: "PARAGRAPH", id: "p1", text: [text(), text()] }];
    const view = mount(inlineEditor, initial, { aiEnabled: true });
    await view.user.click(screen.getAllByRole("button", { name: "Foreslå klarspråk" })[0]);
    await view.user.click(screen.getAllByRole("button", { name: "Slett tekst" })[0]);
    await act(async () => pending.resolve({ text: "Til feil element" }));
    expect(screen.queryByRole("button", { name: "Godta forslag" })).toBeNull();
    expect(view.current().outline[0]).toMatchObject({ text: [text()] });
  });

  it("rejects malformed proposals and allows retry without changing content", async () => {
    vi.spyOn(workshopApi, "aiKlarsprak")
      .mockResolvedValueOnce({ text: " " })
      .mockRejectedValueOnce(new Error("synthetic"));
    const view = mount(inlineEditor, draft(), { aiEnabled: true });
    await view.user.click(screen.getByRole("button", { name: "Foreslå klarspråk" }));
    expect(await screen.findByRole("status")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Godta forslag" })).toBeNull();
    await view.user.click(screen.getByRole("button", { name: "Foreslå klarspråk" }));
    expect((await screen.findByRole("status")).textContent).toContain("KI-forslag feilet");
    expect(view.onChange).not.toHaveBeenCalled();
  });

  it("ignores an older response after editing and requesting a replacement", async () => {
    const first = Promise.withResolvers<{ text: string }>();
    const second = Promise.withResolvers<{ text: string }>();
    vi.spyOn(workshopApi, "aiKlarsprak").mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise);
    const view = mount(inlineEditor, draft(), { aiEnabled: true });
    await view.user.click(screen.getByRole("button", { name: "Foreslå klarspråk" }));
    await view.user.type(screen.getByLabelText("Tekst"), " endret");
    await view.user.click(screen.getByRole("button", { name: "Foreslå klarspråk" }));
    await act(async () => second.resolve({ text: "Riktig forslag" }));
    expect(await screen.findByText("Riktig forslag", { exact: false })).toBeTruthy();
    await act(async () => first.resolve({ text: "Gammelt forslag" }));
    expect(screen.queryByText("Gammelt forslag", { exact: false })).toBeNull();
    await view.user.click(screen.getByRole("button", { name: "Godta forslag" }));
    expect(view.current().outline[0]).toMatchObject({ text: [{ text: { NB: "Riktig forslag", NN: "Nynorsk" } }] });
  });

  it.each(["pending", "ready"] as const)(
    "discards a %s proposal when its target language is removed",
    async (status) => {
      const pending = Promise.withResolvers<{ text: string }>();
      vi.spyOn(workshopApi, "aiNynorsk").mockReturnValue(pending.promise);
      const initial = draft();
      initial.metadata.languages = ["NB", "NN"];
      initial.outline = [{ type: "PARAGRAPH", id: "p1", text: [{ ...text(), text: { NB: "Hei", NN: "" } }] }];
      const view = mount(
        (value, update) => (
          <>
            <MetadataPanel draft={value} onChange={update} />
            {inlineEditor(value, update)}
          </>
        ),
        initial,
        { aiEnabled: true },
      );
      await view.user.click(screen.getByRole("button", { name: "Foreslå nynorsk" }));
      if (status === "ready") {
        await act(async () => pending.resolve({ text: "Nytt forslag" }));
        await screen.findByRole("button", { name: "Godta forslag" });
      }
      await view.user.click(screen.getByLabelText("Nynorsk (NN)"));
      await act(async () => pending.resolve({ text: "Nytt forslag" }));
      expect(view.current().metadata.languages).toEqual(["NB"]);
      expect(screen.queryByRole("button", { name: "Godta forslag" })).toBeNull();
      expect(view.current().outline).toEqual([
        { type: "PARAGRAPH", id: "p1", text: [{ ...text(), text: { NB: "Hei" } }] },
      ]);
    },
  );
});
