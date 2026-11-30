import fs from "node:fs";

import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, type TestInfo, test } from "@playwright/test";

import { type UnifiedLetterDiff } from "~/Brevredigering/LetterEditor/diff/diffModel";
import { type BrevResponse } from "~/types/brev";
import { type AnyBlock, ElementTags, ListType } from "~/types/brevbakerTypes";
import { setupSakStubs } from "~test/e2e/support/helpers";
import {
  cell,
  item,
  itemList,
  literal,
  paragraph,
  row,
  table,
  title1,
  variable,
} from "~test/support/letterEditorTestUtils";

const dialogName = "Vil du tilbakestille brevmalen?";
const editorFixture: BrevResponse = JSON.parse(
  fs.readFileSync(new URL("../fixtures/brevResponse.json", import.meta.url), "utf-8"),
);

async function openEditor(page: Page, blocks?: AnyBlock[]) {
  const response = structuredClone(editorFixture);
  if (blocks) {
    response.redigertBrev.blocks = blocks;
  }
  await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
    route.fulfill({ json: response }),
  );
  await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=*", (route) => {
    response.redigertBrev = route.request().postDataJSON();
    return route.fulfill({ json: response });
  });

  await page.goto("/saksnummer/123456/brev/1");
  await expect(page.locator(".editor .letter-title")).toBeVisible();
  await expect(page.getByLabel("Land", { exact: true })).toBeVisible();
  await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Tilbakestill mal", exact: true })).toBeEnabled();
}

function listBlocks(listType: ListType): AnyBlock[] {
  return [paragraph([itemList({ listType, items: [item(literal("Punkt 1")), item(literal("Punkt 2"))] })])];
}

function tableBlocks(): AnyBlock[] {
  return [
    paragraph([
      table(
        [cell(literal("Opplysning")), cell(literal("Verdi"))],
        [row(cell(literal("Land")), cell(literal("Spania"))), row(cell(literal("Svartid")), cell(literal("10 uker")))],
      ),
    ]),
  ];
}

async function expectSelectionInLiteral(locator: ReturnType<Page["locator"]>) {
  await expect
    .poll(() =>
      locator.evaluate((element) => {
        const host = element.closest<HTMLElement>('[contenteditable="true"]');
        const selection = globalThis.getSelection();
        return (
          document.activeElement === host &&
          !!selection &&
          selection.rangeCount > 0 &&
          element.contains(selection.anchorNode)
        );
      }),
    )
    .toBe(true);
}

async function openTableEditor(page: Page) {
  await openEditor(page, tableBlocks());
  const letterTable = page.getByTestId("letter-table");
  await expect(letterTable).toBeVisible();
  await expect(letterTable.getByRole("columnheader")).toHaveText(["Opplysning", "Verdi"]);
  await expect(letterTable.locator("tbody tr")).toHaveCount(2);
  await expect(letterTable.getByRole("cell")).toHaveText(["Land", "Spania", "Svartid", "10 uker"]);
  await expect(page.getByTestId("table-cell-0-0").locator("[data-literal]")).toBeEditable();
}

async function expectNoAxeViolations(page: Page, testInfo: TestInfo) {
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all(document.getAnimations().map((animation) => animation.finished.catch(() => {})));
  });

  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();

  await testInfo.attach("axe-results", {
    body: JSON.stringify(results, null, 2),
    contentType: "application/json",
  });

  const details = results.violations
    .map((violation) =>
      [
        `${violation.id} (${violation.impact ?? "unknown impact"}) - ${violation.help}`,
        violation.description,
        `Tags: ${violation.tags.join(", ")}`,
        `Help: ${violation.helpUrl}`,
        ...violation.nodes.map((node) =>
          [
            `Target: ${JSON.stringify(node.target)}`,
            `HTML: ${node.html}`,
            node.failureSummary ?? "No failure summary available",
          ].join("\n"),
        ),
      ].join("\n"),
    )
    .join("\n\n");

  await testInfo.attach("accessibility-details", {
    body: details || "No WCAG 2.1 A/AA violations found.",
    contentType: "text/plain",
  });

  const affectedElements = results.violations.reduce((total, violation) => total + violation.nodes.length, 0);
  const summary = [
    `WCAG 2.1 A/AA: ${results.violations.length} violated rules, ${affectedElements} affected elements`,
    ...results.violations.map((violation) => {
      const criteria = violation.tags
        .filter((tag) => /^wcag\d{3,}$/.test(tag))
        .map((tag) => tag.replace(/^wcag(\d)(\d)(\d+)$/, "WCAG $1.$2.$3"))
        .join(", ");

      return [
        `[${violation.impact ?? "unknown"}] ${violation.id} (${criteria})`,
        `${violation.help} - ${violation.nodes.length} affected elements`,
      ].join("\n");
    }),
    "See accessibility-details and axe-results attachments for full details.",
  ].join("\n\n");

  expect(results.violations.length, summary).toBe(0);
}

test.describe("Letter editor accessibility", () => {
  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);
    await page.route("**/bff/skribenten-backend/brevmal/*/modelSpecification", (route) =>
      route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" }),
    );
  });

  test.describe("Page", () => {
    test("loaded editor page", async ({ page }, testInfo) => {
      await openEditor(page);
      await expect(page.getByText("Saksbehandlingstiden vår er vanligvis 10 uker.")).toBeVisible();
      await expectNoAxeViolations(page, testInfo);
    });

    test("fritekst and variable fields in paragraphs, lists and tables", async ({ page }, testInfo) => {
      await openEditor(page, [
        paragraph([
          literal("Vanlig tekst "),
          literal({ text: "Fritekst i avsnitt", tags: [ElementTags.FRITEKST] }),
          variable("Variabel i avsnitt"),
        ]),
        paragraph([
          itemList({
            items: [
              item(literal({ text: "Fritekst i liste", tags: [ElementTags.FRITEKST] }), variable("Variabel i liste")),
            ],
          }),
        ]),
        paragraph([
          table(
            [cell(literal("Opplysning"))],
            [
              row(
                cell(
                  literal({ text: "Fritekst i tabell", tags: [ElementTags.FRITEKST] }),
                  variable("Variabel i tabell"),
                ),
              ),
            ],
          ),
        ]),
      ]);
      await page.getByText("Vanlig tekst", { exact: true }).click();
      await expect(page.getByText("Fritekst i tabell", { exact: true })).toBeVisible();
      await expect(page.getByText("Variabel i tabell", { exact: true })).toBeVisible();
      await expectNoAxeViolations(page, testInfo);
    });

    const placeholder = "Fyll inn fritekst";
    for (const scenario of [
      {
        name: "the title when there is no fritekst",
        blocks: listBlocks(ListType.PUNKTLISTE),
        expectTitle: true,
      },
      {
        name: "the title when the letter starts with a variable",
        blocks: [paragraph([variable("1 000 kr"), literal(" utbetales")])],
        expectTitle: true,
      },
      {
        name: "the title when fritekst has been filled in",
        blocks: [paragraph([literal({ text: placeholder, editedText: "Utfylt tekst", tags: [ElementTags.FRITEKST] })])],
        expectTitle: true,
      },
      {
        name: "fritekst in a list before the title",
        blocks: [
          paragraph([itemList({ items: [item(literal({ text: placeholder, tags: [ElementTags.FRITEKST] }))] })]),
        ],
        expectTitle: false,
      },
      {
        name: "fritekst in a table before the title",
        blocks: [
          paragraph([
            table(
              [cell(literal("Opplysning"))],
              [row(cell(literal({ text: placeholder, tags: [ElementTags.FRITEKST] })))],
            ),
          ]),
        ],
        expectTitle: false,
      },
    ]) {
      test(`Tab enters ${scenario.name} after the toolbar`, async ({ page }) => {
        await openEditor(page, scenario.blocks);
        const resetButton = page.getByRole("button", { name: "Tilbakestill mal", exact: true });
        for (let tabCount = 0; tabCount < 50; tabCount++) {
          await page.keyboard.press("Tab");
          if (await resetButton.evaluate((button) => button === document.activeElement)) break;
        }
        await expect(resetButton, "Toolbar should be reachable within 50 Tab presses").toBeFocused();
        const editor = page.locator(".editor");
        await expect(editor).toHaveCSS("outline-style", "none");
        await page.keyboard.press("Tab");
        const entry = scenario.expectTitle
          ? page.locator(".editor .letter-title [data-literal]").first()
          : page.getByText(placeholder, { exact: true });
        await expectSelectionInLiteral(entry);
        await expect(editor).toHaveCSS("outline-style", "solid");
        await expect(editor).toHaveCSS("outline-width", "2px");
        await expect(editor).toHaveCSS("outline-offset", "-2px");
        if (scenario.expectTitle) {
          const originalText = await entry.textContent();
          await page.keyboard.press("End");
          await page.keyboard.type("!");
          await expect(entry).toHaveText(`${originalText}!`);
          await expectSelectionInLiteral(entry);
          await expect(editor).toHaveCSS("outline-style", "solid");
          await page.keyboard.press("Backspace");
          await expect(entry).toHaveText(originalText ?? "");
          await entry.click();
          await expect(editor).toHaveCSS("outline-style", "none");
          await page.keyboard.press("Shift+Tab");
          await expect(resetButton).toBeFocused();
          await page.keyboard.press("Tab");
          await expectSelectionInLiteral(entry);
          await expect(editor).toHaveCSS("outline-style", "solid");
        } else {
          await expect.poll(() => page.evaluate(() => globalThis.getSelection()?.toString())).toBe(placeholder);
          await expect(page.locator(".editor-surface")).toBeFocused();
        }
      });
    }
  });

  test.describe("Lists", () => {
    test("bulleted list", async ({ page }, testInfo) => {
      await openEditor(page, listBlocks(ListType.PUNKTLISTE));
      const list = page.locator(".editor ul");
      await expect(list).toBeVisible();
      await expect(list.getByRole("listitem")).toHaveText(["Punkt 1", "Punkt 2"]);
      await expect(page.locator(".editor ol")).toHaveCount(0);
      await expectNoAxeViolations(page, testInfo);
    });

    test("numbered list", async ({ page }, testInfo) => {
      await openEditor(page, listBlocks(ListType.NUMMERERT_LISTE));
      const list = page.locator(".editor ol");
      await expect(list).toBeVisible();
      await expect(list.getByRole("listitem")).toHaveText(["Punkt 1", "Punkt 2"]);
      await expect(page.locator(".editor ul")).toHaveCount(0);
      await expectNoAxeViolations(page, testInfo);
    });
  });

  test.describe("Attestant diff", () => {
    test("text contrast in changes and the legend", async ({ page }, testInfo) => {
      const addedText = "Tekst som er lagt til";
      const removedText = "Tekst som er slettet";
      const response = structuredClone(editorFixture);
      response.redigertBrev.blocks = [paragraph([literal(addedText)])];
      const diff: UnifiedLetterDiff = {
        type: "UNIFIED",
        editedBlocks: {
          0: {
            contentEdits: {
              0: {
                type: "TEXT",
                edit: {
                  inserts: [{ startOffset: 0, endOffset: addedText.length }],
                  deletes: [{ startOffset: 0, endOffset: removedText.length, text: removedText }],
                },
              },
            },
            deletedContent: {},
          },
        },
        deletedBlocks: {
          1: [
            title1(literal("Slettet overskrift")),
            paragraph([literal("Slettet avsnitt")]),
            paragraph([itemList({ items: [item(literal("Slettet listepunkt"))] })]),
            paragraph([table([cell(literal("Slettet kolonne"))], [row(cell(literal("Slettet tabelltekst")))])]),
          ],
        },
      };
      await page.route("**/bff/skribenten-backend/me/nyhetsvarsel", (route) =>
        route.fulfill({ json: { settAnnonsen: [], gjennomfoertOmvisningen: ["diff-toggles"] } }),
      );
      await page.route("**/bff/skribenten-backend/features/diff", (route) =>
        route.fulfill({ json: { enabled: true } }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1/attestering?reserver=true", (route) =>
        route.fulfill({ json: response }),
      );
      await page.route("**/bff/skribenten-backend/brev/1/diff", (route) => route.fulfill({ json: diff }));
      await page.goto("/saksnummer/123456/attester/1/redigering");
      await page.getByRole("checkbox", { name: "Marker tekst som er lagt til" }).check();
      await page.getByRole("checkbox", { name: "Vis slettet tekst" }).check();
      await expect(page.locator(".editor [data-diff-insertion]")).toHaveText(addedText);
      await expect(page.locator(".editor [data-diff-deletion]")).toHaveText(removedText);
      await expect(page.locator(".editor [data-diff-deleted-block]")).toHaveCount(4);
      await page.getByRole("button", { name: "Slik vises endringer" }).click();
      await expect(page.getByText("Slik vises ord som er lagt til manuelt", { exact: true })).toBeVisible();
      await expect(page.getByText("Slik vises ord som er slettet manuelt", { exact: true })).toBeVisible();

      const contrast = await new AxeBuilder({ page })
        .include(".attestant-diff-inserted")
        .include(".attestant-diff-deleted")
        .withRules(["color-contrast"])
        .analyze();
      expect(contrast.violations).toEqual([]);
      expect(contrast.incomplete).toEqual([]);
      expect(contrast.passes).toHaveLength(1);
      await testInfo.attach("diff-tekstkontrast", {
        body: JSON.stringify(contrast.passes, null, 2),
        contentType: "application/json",
      });
    });
  });

  test.describe("Tables", () => {
    test("table with headers and editable cells", async ({ page }, testInfo) => {
      await openTableEditor(page);
      await expectNoAxeViolations(page, testInfo);
    });

    test("Tab between cells and in the last cell does not show the editor focus ring", async ({ page }) => {
      await openTableEditor(page);
      const editor = page.locator(".editor");
      const cellText = (rowIndex: number, cellIndex: number) =>
        page.getByTestId(`table-cell-${rowIndex}-${cellIndex}`).locator("[data-literal]");

      await cellText(0, 0).click();
      await page.keyboard.press("Tab");
      await expectSelectionInLiteral(cellText(0, 1));
      await expect(editor).toHaveCSS("outline-style", "none");

      await cellText(1, 1).click();
      await page.keyboard.press("Tab");
      await expect(page.getByTestId("letter-table").locator("tbody tr")).toHaveCount(3);
      await expect(editor).toHaveCSS("outline-style", "none");
    });

    test("insert table dialog", async ({ page }, testInfo) => {
      await openEditor(page);
      await page.getByRole("button", { name: "Sett inn tabell", exact: true }).click();
      const dialog = page.getByTestId("insert-table-modal");
      await expect(dialog).toBeVisible();
      await expect(dialog.getByTestId("input-cols")).toBeVisible();
      await expect(dialog.getByTestId("input-rows")).toBeVisible();
      await expect(dialog.getByTestId("insert-table-confirm-btn")).toBeEnabled();
      await expectNoAxeViolations(page, testInfo);
    });

    test("open table context menu", async ({ page }, testInfo) => {
      await openTableEditor(page);
      await page.getByTestId("table-cell-0-0").click({ button: "right" });
      const menu = page.getByRole("menu");
      await expect(menu).toBeVisible();
      const trigger = page.getByRole("button", { name: "Tabellmeny", exact: true });
      await expect(trigger).not.toHaveAttribute("aria-hidden", "true");
      await expect(trigger).toHaveAttribute("tabindex", "-1");
      await expect(page.getByRole("menuitem", { name: "Sett inn kolonne til høyre", exact: true })).toBeVisible();
      await expectNoAxeViolations(page, testInfo);
      await page.keyboard.press("ArrowDown");
      await expect(menu.locator('[role="menuitem"]:focus')).toHaveCount(1);
      await page.keyboard.press("Escape");
      await expect(menu).not.toBeVisible();
    });
  });

  test.describe("Reset letter", () => {
    test("reset letter dialog", async ({ page }, testInfo) => {
      await openEditor(page);
      await page.getByRole("button", { name: "Tilbakestill mal", exact: true }).click();
      const dialog = page.getByRole("dialog", { name: dialogName });
      await expect(dialog).toBeVisible();
      await expect(dialog.getByRole("button", { name: "Nei, behold brevet" })).toBeVisible();
      await expectNoAxeViolations(page, testInfo);
    });

    test("reset dialog opens and closes with focus restored to its trigger", async ({ page }) => {
      await openEditor(page);
      const resetButton = page.getByRole("button", { name: "Tilbakestill mal", exact: true });
      for (let tabCount = 0; tabCount < 50; tabCount++) {
        await page.keyboard.press("Tab");
        if (await resetButton.evaluate((button) => button === document.activeElement)) {
          break;
        }
      }
      await expect(resetButton, "Reset control should be reachable within 50 Tab presses").toBeFocused();
      await page.keyboard.press("Enter");

      const dialog = page.getByRole("dialog", { name: dialogName });
      await expect(dialog).toBeVisible();
      await expect.poll(() => dialog.evaluate((element) => element.contains(document.activeElement))).toBe(true);
      await page.keyboard.press("Tab");
      await expect.poll(() => dialog.evaluate((element) => element.contains(document.activeElement))).toBe(true);
      await page.keyboard.press("Escape");

      await expect(dialog).not.toBeVisible();
      await expect(resetButton).toBeFocused();
    });
  });
});
