import { type BrowserContext, expect, type Locator, type Page, test } from "@playwright/test";

import { type EditedLetter, ElementTags, FontType, ListType, type LiteralValue } from "~/types/brevbakerTypes";
import { baseSakspart, baseSignatur, editorInfo } from "~test/e2e/support/editorFixtures";
import { selectEditorRange } from "~test/e2e/support/editorSelection";
import { setupSakStubs } from "~test/e2e/support/helpers";
import { brevResponse, editedLetter } from "~test/support/brevFixtures";
import {
  literal as _literal,
  variable as _variable,
  cell,
  item,
  itemList,
  paragraph,
  row,
  table,
  title1,
  title2,
  title3,
} from "~test/support/letterEditorTestUtils";

function makeLiteral(id: number, parentId: number | null, text: string) {
  return { ..._literal({ id, text }), parentId };
}

function makeVariable(id: number, parentId: number | null, text: string) {
  return { ..._variable(text), id, parentId };
}

const exampleLetter1 = editedLetter({
  title: {
    text: [makeLiteral(1, null, "Informasjon om saksbehandlingstiden vår")],
    deletedContent: [],
  },
  sakspart: baseSakspart(),
  blocks: [
    paragraph({
      id: 1,
      content: [
        makeLiteral(11, 1, "Denne blokken[CP1-1] "),
        makeVariable(12, 1, "VARIABLE-MED-LITT-LENGDE"),
        makeLiteral(
          13,
          1,
          "Er laget for å teste piltaster vertikalt i samme avsnitt[CP1-2]. Vi vil teste [CP1-3] at markøren beveger seg til nærmeste side av variabelen.",
        ),
      ],
    }),
    paragraph({
      id: 2,
      content: [
        makeLiteral(21, 2, "[CP2-1]Her vil vi teste at piltast opp/ned"),
        makeVariable(22, 2, "ØVRE-VARIABLE"),
        makeLiteral(23, 2, "funker mellom avsnitt"),
      ],
    }),
    paragraph({
      id: 3,
      content: [
        makeLiteral(31, 3, "[CP2-2]Her vil vi"),
        makeVariable(32, 3, "NEDRE-VARIABLE"),
        makeLiteral(33, 3, " teste at pil opp/ned krysser avsnitt [CP2-3]"),
      ],
    }),
    title1({
      id: 4,
      content: [makeLiteral(41, 4, "Tittel over punktliste")],
    }),
    paragraph({
      id: 5,
      content: [
        {
          ...itemList({
            id: 51,
            items: [
              {
                ...item({
                  id: 511,
                  content: [
                    makeLiteral(
                      5111,
                      511,
                      "Punkt 1. Dette er et veldig langt punkt kun av den grunn at vi ønsker helst, mest sannsynlig, at denne skal brekke over to linjer[CP3-1]",
                    ),
                  ],
                }),
                parentId: 51,
              },
              {
                ...item({
                  id: 512,
                  content: [makeLiteral(5121, 512, "Punkt 2. Migrere brev[CP3-2]")],
                }),
                parentId: 51,
              },
              {
                ...item({
                  id: 513,
                  content: [makeLiteral(-5131, 513, "Punkt 3. Øk budsjettet[CP3-3]")],
                }),
                parentId: 51,
              },
            ],
          }),
          parentId: 5,
        },
      ],
    }),
    title2({
      id: 6,
      content: [makeLiteral(61, 6, "Tittel under punktliste")],
    }),
    paragraph({
      id: 7,
      content: [makeLiteral(71, 7, "Siste avsnitt for å teste at pil ned tar oss til end of line.[CP4-1]")],
    }),
  ],
  signatur: baseSignatur(),
}) as EditedLetter;

function makeBrevResponse(redigertBrev: EditedLetter) {
  return brevResponse({ info: editorInfo(), redigertBrev });
}

async function setupBrevRoute(page: Page, brevResponse: object) {
  await setupSakStubs(page);

  await page.route("**/bff/skribenten-backend/sak/123456/brev/1**", (route) => {
    if (route.request().url().includes("/pdf")) {
      return route.fulfill({ path: "test/e2e/fixtures/helloWorldPdf.txt", contentType: "application/json" });
    }
    return route.fulfill({ json: brevResponse, contentType: "application/json" });
  });

  // Stub save/update calls
  await page.route("**/bff/skribenten-backend/sak/123456/brev/1", (route) => {
    if (route.request().method() === "PUT" || route.request().method() === "PATCH") {
      return route.fulfill({ json: brevResponse, contentType: "application/json" });
    }
    return route.fallback();
  });
}

async function navigateToEditor(page: Page) {
  await page.goto("/saksnummer/123456/brev/1");
  // Wait for the editor to be ready
  await page.locator(".editor").waitFor({ state: "visible", timeout: 15_000 });
  // Wait for fonts to load
  await page.evaluate(() => document.fonts.ready);
}

async function copyText(page: Page, source: Locator) {
  await source.click();
  await source.evaluate((element) => {
    const textNode = element.firstChild;
    const selection = globalThis.getSelection();
    if (textNode?.nodeType !== Node.TEXT_NODE || !selection) {
      throw new Error("Missing copy source text node or selection");
    }
    const range = document.createRange();
    range.selectNodeContents(textNode);
    selection.removeAllRanges();
    selection.addRange(range);
  });
  await page.keyboard.press("ControlOrMeta+c");
  await expect(source).toBeEditable();
}

// On macOS the native context menu opens on pointerdown and consumes the pointerup.
async function swallowNextPointerUp(page: Page) {
  await page.evaluate(() => {
    globalThis.addEventListener("pointerup", (event) => event.stopImmediatePropagation(), {
      capture: true,
      once: true,
    });
  });
}

async function nativePaste(context: BrowserContext, page: Page) {
  const cdp = await context.newCDPSession(page);
  await cdp.send("Input.dispatchKeyEvent", { type: "rawKeyDown", commands: ["Paste"] });
  await cdp.detach();
}

async function expectCaretInsideLiteral(editable: Locator) {
  await expect
    .poll(() =>
      editable.evaluate((element) => {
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

async function expectEditableCaretAtEndAfterMouseMove(page: Page, editable: Locator, pastedText: string) {
  const bounds = await editable.boundingBox();
  if (!bounds) throw new Error("Missing pasted text bounds");
  await page.mouse.move(bounds.x + 2, bounds.y + bounds.height / 2);
  await page.mouse.move(bounds.x + bounds.width + 40, bounds.y + bounds.height / 2);

  await expect(editable).toBeEditable();
  await expectCaretInsideLiteral(editable);
  await assertCaret(page, pastedText, pastedText.length, { expectExact: true });
}

async function getCaretDebugInfo(page: Page) {
  await page.evaluate(
    () =>
      new Promise<void>((resolve) => {
        requestAnimationFrame(() => requestAnimationFrame(() => resolve()));
      }),
  );
  return page.evaluate(() => {
    const selection = globalThis.getSelection();
    if (!selection || selection.rangeCount === 0) {
      return null;
    }

    const range = selection.getRangeAt(0).cloneRange();
    const container = range.startContainer;
    const containerText = container.textContent ?? "";
    const offset = range.startOffset;

    const contextStart = Math.max(0, offset - 5);
    const contextEnd = Math.min(containerText.length, offset + 5);

    const rect = (() => {
      if (!range.collapsed) {
        const selectionRect = range.getBoundingClientRect();
        return {
          x: Math.round((selectionRect.left + selectionRect.right) / 2),
          y: Math.round((selectionRect.top + selectionRect.bottom) / 2),
          source: "selection",
        };
      }

      if (container.nodeType === Node.TEXT_NODE) {
        if (offset < containerText.length) {
          const probe = range.cloneRange();
          probe.setEnd(container, offset + 1);
          const nextCharRect = probe.getClientRects()[0];
          if (nextCharRect) {
            return {
              x: Math.round(nextCharRect.left),
              y: Math.round((nextCharRect.top + nextCharRect.bottom) / 2),
              source: "next-char",
            };
          }
        }

        if (offset > 0) {
          const probe = range.cloneRange();
          probe.setStart(container, offset - 1);
          const previousCharRects = probe.getClientRects();
          const previousCharRect = previousCharRects[previousCharRects.length - 1];
          if (previousCharRect) {
            return {
              x: Math.round(previousCharRect.right),
              y: Math.round((previousCharRect.top + previousCharRect.bottom) / 2),
              source: "previous-char",
            };
          }
        }
      }

      const fallbackRect = range.getBoundingClientRect();
      return {
        x: Math.round((fallbackRect.left + fallbackRect.right) / 2),
        y: Math.round((fallbackRect.top + fallbackRect.bottom) / 2),
        source: "range",
      };
    })();

    return {
      // activeText: document.activeElement?.textContent,
      caretOffset: offset,
      visualized: `${containerText.slice(contextStart, offset)}|${containerText.slice(offset, contextEnd)}`,
      position: { x: rect.x, y: rect.y },
    };
  });
}

async function move(page: Page, key: string, times: number) {
  const before = process.env.E2E_UI_MODE ? await getCaretDebugInfo(page) : null;
  for (let i = 0; i < times; i++) {
    await page.keyboard.press(key);
  }
  const after = process.env.E2E_UI_MODE ? await getCaretDebugInfo(page) : null;
  if (process.env.E2E_UI_MODE) console.info(`${key} x${times}`, "\nbefore", before, "\nafter", after);
}

async function insertManualLineBreak(page: Page, text: string, offset: number) {
  await page.getByText(text, { exact: true }).evaluate((element, caretOffset) => {
    const textNode = element.firstChild;
    if (!textNode) throw new Error("Could not find text node");

    element.closest<HTMLElement>('[contenteditable="true"]')?.focus({ preventScroll: true });
    const range = document.createRange();
    range.setStart(textNode, caretOffset);
    range.collapse(true);
    const selection = globalThis.getSelection();
    selection?.removeAllRanges();
    selection?.addRange(range);
  }, offset);
  await page.keyboard.press("Shift+Enter");
  await expect(page.locator("br[data-literal-index]")).toHaveCount(1);
}

async function setEditorFocus(page: Page, focus: { blockIndex: number; contentIndex: number; cursorPosition: number }) {
  await page.evaluate((focusArg) => {
    const editorEl = document.querySelector(".editor");
    if (!editorEl) throw new Error("Editor element not found");

    const fiberKey = Object.keys(editorEl).find((key) => key.startsWith("__reactFiber$"));
    if (!fiberKey) throw new Error("React fiber not found on editor element");

    let fiber = (editorEl as unknown as Record<string, unknown>)[fiberKey] as Record<string, unknown> | null;
    let setEditorState: ((fn: (prev: unknown) => unknown) => void) | null = null;

    while (fiber) {
      const memoizedProps = fiber.memoizedProps as Record<string, unknown> | undefined;
      if (
        memoizedProps?.value &&
        typeof (memoizedProps.value as Record<string, unknown>).setEditorState === "function"
      ) {
        setEditorState = (memoizedProps.value as Record<string, unknown>).setEditorState as (
          fn: (prev: unknown) => unknown,
        ) => void;
        break;
      }
      fiber = fiber.return as Record<string, unknown> | null;
    }

    if (!setEditorState) throw new Error("setEditorState not found in React fiber tree");
    setEditorState((prev: unknown) => ({
      ...(prev as Record<string, unknown>),
      focus: focusArg,
    }));
  }, focus);
}

async function assertCaret(
  page: Page,
  expectedContent: string,
  expectedCaretOffset: number,
  precision?: { expectExact: boolean },
) {
  await expect
    .poll(() =>
      page.evaluate(() => {
        const sel = globalThis.getSelection();
        if (!sel || sel.rangeCount === 0) return "";
        const literal = (
          sel.anchorNode?.nodeType === Node.ELEMENT_NODE ? (sel.anchorNode as Element) : sel.anchorNode?.parentElement
        )?.closest<HTMLElement>("[data-literal]");
        const host = literal?.closest<HTMLElement>('[contenteditable="true"]');
        return host && document.activeElement === host ? (literal?.textContent ?? "") : "";
      }),
    )
    .toContain(expectedContent);

  // Check caret offset with tolerance of ±15 to account for font rendering differences
  const actualOffset = await page.evaluate(() => {
    const selection = globalThis.getSelection();
    return selection?.rangeCount ? selection.getRangeAt(0).startOffset : -1;
  });

  if (process.env.E2E_UI_MODE) {
    console.info("ASSERT");
    console.info(await getCaretDebugInfo(page));
    console.info("expectedContent:", expectedContent);
    console.info("expectedOffset:", expectedCaretOffset);
    console.info("actualOffset:", actualOffset);
  }

  // assert
  if (precision?.expectExact) {
    expect(actualOffset).toBe(expectedCaretOffset);
  } else {
    expect(actualOffset).toBeGreaterThanOrEqual(expectedCaretOffset - 15);
    expect(actualOffset).toBeLessThanOrEqual(expectedCaretOffset + 15);
  }
}

test.describe("LetterEditor", () => {
  test.beforeEach(async ({ page }) => {
    const brevResponse = makeBrevResponse(exampleLetter1);
    await setupBrevRoute(page, brevResponse);
    await navigateToEditor(page);
  });

  test.describe("Navigation", () => {
    test("ArrowUp works within contenteditables", async ({ page }) => {
      // Playwright's click() places caret on element's first line, override with "position"
      await page.getByText("CP1-3").click({ position: { x: 320, y: 36 } });
      await move(page, "End", 1);
      await move(page, "ArrowLeft", 10);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP1-2]", 20);
    });

    test("ArrowDown works between contenteditables", async ({ page }) => {
      await page.getByText("CP1-1").click();
      await move(page, "ArrowRight", 5);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP1-2]", 48);
    });

    test("ArrowUp moves to the right of a variable if that is closest", async ({ page }) => {
      // Playwright's click() places caret on element's first line, override with "position"
      await page.getByText("CP1-3").click({ position: { x: 0, y: 36 } });
      await move(page, "ArrowRight", 45);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP1-2]", 0, { expectExact: true });
    });

    test("ArrowUp moves to the left of a variable if that is closest", async ({ page }) => {
      // Playwright's click() places caret on element's first line, override with "position"
      await page.getByText("CP1-3").click({ position: { x: 0, y: 36 } });
      await move(page, "ArrowRight", 40);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP1-1]", 21, { expectExact: true });
    });

    test("ArrowUp works between paragraphs", async ({ page }) => {
      await page.getByText("CP2-2").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowRight", 10);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP2-1]", 10);
    });

    test("ArrowDown works between paragraphs", async ({ page }) => {
      await page.getByText("CP2-1").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowRight", 10);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP2-2]", 10);
    });

    test("ArrowDown moves between paragraphs and to the nearest side of a variable [LEFT]", async ({ page }) => {
      await page.getByText("CP2-1").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowRight", 27);
      await assertCaret(page, "[CP2-1]", 27, { expectExact: true });
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP2-2]", 17, { expectExact: true });
    });

    test("ArrowUp moves between paragraphs and to the nearest side of a variable [LEFT]", async ({ page }) => {
      await page.getByText("CP2-3").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowRight", 15);
      await assertCaret(page, "[CP2-3]", 15, { expectExact: true });
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP2-1]", 42, { expectExact: true });
    });

    test("ArrowDown moves between paragraphs and to the nearest side of a variable [RIGHT]", async ({ page }) => {
      await page.getByText("CP2-1").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowRight", 28);
      await assertCaret(page, "[CP2-1]", 28, { expectExact: true });
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP2-3]", 0, { expectExact: true });
    });

    test("Can move up an itemlist", async ({ page }) => {
      await page.getByText("CP3-3").click();
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP3-2]", 14);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP3-1]", 97);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "[CP3-1]", 14);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "Tittel over punktliste", 16);
    });

    test("Can move down an itemlist", async ({ page }) => {
      await page.getByText("Tittel over punktliste").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowRight", 10);
      await assertCaret(page, "Tittel over punktliste", 10);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP3-1]", 5);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP3-1]", 87);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP3-2]", 5);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "[CP3-3]", 5);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "Tittel under punktliste", 10);
    });

    test("ArrowUp at first node moves caret to the beginning", async ({ page }) => {
      await page.getByText("Informasjon om saksbehandlingstiden vår").click();
      await assertCaret(page, "Informasjon om saksbehandlingstiden vår", 19);
      await move(page, "ArrowUp", 1);
      await assertCaret(page, "Informasjon om saksbehandlingstiden vår", 0, { expectExact: true });
    });

    test("ArrowDown at last node moves caret to the end", async ({ page }) => {
      await page.getByText("CP4-1").click();
      await move(page, "ArrowLeft", 10);
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "CP4-1", 68);
    });

    test("ArrowUp moves caret to start of previous line even if it is displaced rightwards (list item)", async ({
      page,
    }) => {
      await page.getByText("CP4-1").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowUp", 2);
      await assertCaret(page, "CP3-3", 0, { expectExact: true });
    });

    test("ArrowDown moves caret to start of next line even if it is displaced rightwards (list item)", async ({
      page,
    }) => {
      await page.getByText("Tittel over punktliste").click({ position: { x: 0, y: 0 } });
      await move(page, "ArrowDown", 1);
      await assertCaret(page, "CP3-1", 0);
    });
  });

  test.describe("Focus", () => {
    test("keeps the edited text node and restores the caret through typing, deletion, undo and redo", async ({
      page,
    }) => {
      const literal = page.locator("[data-literal-index]", { hasText: "CP1-1" });
      await literal.click();
      const originalText = (await literal.textContent())!;
      const textNode = await literal.evaluateHandle((element) => element.firstChild!);
      await literal.evaluate((element) => getSelection()!.setPosition(element.firstChild, 5));
      await assertCaret(page, originalText, 5, { expectExact: true });

      await page.keyboard.type("XYZ");
      const insertedText = `${originalText.slice(0, 5)}XYZ${originalText.slice(5)}`;
      await expect(literal).toHaveText(insertedText);
      await assertCaret(page, insertedText, 8, { expectExact: true });

      await page.keyboard.press("ControlOrMeta+z");
      await expect(literal).toHaveText(originalText);
      await assertCaret(page, originalText, 5, { expectExact: true });
      await page.keyboard.press("ControlOrMeta+Shift+z");
      await expect(literal).toHaveText(insertedText);
      await assertCaret(page, insertedText, 8, { expectExact: true });

      await page.keyboard.press("Backspace");
      const deletedText = `${originalText.slice(0, 5)}XY${originalText.slice(5)}`;
      await expect(literal).toHaveText(deletedText);
      await assertCaret(page, deletedText, 7, { expectExact: true });

      expect(await literal.evaluate((element, node) => element.firstChild === node, textNode)).toBe(true);
      await expect(page.getByRole("textbox", { name: "Brevinnhold" })).toBeFocused();
      await textNode.dispose();
    });

    test("leaves focusing the letter to the user on load, so Chrome spellchecks what is typed", async ({ page }) => {
      const editor = page.locator(".editor-surface");
      await expect(page.getByText("CP1-1")).toBeVisible();
      await expect(editor).not.toBeFocused();

      const literal = page.locator("[data-literal-index]", { hasText: "CP1-1" });
      await literal.click();
      await expect(editor).toBeFocused();
      await page.keyboard.type("X");
      await expect(literal).toContainText("X");
    });

    test("keeps the letter focused when toolbar buttons are clicked, so Chrome keeps spellchecking", async ({
      page,
    }) => {
      const editor = page.locator(".editor-surface");
      const literal = page.locator("[data-literal-index]", { hasText: "CP1-1" });
      await literal.click();
      await page.keyboard.type("X");
      await editor.evaluate((element) => {
        (globalThis as { editorBlurs?: number }).editorBlurs = 0;
        element.addEventListener("blur", () => {
          (globalThis as { editorBlurs?: number }).editorBlurs! += 1;
        });
      });

      await page.getByTestId("undo-button").click();
      await expect(literal).not.toContainText("X");
      await page.getByTestId("redo-button").click();
      await expect(literal).toContainText("X");
      await page.getByTestId("fonttype-bold-button").click();
      await page.getByTestId("fonttype-bold-button").click();
      await page.getByTestId("bullet-list-button").click();
      await page.getByTestId("bullet-list-button").click();

      await expect(editor).toBeFocused();
      expect(await page.evaluate(() => (globalThis as { editorBlurs?: number }).editorBlurs)).toBe(0);
      await page.keyboard.type("Y");
      await expect(page.locator(".editor-surface")).toContainText("Y");
    });

    test("moves focus out of an external input when Undo is clicked in the toolbar", async ({ page }) => {
      const editor = page.locator(".editor-surface");
      const literal = page.locator("[data-literal-index]", { hasText: "CP1-1" });
      await literal.click();
      await page.keyboard.type("X");
      await expect(literal).toContainText("X");

      await page.evaluate(() => {
        const input = document.createElement("input");
        input.dataset.testid = "external-focus-input";
        document.body.appendChild(input);
        input.focus();
      });
      const externalInput = page.getByTestId("external-focus-input");
      await expect(externalInput).toBeFocused();

      await page.getByTestId("undo-button").click();
      await expect(literal).not.toContainText("X");
      await expect(externalInput).not.toBeFocused();
      await expect(editor).toBeFocused();
      await page.keyboard.type("Z");
      await expect(externalInput).toHaveValue("");
      await expect(editor).toContainText("Z");
    });

    test("lets the browser refocus the letter on the first click after code focused it, so Chrome spellchecks", async ({
      page,
    }) => {
      const editor = page.locator(".editor-surface");
      await page.locator("[data-literal-index]", { hasText: "CP1-1" }).click();
      await page.getByTestId("toolbar-table-button").click();
      await page.getByTestId("insert-table-confirm-btn").click();
      await expect(page.getByTestId("insert-table-modal")).not.toBeVisible();
      await expect(editor).toBeFocused();
      await editor.evaluate((element) => {
        (globalThis as { editorFocuses?: number }).editorFocuses = 0;
        element.addEventListener("focus", () => {
          (globalThis as { editorFocuses?: number }).editorFocuses! += 1;
        });
      });

      const cell = page.getByTestId("table-cell-0-0");
      await cell.click();
      await cell.click();
      await page.keyboard.type("Celle");

      await expect(cell).toContainText("Celle");
      await expect(editor).toBeFocused();
      expect(await page.evaluate(() => (globalThis as { editorFocuses?: number }).editorFocuses)).toBe(1);
    });

    test("keeps the letter focused when the first press after code focused it is cancelled", async ({ page }) => {
      const editor = page.locator(".editor-surface");
      await page.locator("[data-literal-index]", { hasText: "CP1-1" }).click();
      await page.getByTestId("toolbar-table-button").click();
      await page.getByTestId("insert-table-confirm-btn").click();
      await expect(page.getByTestId("insert-table-modal")).not.toBeVisible();
      await expect(editor).toBeFocused();
      await page.evaluate(() => {
        document.addEventListener("mousedown", (event) => event.preventDefault(), { once: true });
      });

      const cell = page.getByTestId("table-cell-0-0");
      const box = (await cell.boundingBox())!;
      await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
      await page.mouse.down();
      await expect(editor).toBeFocused();
      await page.mouse.up();
      await page.keyboard.type("Celle");
      await expect(cell).toContainText("Celle");
    });

    test("keeps the text of later paragraphs in place when a paragraph is added or removed above them", async ({
      page,
    }) => {
      await page.locator("[data-literal-index]", { hasText: "CP2-1" }).click();
      await page.keyboard.press("End");
      await page.keyboard.press("Enter");
      await page.keyboard.type("Brukerskrevet avsnitt");
      await expect(page.getByText("Brukerskrevet avsnitt")).toBeVisible();

      const tagParagraphs = () =>
        page.evaluate(() => {
          const findText = (needle: string) =>
            [...document.querySelectorAll("[data-literal-index]")].find((el) => el.textContent?.includes(needle))
              ?.firstChild ?? null;
          (globalThis as { lastTexts?: Record<string, Node | null> }).lastTexts = {
            template: findText("CP4-1"),
            userCreated: findText("Brukerskrevet avsnitt"),
          };
        });
      const checkParagraphs = () =>
        page.evaluate(() => {
          const saved = (globalThis as { lastTexts?: Record<string, Node | null> }).lastTexts ?? {};
          const findText = (needle: string) =>
            [...document.querySelectorAll("[data-literal-index]")].find((el) => el.textContent?.includes(needle))
              ?.firstChild ?? null;
          return {
            template: findText("CP4-1") === saved.template,
            userCreated: findText("Brukerskrevet avsnitt") === saved.userCreated,
          };
        });

      await page.locator("[data-literal-index]", { hasText: "CP2-1" }).click();
      await page.keyboard.press("End");
      await tagParagraphs();
      await page.keyboard.press("Enter");
      await page.keyboard.type("Nytt avsnitt");
      await expect(page.getByText("Nytt avsnitt")).toBeVisible();
      // Chrome's spelling marks belong to the text node, so a rewritten node loses them.
      expect(await checkParagraphs()).toEqual({ template: true, userCreated: true });

      await page.keyboard.press("ControlOrMeta+z");
      await page.keyboard.press("ControlOrMeta+z");
      await expect(page.getByText("Nytt avsnitt")).toHaveCount(0);
      expect(await checkParagraphs()).toEqual({ template: true, userCreated: true });
    });

    test("keeps later text nodes in place when a table or list is inserted above them", async ({ page }) => {
      await page.locator("[data-literal-index]", { hasText: "CP2-1" }).click();
      await page.keyboard.press("End");
      await page.keyboard.press("Enter");
      await page.keyboard.type("Forste nye avsnitt");
      await page.keyboard.press("Enter");
      await page.keyboard.type("Andre nye avsnitt");
      await expect(page.getByText("Andre nye avsnitt")).toBeVisible();

      const tagNodes = () =>
        page.evaluate(() => {
          const findText = (needle: string) =>
            [...document.querySelectorAll("[data-literal-index]")].find((el) => el.textContent?.includes(needle))
              ?.firstChild ?? null;
          (globalThis as { trackedNodes?: Record<string, Node | null> }).trackedNodes = {
            sameBlockAfterTable: findText("CP1-2"),
            newParagraphBelow: findText("Andre nye avsnitt"),
            templateParagraphBelow: findText("CP4-1"),
          };
        });
      const checkNodes = () =>
        page.evaluate(() => {
          const tracked = (globalThis as { trackedNodes?: Record<string, Node | null> }).trackedNodes ?? {};
          const findText = (needle: string) =>
            [...document.querySelectorAll("[data-literal-index]")].find((el) => el.textContent?.includes(needle))
              ?.firstChild ?? null;
          return {
            sameBlockAfterTable: findText("CP1-2") === tracked.sameBlockAfterTable,
            newParagraphBelow: findText("Andre nye avsnitt") === tracked.newParagraphBelow,
            templateParagraphBelow: findText("CP4-1") === tracked.templateParagraphBelow,
          };
        });

      await tagNodes();

      await page.locator("[data-literal-index]", { hasText: "CP1-1" }).click();
      await page.getByTestId("toolbar-table-button").click();
      await page.getByTestId("insert-table-confirm-btn").click();
      await expect(page.getByTestId("letter-table")).toBeVisible();
      expect(await checkNodes()).toEqual({
        sameBlockAfterTable: true,
        newParagraphBelow: true,
        templateParagraphBelow: true,
      });

      await page.locator("[data-literal-index]", { hasText: "Forste nye avsnitt" }).click();
      await page.getByTestId("bullet-list-button").click();
      await page.keyboard.press("End");
      await page.keyboard.press("Enter");
      await page.keyboard.type("Punkt to");
      await page.keyboard.press("Enter");
      await page.keyboard.press("Enter");
      await expect(page.getByText("Punkt to")).toBeVisible();
      expect(await checkNodes()).toEqual({
        sameBlockAfterTable: true,
        newParagraphBelow: true,
        templateParagraphBelow: true,
      });
    });

    test("places the caret where the user clicks when switching between literals", async ({ page }) => {
      for (const [label, offset] of [
        ["CP1-1", 5],
        ["CP2-1", 9],
        ["CP1-1", 12],
        ["CP1-1", 3],
      ] as const) {
        const literal = page.locator("[data-literal-index]", { hasText: label });
        const point = await literal.evaluate((element, offset) => {
          const text = element.firstChild;
          if (!text) throw new Error("Missing literal text");
          const range = document.createRange();
          range.setStart(text, offset);
          range.collapse(true);
          const { x, y, height } = range.getBoundingClientRect();
          return { x, y: y + height / 2 };
        }, offset);
        await page.mouse.click(point.x, point.y);
        await assertCaret(page, label, offset, { expectExact: true });
      }
    });

    test("invalid focus is ignored", async ({ page }) => {
      // This replicates the Cypress component test that mounted with an out-of-bounds cursorPosition,
      // verifying the clamping at ContentGroup.tsx (Math.min(cursorPosition, text.length)).
      const targetText = (exampleLetter1.blocks[0].content[2] as LiteralValue).text;
      const validCursorPosition = 5;
      const invalidCursorPosition = targetText.length + 10;

      // First, set a valid cursor position and verify it takes effect
      await setEditorFocus(page, { blockIndex: 0, contentIndex: 2, cursorPosition: validCursorPosition });

      // Wait for React to re-render and place the cursor
      await expect
        .poll(async () => {
          return page.evaluate(() => {
            const sel = globalThis.getSelection();
            if (!sel || sel.rangeCount === 0) return { offset: -1, isEditable: false };
            return {
              offset: sel.getRangeAt(0).startOffset,
              isEditable: sel.anchorNode?.parentElement?.isContentEditable ?? false,
            };
          });
        })
        .toEqual({ offset: validCursorPosition, isEditable: true });

      // Now set an invalid cursor position (beyond text length) — should not crash
      await setEditorFocus(page, { blockIndex: 0, contentIndex: 2, cursorPosition: invalidCursorPosition });
      await expect(page.getByText("Informasjon om saksbehandlingstiden vår")).toBeVisible();
      await expect(page.getByText("CP1-2")).toBeVisible();

      // Verify the cursor was clamped to text length rather than placed at the invalid offset
      const clampedOffset = await page.evaluate(() => {
        const sel = globalThis.getSelection();
        return sel?.rangeCount ? sel.getRangeAt(0).startOffset : -1;
      });
      expect(clampedOffset).toBeLessThanOrEqual(targetText.length);
    });
  });

  test.describe("Presentation", () => {
    // These tests involve extra navigation and can be slow when running the full suite
    test.slow();

    test("displays verge only when verge is present", async ({ page }) => {
      // Test with verge (annenMottakerNavn)
      const letterWithVerge = {
        ...exampleLetter1,
        sakspart: {
          gjelderNavn: "Test Testeson",
          gjelderFoedselsnummer: "12345678910",
          annenMottakerNavn: "Vergio Vergburg",
          saksnummer: "1234",
          dokumentDato: "2024-03-15",
        },
      };
      const brevResponseWithVerge = makeBrevResponse(letterWithVerge);

      // Re-setup routes with verge data
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1**", (route) => {
        if (route.request().url().includes("/pdf")) {
          return route.fulfill({ path: "test/e2e/fixtures/helloWorldPdf.txt", contentType: "application/json" });
        }
        return route.fulfill({ json: brevResponseWithVerge, contentType: "application/json" });
      });

      await page.goto("/saksnummer/123456/brev/1");
      await page.locator(".editor").waitFor({ state: "visible", timeout: 15_000 });

      await expect(page.getByText("Mottaker:")).toBeVisible();
      await expect(page.getByText("Vergio Vergburg")).toBeVisible();
      await expect(page.getByText("Navn:")).not.toBeVisible();
      await expect(page.getByText("Saken gjelder:")).toBeVisible();
      await expect(page.getByText("Test Testeson")).toBeVisible();
    });

    test("displays name without verge", async ({ page }) => {
      // Default sakspart does not have annenMottakerNavn, so verge UI should not show
      await expect(page.getByText("Mottaker:")).not.toBeVisible();
      await expect(page.getByText("Navn:")).toBeVisible();
      await expect(page.getByText("Test Testeson")).toBeVisible();
      await expect(page.getByText("Saken gjelder:")).not.toBeVisible();
    });
  });
});

test("undo after pasting over a selection shows the selection, and the next undo moves on to the earlier edit", async ({
  page,
}) => {
  await setupBrevRoute(
    page,
    makeBrevResponse(
      editedLetter({ blocks: [paragraph([_literal("Andre avsnitt.")]), paragraph([_literal("Tredje avsnitt.")])] }),
    ),
  );
  await navigateToEditor(page);
  const editor = page.locator(".editor-surface");
  await editor.getByText("Tredje avsnitt.", { exact: true }).click();
  await page.keyboard.type("TIDLIGERE");

  await page.evaluate(() => {
    const literal = [...document.querySelectorAll<HTMLElement>("[data-literal]")].find(
      (element) => element.textContent === "Andre avsnitt.",
    )!;
    literal.closest<HTMLElement>('[contenteditable="true"]')!.focus();
    const range = document.createRange();
    range.setStart(literal.firstChild!, 0);
    range.setEnd(literal.firstChild!, 5);
    getSelection()!.removeAllRanges();
    getSelection()!.addRange(range);
    const clipboardData = new DataTransfer();
    clipboardData.setData("text/plain", "Limt inn");
    literal.dispatchEvent(new ClipboardEvent("paste", { bubbles: true, cancelable: true, clipboardData }));
  });
  await expect(editor.getByText("Limt inn avsnitt.", { exact: true })).toBeVisible();
  const selected = () => page.evaluate(() => getSelection()?.toString());

  await page.keyboard.press("ControlOrMeta+z");
  await expect.poll(selected).toBe("Andre");

  await page.keyboard.press("ControlOrMeta+z");
  await expect(editor.getByText("Tredje avsnitt.", { exact: true })).toBeVisible();
  await expect.poll(selected).toBe("");
  await expect
    .poll(() => page.evaluate(() => getSelection()?.anchorNode?.parentElement?.closest("[data-literal]")?.textContent))
    .toBe("Tredje avsnitt.");
});

test.describe("LetterEditor undo and redo scroll the caret into view", () => {
  const caretIsVisible = (page: Page) =>
    page.evaluate(() => {
      let container = document.querySelector(".editor")?.parentElement ?? null;
      while (container && !/auto|scroll/.test(getComputedStyle(container).overflowY)) {
        container = container.parentElement;
      }
      const visible = container!.getBoundingClientRect();
      const caret = getSelection()!.getRangeAt(0).getBoundingClientRect();
      return caret.top >= visible.top && caret.bottom <= visible.bottom;
    });
  const scrollToTop = (page: Page) =>
    page.evaluate(() => {
      let container = document.querySelector(".editor")?.parentElement ?? null;
      while (container && !/auto|scroll/.test(getComputedStyle(container).overflowY)) {
        container = container.parentElement;
      }
      container!.scrollTop = 0;
    });

  for (const via of ["keyboard", "toolbar"] as const) {
    test(`with the ${via}, after scrolling away from the edit`, async ({ page }) => {
      const blocks = Array.from({ length: 60 }, (_, index) => paragraph([_literal(`Avsnitt ${index} med tekst.`)]));
      await setupBrevRoute(page, makeBrevResponse(editedLetter({ blocks })));
      await navigateToEditor(page);
      const edited = page.getByText("Avsnitt 45 med tekst.", { exact: true });
      await edited.click();
      await page.keyboard.type("X");

      await scrollToTop(page);
      if (via === "keyboard") await page.keyboard.press("ControlOrMeta+z");
      else await page.getByRole("button", { name: "Angre (Undo)" }).click();
      await expect(edited).toHaveCount(1);
      await expect.poll(() => caretIsVisible(page)).toBe(true);

      await scrollToTop(page);
      if (via === "keyboard") await page.keyboard.press("ControlOrMeta+Shift+z");
      else await page.getByRole("button", { name: "Gjør om (Redo)" }).click();
      await expect(edited).toHaveCount(0);
      await expect.poll(() => caretIsVisible(page)).toBe(true);
    });
  }
});

test.describe("LetterEditor copy and paste within the editor", () => {
  test("a selection across a heading and a paragraph survives mouseup and right-click, and copies in full", async ({
    page,
  }) => {
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [title2(_literal("Heading to copy")), paragraph([_literal("Paragraph to copy")])],
        }),
      ),
    );
    await navigateToEditor(page);

    const heading = page.locator(".editor-surface > .TITLE2 [data-literal-index]");
    const paragraphText = page.locator(".editor-surface > .PARAGRAPH [data-literal-index]");
    const headingBox = (await heading.boundingBox())!;
    const paragraphBox = (await paragraphText.boundingBox())!;
    const selectedText = () => page.evaluate(() => globalThis.getSelection()?.toString());

    await page.mouse.move(headingBox.x + 1, headingBox.y + headingBox.height / 2);
    await page.mouse.down();
    await page.mouse.move(paragraphBox.x + paragraphBox.width - 1, paragraphBox.y + paragraphBox.height / 2, {
      steps: 5,
    });
    await page.mouse.up();
    await expect.poll(selectedText).toBe("Heading to copy\nParagraph to copy");

    await page.mouse.click(paragraphBox.x + 10, paragraphBox.y + paragraphBox.height / 2, { button: "right" });
    await expect.poll(selectedText).toBe("Heading to copy\nParagraph to copy");

    const clipboardText = () => page.evaluate(() => navigator.clipboard.readText());
    // Like the context menu's Copy, this fires the copy event without a keydown.
    await page.evaluate(() => document.execCommand("copy"));
    await expect.poll(clipboardText).toBe("Heading to copy\nParagraph to copy");

    await page.evaluate(() => navigator.clipboard.writeText(""));
    await page.keyboard.press("ControlOrMeta+c");
    await expect.poll(clipboardText).toBe("Heading to copy\nParagraph to copy");

    await page.keyboard.press("Escape");
    await paragraphText.click();
    await page.keyboard.press("End");
    await page.keyboard.type("!");
    await expect(paragraphText).toHaveText("Paragraph to copy!");
  });

  async function setupHeadingAndEmptyLine(
    page: Page,
    heading: ReturnType<typeof title1 | typeof title2 | typeof title3>,
  ) {
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    await setupBrevRoute(page, makeBrevResponse(editedLetter({ blocks: [heading, paragraph([_literal("")])] })));
    await navigateToEditor(page);
  }

  async function copyHeadingText(page: Page, className: string, range?: { start: number; end: number }) {
    await page.locator(`.editor-surface > .${className} [data-literal-index]`).evaluate((element, offsets) => {
      const selectionRange = document.createRange();
      if (offsets) {
        selectionRange.setStart(element.firstChild!, offsets.start);
        selectionRange.setEnd(element.firstChild!, offsets.end);
      } else {
        selectionRange.selectNodeContents(element);
      }
      globalThis.getSelection()!.removeAllRanges();
      globalThis.getSelection()!.addRange(selectionRange);
    }, range);
    await page.keyboard.press("ControlOrMeta+c");
  }

  async function pasteIntoEmptyLine(page: Page) {
    await page.locator(".editor-surface > .PARAGRAPH:last-child > [data-literal-index]").click();
    await page.keyboard.press("ControlOrMeta+v");
  }

  for (const [className, level, heading] of [
    ["TITLE1", 2, title1(_literal("Knirkende stoler i rom 4A"))],
    ["TITLE2", 3, title2(_literal("Knirkende stoler i rom 4A"))],
    ["TITLE3", 4, title3(_literal("Knirkende stoler i rom 4A"))],
  ] as const) {
    test(`a whole ${className} copied on its own pastes as the same heading`, async ({ page }) => {
      await setupHeadingAndEmptyLine(page, heading);
      await copyHeadingText(page, className);
      await pasteIntoEmptyLine(page);

      await expect(page.locator(`.editor-surface > .${className}`)).toHaveCount(2);
      await expect(page.locator(`.editor-surface > .${className}`).nth(1)).toHaveText("Knirkende stoler i rom 4A");
      await expect(page.getByRole("heading", { level, name: "Knirkende stoler i rom 4A" })).toHaveCount(2);
    });
  }

  test("a whole heading missing from the template still pastes as a heading", async ({ page }) => {
    await setupHeadingAndEmptyLine(page, {
      ...title2(_literal("Knirkende stoler i rom 4A")),
      decision: { type: "MISSING_FROM_RENDERED", status: "PENDING" },
    });
    await expect(page.getByRole("button", { name: "Behold" })).toBeVisible();
    await copyHeadingText(page, "TITLE2");
    await pasteIntoEmptyLine(page);

    await expect(page.locator(".editor-surface > .TITLE2")).toHaveCount(2);
    await expect(page.locator(".editor-surface > .TITLE2").nth(1)).toHaveText("Knirkende stoler i rom 4A");
    await expect(page.getByRole("heading", { level: 3, name: "Knirkende stoler i rom 4A", exact: true })).toHaveCount(
      2,
    );
  });

  test("part of a heading pastes as plain paragraph text", async ({ page }) => {
    await setupHeadingAndEmptyLine(page, title1(_literal("Knirkende stoler i rom 4A")));
    await copyHeadingText(page, "TITLE1", { start: 0, end: 9 });
    await pasteIntoEmptyLine(page);

    await expect(page.locator(".editor-surface > .TITLE1")).toHaveCount(1);
    const pasted = page.locator(".editor-surface > .PARAGRAPH").getByText("Knirkende", { exact: true });
    await expect(pasted).toHaveCSS("font-weight", "400");
  });

  test("a heading and a paragraph with bold text keep their structure and formatting", async ({ page }) => {
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [
            title2(_literal("Knirkende stoler i rom 4A")),
            paragraph([_literal("Noen stoler "), { ..._literal("knirker"), fontType: FontType.BOLD }, _literal(".")]),
            paragraph([_literal("")]),
          ],
        }),
      ),
    );
    await navigateToEditor(page);

    await selectEditorRange(page, ["Knirkende stoler i rom 4A", 0], [".", 1]);
    const editor = page.getByRole("textbox", { name: "Brevinnhold" });
    // Keep clipboard data local to this test while exercising both editor handlers.
    const clipboard = await editor.evaluateHandle((root) => {
      const clipboardData = new DataTransfer();
      root.dispatchEvent(new ClipboardEvent("copy", { bubbles: true, cancelable: true, clipboardData }));
      return clipboardData;
    });

    await page.locator(".editor-surface > .PARAGRAPH").nth(1).locator(":scope > [data-literal-index]").click();
    await editor.evaluate((root, clipboardData) => {
      root.dispatchEvent(new ClipboardEvent("paste", { bubbles: true, cancelable: true, clipboardData }));
    }, clipboard);
    await clipboard.dispose();

    const pastedHeading = page.locator(".editor-surface > .TITLE2").nth(1);
    await expect(pastedHeading).toHaveText("Knirkende stoler i rom 4A");
    const sourceParagraph = page.locator(".editor-surface > .TITLE2 + .PARAGRAPH").first();
    const pastedParagraph = page.locator(".editor-surface > .TITLE2 + .PARAGRAPH").nth(1);
    await expect(pastedParagraph).toHaveText((await sourceParagraph.textContent()) ?? "");
    await expect(pastedParagraph.getByText("knirker", { exact: true })).toHaveCSS("font-weight", "700");
    await expect(pastedParagraph.getByText("Noen stoler", { exact: true })).toHaveCSS("font-weight", "400");
  });

  test("copying within numbered lists and tables keeps list numbering and cell boundaries", async ({ page }) => {
    await page.context().grantPermissions(["clipboard-read", "clipboard-write"]);
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [
            paragraph([
              itemList({
                listType: ListType.NUMMERERT_LISTE,
                items: [item({ content: [_literal("Første")] }), item({ content: [_literal("Andre")] })],
              }),
            ]),
            paragraph([
              table([cell(_literal("H1")), cell(_literal("H2"))], [row(cell(_literal("A1")), cell(_literal("B1")))]),
            ]),
            paragraph([_literal("")]),
            paragraph([_literal("")]),
          ],
        }),
      ),
    );
    await navigateToEditor(page);

    const listItems = page.locator(".editor-surface ol li");
    const firstItemBox = (await listItems.nth(0).boundingBox())!;
    const secondItemBox = (await listItems.nth(1).boundingBox())!;
    await page.mouse.move(firstItemBox.x + 2, firstItemBox.y + firstItemBox.height / 2);
    await page.mouse.down();
    await page.mouse.move(secondItemBox.x + secondItemBox.width - 2, secondItemBox.y + secondItemBox.height / 2, {
      steps: 5,
    });
    await page.mouse.up();
    await page.keyboard.press("ControlOrMeta+c");

    const firstTarget = page.locator(".editor-surface > .PARAGRAPH").nth(2).locator(":scope > [data-literal-index]");
    await firstTarget.click();
    await page.keyboard.press("ControlOrMeta+v");

    await expect(page.locator(".editor-surface ol")).toHaveCount(2);
    await expect(page.locator(".editor-surface ol").nth(1).locator("li")).toHaveText(["Første", "Andre", "\u200B"]);

    const tableCells = page.locator(".editor-surface tbody td");
    const firstCellBox = (await tableCells.nth(0).boundingBox())!;
    const secondCellBox = (await tableCells.nth(1).boundingBox())!;
    await page.mouse.move(firstCellBox.x + 2, firstCellBox.y + firstCellBox.height / 2);
    await page.mouse.down();
    await page.mouse.move(secondCellBox.x + secondCellBox.width - 2, secondCellBox.y + secondCellBox.height / 2, {
      steps: 5,
    });
    await page.mouse.up();
    await page.keyboard.press("ControlOrMeta+c");

    const secondTarget = page.locator(".editor-surface > .PARAGRAPH:last-child > [data-literal-index]");
    await secondTarget.click();
    await page.keyboard.press("ControlOrMeta+v");

    await expect(page.getByTestId("letter-table")).toHaveCount(2);
    const pastedTable = page.getByTestId("letter-table").nth(1);
    await expect(pastedTable.locator("th")).toHaveText(["A1", "B1"]);
  });
});

test.describe("LetterEditor empty-line context menu", () => {
  test.beforeEach(async ({ page }) => {
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [
            paragraph([_literal("Copy me")]),
            paragraph([_literal("")]),
            title1(_literal("")),
            title2(_literal("")),
            title3(_literal("")),
            paragraph([itemList({ items: [item({ content: [_literal("")] })] })]),
            paragraph([itemList({ listType: ListType.NUMMERERT_LISTE, items: [item({ content: [_literal("")] })] })]),
          ],
        }),
      ),
    );
    await navigateToEditor(page);
  });

  for (const { name, selector } of [
    { name: "paragraph", selector: ":nth-child(2 of .PARAGRAPH)" },
    { name: "heading 1", selector: ".TITLE1" },
    { name: "heading 2", selector: ".TITLE2" },
    { name: "heading 3", selector: ".TITLE3" },
    { name: "bullet item", selector: "ul > li" },
    { name: "numbered item", selector: "ol > li" },
  ]) {
    for (const { position, fraction } of [
      { position: "top left", fraction: 0.1 },
      { position: "center", fraction: 0.5 },
      { position: "bottom right", fraction: 0.9 },
    ]) {
      test(`empty ${name}: right-click at ${position} targets the caret for native paste`, async ({
        page,
        context,
      }) => {
        const source = page.locator(".editor-surface > .PARAGRAPH").first().locator(":scope > [data-literal-index]");
        await copyText(page, source);

        const line = page.locator(`.editor-surface ${selector}`);
        const editable = line.locator("[data-literal-index]");
        await expect(editable).toHaveAttribute("data-empty", "");
        const bounds = await line.boundingBox();
        if (!bounds) throw new Error("Missing empty line bounds");
        const point = { x: bounds.x + bounds.width * fraction, y: bounds.y + bounds.height * fraction };

        expect(
          await editable.evaluate((element, { x, y }) => {
            const target = document.elementFromPoint(x, y);
            return target === element && target instanceof HTMLElement && target.isContentEditable;
          }, point),
        ).toBe(true);

        await swallowNextPointerUp(page);
        await page.mouse.click(point.x, point.y, { button: "right" });
        await expectCaretInsideLiteral(editable);
        await expect
          .poll(() =>
            editable.evaluate((element) => {
              const selection = globalThis.getSelection();
              return !!selection?.isCollapsed && element.contains(selection.anchorNode);
            }),
          )
          .toBe(true);
        await page.keyboard.press("Escape");
        await nativePaste(context, page);

        await expect(line).toHaveText("Copy me");
        await expect(source).toHaveText("Copy me");
        await expect(editable).not.toHaveAttribute("data-empty");
        await expect(editable).toHaveCSS("display", "inline");
        await expectEditableCaretAtEndAfterMouseMove(page, editable, "Copy me");

        await page.getByRole("button", { name: "Angre (Undo)" }).click();
        await expect(editable).toHaveAttribute("data-empty", "");
        await expect(editable).toHaveCSS("display", "block");
        await expectCaretInsideLiteral(editable);

        await page.keyboard.type("x");
        await expect(line).toHaveText("x");
        await page.keyboard.press("Backspace");
        await expect(editable).toHaveAttribute("data-empty", "");
        await expect(editable).toHaveCSS("display", "block");
      });
    }
  }

  test("ctrl-click context menu (macOS) leaves the caret editable at the end of the pasted text", async ({
    page,
    context,
  }) => {
    const source = page.locator(".editor-surface > .PARAGRAPH").first().locator(":scope > [data-literal-index]");
    await copyText(page, source);
    const editable = page.locator(".editor-surface > .PARAGRAPH").nth(1).locator(":scope > [data-literal-index]");

    await swallowNextPointerUp(page);
    await page.keyboard.down("Control");
    await editable.click();
    await page.keyboard.up("Control");
    await nativePaste(context, page);

    await expect(editable).toHaveText("Copy me");
    await expectEditableCaretAtEndAfterMouseMove(page, editable, "Copy me");
    await page.keyboard.type("!");
    await expect(editable).toHaveText("Copy me!");
  });
});

test.describe("LetterEditor variables: typing and deleting next to them", () => {
  test.beforeEach(async ({ page }) => {
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          title: { text: [_literal("Vedtak for "), _variable("Ola")], deletedContent: [] },
          blocks: [
            paragraph([_literal("Beløp: "), _variable("500 kr")]),
            title2(_literal("Om "), _variable("Ola Nordmann")),
            paragraph([
              table(
                [cell(_literal("Beregning")), cell(_literal("Beregning"))],
                [
                  row(
                    cell(_literal("Tekst før "), _variable("1 000 kroner")),
                    cell(_literal("Før "), _variable("2 000 kroner"), _literal(" etter")),
                  ),
                ],
              ),
            ]),
            paragraph([_variable("Kun variabel")]),
            paragraph([itemList({ items: [item({ content: [_literal("Punkt "), _variable("100 kr")] })] })]),
          ],
        }),
      ),
    );
    await navigateToEditor(page);
  });

  async function clickRightAfterVariable(page: Page, lineElement: Locator) {
    const variable = (await lineElement.locator("[data-variable]").boundingBox())!;
    await page.mouse.click(variable.x + variable.width + 1, variable.y + variable.height / 2);
  }

  const caretLiteralText = (page: Page) =>
    page.evaluate(() => {
      const selection = globalThis.getSelection();
      return selection?.isCollapsed && selection.anchorNode?.nodeType === Node.TEXT_NODE
        ? selection.anchorNode.parentElement?.closest("[data-literal]")?.textContent
        : null;
    });

  for (const { name, line, typed, deleted } of [
    {
      name: "that ends a paragraph",
      line: ".editor-surface > .PARAGRAPH >> nth=0",
      typed: "Beløp: 500 krXY",
      deleted: "Beløp: XY",
    },
    {
      name: "that ends a heading",
      line: ".editor-surface > .TITLE2",
      typed: "Om Ola NordmannXY",
      deleted: "Om XY",
    },
    {
      name: "that ends a table cell",
      line: "[data-testid=table-cell-0-0]",
      typed: "Tekst før 1 000 kronerXY",
      deleted: "Tekst før XY",
    },
    {
      name: "with text on both sides in a table cell",
      line: "[data-testid=table-cell-0-1]",
      typed: "Før 2 000 kronerXY etter",
      deleted: "Før XY etter",
    },
    { name: "that ends the letter title", line: ".letter-title", typed: "Vedtak for OlaXY", deleted: "Vedtak for XY" },
    {
      name: "alone in a paragraph",
      line: ".editor-surface > .PARAGRAPH >> nth=2",
      typed: "Kun variabelXY",
      deleted: "XY",
    },
    { name: "that ends a list item", line: ".editor-surface li", typed: "Punkt 100 krXY", deleted: "Punkt XY" },
  ]) {
    test(`typing after a variable ${name} puts the text after it`, async ({ page }) => {
      const lineElement = page.locator(line);
      await clickRightAfterVariable(page, lineElement);

      await page.keyboard.type("XY");
      await expect(lineElement).toHaveText(typed);
    });

    test(`Backspace after a variable ${name} deletes it and keeps the caret there`, async ({ page }) => {
      const lineElement = page.locator(line);
      await clickRightAfterVariable(page, lineElement);

      await page.keyboard.press("Backspace");
      await expect(lineElement.locator("[data-variable]")).toHaveCount(0);
      await expect.poll(() => caretLiteralText(page)).not.toBeNull();

      await page.keyboard.type("XY");
      await expect(lineElement).toHaveText(deleted);
    });
  }

  for (const { name, line, next } of [
    {
      name: "a paragraph",
      line: ".editor-surface > .PARAGRAPH >> nth=0",
      next: ".editor-surface > .PARAGRAPH >> nth=1",
    },
    { name: "the letter title", line: ".letter-title", next: ".editor-surface > .PARAGRAPH >> nth=0" },
    { name: "a list item", line: ".editor-surface li >> nth=0", next: ".editor-surface li >> nth=1" },
  ]) {
    test(`Enter after a variable that ends ${name} starts a new line after it`, async ({ page }) => {
      const lineElement = page.locator(line);
      const before = await lineElement.textContent();
      await clickRightAfterVariable(page, lineElement);

      await page.keyboard.press("Enter");
      await page.keyboard.type("Z");

      await expect(page.locator(next)).toHaveText("Z");
      expect((await lineElement.textContent())?.replaceAll("\u200B", "")).toBe(before);
    });
  }

  test("Enter after clicking a variable starts a new line after it", async ({ page }) => {
    const title = page.locator(".letter-title");
    await title.locator("[data-variable]").click();

    await page.keyboard.press("Enter");
    await page.keyboard.type("Z");

    await expect(page.locator(".editor-surface > .PARAGRAPH").first()).toHaveText("Z");
    expect((await title.textContent())?.replaceAll("\u200B", "")).toBe("Vedtak for Ola");
  });

  test("typing before a variable alone in a paragraph puts the text before it", async ({ page }) => {
    const lineElement = page.locator(".editor-surface > .PARAGRAPH").nth(2);
    const variable = (await lineElement.locator("[data-variable]").boundingBox())!;
    await page.mouse.click(variable.x - 2, variable.y + variable.height / 2);

    await page.keyboard.type("XY");
    await expect(lineElement).toHaveText("XYKun variabel");
  });

  for (const key of ["Delete", "Backspace"]) {
    test(`${key} after clicking a variable deletes it, and nothing else`, async ({ page }) => {
      const title = page.locator(".letter-title");
      const titleText = await title.textContent();
      const lineElement = page.locator(".editor-surface > .PARAGRAPH").first();

      await lineElement.locator("[data-variable]").click();
      await page.keyboard.press(key);

      await expect(lineElement.locator("[data-variable]")).toHaveCount(0);
      await expect(lineElement).toHaveText("Beløp: ");
      await expect(title).toHaveText(titleText ?? "");
    });
  }

  for (const [direction, from, to, expected] of [
    ["forwards", "Før ", "2 000 kroner", "Før 2 000 kroner"],
    ["backwards", " etter", "2 000 kroner", "2 000 kroner etter"],
  ] as const) {
    test(`shift-clicking a variable extends the selection ${direction} to include it`, async ({ page }) => {
      const cellElement = page.locator("[data-testid=table-cell-0-1]");
      const start = cellElement.locator("[data-literal]", { hasText: from });
      const box = (await start.boundingBox())!;
      await page.mouse.click(direction === "forwards" ? box.x + 1 : box.x + box.width - 1, box.y + box.height / 2);

      await cellElement.getByText(to, { exact: true }).click({ modifiers: ["Shift"] });
      await expect.poll(() => page.evaluate(() => getSelection()?.toString())).toBe(expected);

      await page.keyboard.type("X");
      await expect(cellElement).toHaveText(direction === "forwards" ? "X etter" : "Før X");
    });
  }

  test("shift-clicking a variable selects it from a caret right after it at the end of a paragraph", async ({
    page,
  }) => {
    const lineElement = page.locator(".editor-surface > .PARAGRAPH").first();
    await clickRightAfterVariable(page, lineElement);
    // The browser anchors such a caret on the paragraph, after the variable, rather than in a text node.
    expect(await page.evaluate(() => getSelection()?.anchorNode?.nodeType === Node.ELEMENT_NODE)).toBe(true);

    await lineElement.locator("[data-variable]").click({ modifiers: ["Shift"] });
    await expect.poll(() => page.evaluate(() => getSelection()?.toString())).toBe("500 kr");

    await page.keyboard.type("X");
    await expect(lineElement).toHaveText("Beløp: X");
  });

  test("typing over a selection that starts on a variable replaces the selection", async ({ page }) => {
    const cellElement = page.locator("[data-testid=table-cell-0-1]");
    await page.evaluate(() => {
      const cellNode = document.querySelector("[data-testid=table-cell-0-1]")!;
      const variable = cellNode.querySelector("[data-variable]")!;
      const after = [...cellNode.querySelectorAll<HTMLElement>("[data-literal]")].find(
        (el) => el.textContent === " etter",
      )!;
      variable.closest<HTMLElement>('[contenteditable="true"]')!.focus();
      const range = document.createRange();
      range.setStartBefore(variable);
      range.setEnd(after.firstChild!, " etter".length);
      getSelection()!.removeAllRanges();
      getSelection()!.addRange(range);
    });
    await expect.poll(() => page.evaluate(() => getSelection()?.toString())).toBe("2 000 kroner etter");

    await page.keyboard.type("X");
    await expect(cellElement).toHaveText("Før X");
  });
});

test.describe("LetterEditor mouse selection in lists made with the toolbar", () => {
  const items = ["Første punkt", "Andre punkt", "Tredje punkt"];

  for (const { name, button, list } of [
    { name: "bullet list", button: "bullet-list-button", list: "ul" },
    { name: "numbered list", button: "number-list-button", list: "ol" },
  ]) {
    test(`${name}: a drag up from the last item selects all items, and a click right of the text goes to its end`, async ({
      page,
    }) => {
      await setupBrevRoute(page, makeBrevResponse(editedLetter({ blocks: [paragraph([_literal("Innledning")])] })));
      await navigateToEditor(page);
      await page.locator(".editor").getByText("Innledning", { exact: true }).click();
      await page.keyboard.press("End");
      await page.keyboard.press("Enter");
      await page.getByTestId(button).click();
      for (const [index, text] of items.entries()) {
        if (index > 0) await page.keyboard.press("Enter");
        await page.keyboard.type(text);
      }

      const listItems = page.locator(`.editor-surface ${list} > li`);
      await expect(listItems).toHaveText(items);
      const last = (await listItems.last().boundingBox())!;
      const first = (await listItems.first().locator("[data-literal]").boundingBox())!;
      const from = { x: last.x + last.width / 2, y: last.y + last.height - 2 };
      const to = { x: first.x + 1, y: first.y + first.height / 2 };
      await page.mouse.move(from.x, from.y);
      await page.mouse.down();
      for (let step = 1; step <= 10; step++) {
        await page.mouse.move(from.x + ((to.x - from.x) * step) / 10, from.y + ((to.y - from.y) * step) / 10);
      }
      await page.mouse.up();
      await expect
        .poll(() => page.evaluate(() => globalThis.getSelection()?.toString().replaceAll(/\s+/g, " ").trim()))
        .toBe(items.join(" "));

      const second = (await listItems.nth(1).boundingBox())!;
      await page.mouse.click(second.x + second.width * 0.8, second.y + second.height / 2);
      await page.keyboard.type("!");
      await expect(listItems.nth(1)).toHaveText("Andre punkt!");
    });
  }
});

test.describe("LetterEditor text fields", () => {
  test.beforeEach(async ({ page }) => {
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [
            paragraph([
              _literal({ text: "Fyll inn fritekst", tags: [ElementTags.FRITEKST] }),
              _literal(" "),
              _variable("Variabelverdi"),
            ]),
            paragraph([_literal("Tom variabel: "), _variable(""), _literal(" slutt")]),
          ],
        }),
      ),
    );
    await navigateToEditor(page);
  });

  test("fritekst matches the blue design until replaced with ordinary text", async ({ page }) => {
    const placeholder = page.locator(".editor").getByText("Fyll inn fritekst", { exact: true });
    await expect(placeholder).toHaveCSS("color", "rgb(0, 91, 182)");
    await expect(placeholder).toHaveCSS("background-color", "rgb(227, 239, 247)");
    await expect(placeholder).toHaveCSS("font-weight", "600");
    await expect(placeholder).toHaveCSS("border-radius", "2px");
    await expect(placeholder).toHaveCSS("padding-inline-start", "2px");
    await expect(placeholder).toHaveCSS("text-decoration-line", "underline");
    await expect(placeholder).toHaveCSS("text-decoration-style", "solid");
    await expect(placeholder).toHaveCSS("text-decoration-thickness", "from-font");
    await expect(placeholder).toHaveCSS("text-underline-position", "from-font");

    await page.locator(".editor").getByText("Tom variabel:", { exact: true }).click();
    await placeholder.click();
    await expect.poll(() => page.evaluate(() => globalThis.getSelection()?.toString())).toBe("Fyll inn fritekst");
    await page.keyboard.type("Utfylt tekst");
    const filled = page.locator(".editor").getByText("Utfylt tekst", { exact: true });
    await expect(filled).toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
    await expect(filled).toHaveCSS("color", "rgb(32, 39, 51)");
    await expect(filled).toHaveCSS("font-weight", "400");
    await expect(filled).toHaveCSS("padding-inline-start", "0px");
    await expect(filled).toHaveCSS("text-decoration-line", "none");
  });

  test("arrowing into fritekst selects it, and the next arrow collapses without reselecting", async ({ page }) => {
    const selectionText = () => page.evaluate(() => globalThis.getSelection()?.toString());
    await page.locator(".editor").getByText("Tom variabel:", { exact: true }).click();
    await page.keyboard.press("Home");
    await page.keyboard.press("ArrowUp");
    await expect.poll(selectionText).toBe("Fyll inn fritekst");

    await page.keyboard.press("ArrowRight");
    await expect.poll(selectionText).toBe("");
    await page.keyboard.press("ArrowLeft");
    await page.waitForTimeout(50);
    expect(await selectionText()).toBe("");

    await page.keyboard.press("ArrowDown");
    await page.keyboard.press("ArrowUp");
    await expect.poll(selectionText).toBe("Fyll inn fritekst");
    await page.keyboard.type("Utfylt");
    await expect(page.locator(".editor .PARAGRAPH").first()).toHaveText("Utfylt Variabelverdi");
  });

  test("typing after clicking a variable inserts the text right after the variable", async ({ page }) => {
    await page.locator(".editor").getByText("Variabelverdi", { exact: true }).click();
    await page.keyboard.type("X");

    await expect(page.locator(".editor .PARAGRAPH").first()).toHaveText("Fyll inn fritekst VariabelverdiX");
    await expect(page.locator(".editor .PARAGRAPH").nth(1)).toHaveText("Tom variabel:  slutt");
  });

  test("variables match the gray design while retaining focus and empty-field behavior", async ({ page }, testInfo) => {
    const value = page.locator(".editor").getByText("Variabelverdi", { exact: true });
    await expect(value).toHaveCSS("background-color", "rgb(236, 237, 239)");
    await expect(value).toHaveCSS("color", "rgb(32, 39, 51)");
    await expect(value).toHaveCSS("font-weight", "400");
    await expect(value).toHaveCSS("outline-color", "rgb(111, 119, 133)");
    await expect(value).toHaveCSS("outline-style", "solid");
    await expect(value).toHaveCSS("outline-width", "1px");
    await expect(value).toHaveCSS("border-radius", "2px");
    await expect(value).toHaveCSS("padding-inline-start", "2px");

    const empty = page.locator(".editor .PARAGRAPH").nth(1).locator("[data-variable]");
    await expect(empty).toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
    await expect(empty).toHaveCSS("outline-style", "none");
    await expect(empty).toHaveCSS("padding-inline-start", "0px");

    const baselineBounds = await value.boundingBox();
    await value.click();
    await expect(value).toHaveCSS("outline-width", "2px");
    expect(await value.boundingBox()).toEqual(baselineBounds);
    await page.locator(".editor").getByText("Tom variabel:", { exact: true }).click();
    await expect(value).toHaveCSS("outline-color", "rgb(111, 119, 133)");
    await expect(value).toHaveCSS("outline-style", "solid");
    await expect(value).toHaveCSS("outline-width", "1px");
    await testInfo.attach("fritekst-and-variable-fields", {
      body: await page.screenshot({ fullPage: true }),
      contentType: "image/png",
    });
  });
});

test.describe("LetterEditor scrolling navigation", () => {
  const padded = (n: number) => String(n).padStart(2, "0");
  const paragraphText = (n: number) => `Avsnitt nummer ${n} [P${padded(n)}]`;
  // The literal that follows the manual line break must wrap over many lines. The reported jump
  // only happens when the caret enters a tall multi-line element at the edge of the visible area;
  // with a single-line literal the container never scrolls more than one line height.
  const beforeNewLine = `FOER-START ${"Tekst foran linjeskiftet som fyller ut linjen. ".repeat(4)}FOER-SLUTT`;
  const afterNewLine = `ETTER-START ${"Tekst etter linjeskiftet som fyller ut mange linjer. ".repeat(24)}ETTER-SLUTT`;
  const textWithManualLineBreak = `${beforeNewLine}${afterNewLine}`;

  const longLetter = editedLetter({
    title: {
      text: [makeLiteral(1, null, "Langt brev som ikke får plass på én skjerm")],
      deletedContent: [],
    },
    sakspart: baseSakspart(),
    blocks: [
      ...Array.from({ length: 40 }, (_, i) =>
        paragraph({
          id: 100 + i,
          content: [makeLiteral(1000 + i, 100 + i, paragraphText(i + 1))],
        }),
      ),
      paragraph({
        id: 160,
        content: [makeLiteral(1060, 160, textWithManualLineBreak)],
      }),
      ...Array.from({ length: 5 }, (_, i) =>
        paragraph({
          id: 161 + i,
          content: [makeLiteral(2000 + i, 161 + i, paragraphText(i + 41))],
        }),
      ),
    ],
    signatur: baseSignatur(),
  }) as EditedLetter;

  test.beforeEach(async ({ page }) => {
    await setupBrevRoute(page, makeBrevResponse(longLetter));
    await navigateToEditor(page);
  });

  test("ArrowDown keeps the caret and scrolls when the next line is below the visible area", async ({ page }) => {
    await page.getByText(paragraphText(1), { exact: true }).click();
    await assertCaret(page, "[P01]", 0);

    await move(page, "ArrowDown", 30);

    // The caret must survive the trip past the bottom edge of the visible area ...
    await assertCaret(page, "[P31]", 0);

    // ... and the editor must actually have scrolled to keep the caret visible
    const scrollTop = await page.locator(".editor").evaluate((el) => el.parentElement?.scrollTop ?? -1);
    expect(scrollTop).toBeGreaterThan(0);
  });

  test("ArrowUp keeps the caret and scrolls when the next line is above the visible area", async ({ page }) => {
    await page.getByText(paragraphText(35), { exact: true }).click();
    await assertCaret(page, "[P35]", 0);

    await move(page, "ArrowUp", 30);

    await assertCaret(page, "[P05]", 0);
  });

  /**
   * Walks the caret one line at a time and returns the largest single-step scroll movement,
   * together with the height of the visible area it happened in. Stops as soon as the caret has
   * entered `until`, so the walk is guaranteed to have covered the line break.
   */
  async function largestScrollJumpWhileWalking(page: Page, key: "ArrowDown" | "ArrowUp", until: string) {
    const scrollTop = () => page.locator(".editor").evaluate((element) => element.parentElement?.scrollTop ?? -1);
    const focusedText = () =>
      page.evaluate(() => {
        const sel = globalThis.getSelection();
        if (!sel || sel.rangeCount === 0) return "";
        const literal = (
          sel.anchorNode?.nodeType === Node.ELEMENT_NODE ? (sel.anchorNode as Element) : sel.anchorNode?.parentElement
        )?.closest<HTMLElement>("[data-literal]");
        return literal?.textContent ?? "";
      });
    const containerHeight = await page
      .locator(".editor")
      .evaluate((element) => element.parentElement?.clientHeight ?? -1);

    let largestJump = 0;
    let largestJumpStep = -1;
    let reachedTarget = false;
    // Generous upper bound; the walk normally ends much earlier, when the caret reaches `until`.
    const maxSteps = 60;

    for (let step = 0; step < maxSteps && !reachedTarget; step++) {
      const before = await scrollTop();
      await page.keyboard.press(key);
      await page.waitForTimeout(50);
      const jump = Math.abs((await scrollTop()) - before);

      if (jump > largestJump) {
        largestJump = jump;
        largestJumpStep = step;
      }
      reachedTarget = (await focusedText()) === until;
    }
    return { largestJump, largestJumpStep, containerHeight, reachedTarget };
  }

  // Moving the caret one line must never scroll more than a small fraction of the visible area.
  // The reported bug scrolls roughly half the visible height when the caret crosses the <br>,
  // because the browser re-centres the caret instead of following the edge line by line.
  for (const { key, startParagraph, until } of [
    { key: "ArrowDown" as const, startParagraph: 37, until: afterNewLine },
    { key: "ArrowUp" as const, startParagraph: 44, until: beforeNewLine },
  ]) {
    test(`${key} past a manual line break must not jump half a page`, async ({ page }) => {
      await page.setViewportSize({ width: 1200, height: 600 });
      await insertManualLineBreak(page, textWithManualLineBreak, beforeNewLine.length);

      await page.getByText(paragraphText(startParagraph), { exact: true }).click();

      const { largestJump, largestJumpStep, containerHeight, reachedTarget } = await largestScrollJumpWhileWalking(
        page,
        key,
        until,
      );

      // Without this the test could pass by never reaching the line break at all.
      expect(reachedTarget, `the ${key} walk never crossed the line break`).toBe(true);

      expect(
        largestJump,
        `largest ${key} scroll jump was ${largestJump}px at step ${largestJumpStep} of a ${containerHeight}px tall viewport`,
      ).toBeLessThan(containerHeight / 4);
    });
  }
});

test.describe("LetterEditor root-editable surface", () => {
  test.beforeEach(async ({ page }) => {
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [
            paragraph({
              id: 1,
              content: [makeLiteral(11, 1, "Copy me")],
            }),
            paragraph({
              id: 2,
              content: [
                makeLiteral(21, 2, "Beløpet er "),
                makeVariable(22, 2, "12 345 kr"),
                makeLiteral(23, 2, " per måned."),
              ],
            }),
            paragraph({
              id: 3,
              content: [makeLiteral(31, 3, "Siste avsnitt.")],
            }),
            paragraph({
              id: 4,
              content: [makeLiteral(41, 4, "First "), makeLiteral(42, 4, "Middle "), makeLiteral(43, 4, "Last")],
            }),
          ],
        }),
      ),
    );
    await navigateToEditor(page);
  });

  test("paragraph margins and side gutters are contentEditable and support right-click native paste", async ({
    page,
    context,
  }) => {
    const source = page.locator(".editor-surface > .PARAGRAPH").first().locator(":scope > [data-literal]");
    await copyText(page, source);

    const firstParagraph = page.locator(".editor-surface > .PARAGRAPH").nth(0);
    const secondParagraph = page.locator(".editor-surface > .PARAGRAPH").nth(1);
    const surfaceBox = await page.locator(".editor-surface").boundingBox();
    const firstBox = await firstParagraph.boundingBox();
    const secondBox = await secondParagraph.boundingBox();
    expect(surfaceBox && firstBox && secondBox).toBeTruthy();

    const marginPoint = {
      x: firstBox!.x + 40,
      y: Math.round((firstBox!.y + firstBox!.height + secondBox!.y) / 2),
    };
    const gutterPoint = {
      x: surfaceBox!.x + 12,
      y: Math.round(secondBox!.y + secondBox!.height / 2),
    };

    for (const pt of [marginPoint, gutterPoint]) {
      expect(
        await page.evaluate(({ x, y }) => {
          const el = document.elementFromPoint(x, y);
          return el instanceof HTMLElement && el.isContentEditable;
        }, pt),
      ).toBe(true);
    }

    await swallowNextPointerUp(page);
    await page.mouse.click(marginPoint.x, marginPoint.y, { button: "right" });
    await page.keyboard.press("Escape");
    await nativePaste(context, page);

    await expect(secondParagraph).toContainText("Copy me");
  });

  test("drag-selecting across literals and a non-editable variable supports typing replacement and single-step undo", async ({
    page,
  }) => {
    const secondParagraph = page.locator(".editor-surface > .PARAGRAPH").nth(1);
    const beforeVar = secondParagraph.locator("[data-literal]").nth(0);
    const afterVar = secondParagraph.locator("[data-literal]").nth(1);

    const startBox = await beforeVar.boundingBox();
    const endBox = await afterVar.boundingBox();
    expect(startBox && endBox).toBeTruthy();

    await page.mouse.move(startBox!.x + startBox!.width - 10, startBox!.y + startBox!.height / 2);
    await page.mouse.down();
    await page.mouse.move(endBox!.x + 25, endBox!.y + endBox!.height / 2, { steps: 5 });
    await page.mouse.up();

    const selected = await page.evaluate(() => globalThis.getSelection()?.toString() ?? "");
    expect(selected).toContain("12 345 kr");

    await page.keyboard.type("X");
    await expect(secondParagraph.locator("[data-variable]")).toHaveCount(0);
    await expect(secondParagraph).toContainText("X");

    await page.keyboard.press("ControlOrMeta+z");
    await expect(secondParagraph.locator("[data-variable]")).toHaveText("12 345 kr");
    await expect(secondParagraph).toHaveText("Beløpet er 12 345 kr per måned.");
  });

  test("IME composition inside the root surface reconciles into the model cleanly", async ({ page, context }) => {
    const target = page.locator(".editor-surface > .PARAGRAPH").nth(2).locator("[data-literal]");
    await target.click();
    await page.keyboard.press("End");

    const cdp = await context.newCDPSession(page);
    await cdp.send("Input.imeSetComposition", {
      text: " å",
      selectionStart: 2,
      selectionEnd: 2,
    });
    await cdp.send("Input.insertText", { text: " å" });
    await cdp.detach();

    await expect(target).toHaveText("Siste avsnitt. å");
  });

  test("model selection controls boundary typing and triple-click replacement", async ({ page }) => {
    const fourthParagraph = page.locator(".editor-surface > .PARAGRAPH").nth(3);
    const first = fourthParagraph.locator("[data-literal]").nth(0);
    const middle = fourthParagraph.locator("[data-literal]").nth(1);
    const last = fourthParagraph.locator("[data-literal]").nth(2);

    await setEditorFocus(page, { blockIndex: 3, contentIndex: 1, cursorPosition: 0 });
    await page.keyboard.type("X");
    await expect(first).toHaveText("First ");
    await expect(middle).toHaveText("XMiddle ");
    await expect(last).toHaveText("Last");

    await middle.click({ clickCount: 3 });
    await page.keyboard.type("Replaced ");
    await expect(first).toHaveText("First ");
    await expect(middle).toHaveText("Replaced ");
    await expect(last).toHaveText("Last");
  });

  test("preserves selection when drag-selecting from letter text and releasing inside signature or user info, while blank-space click still moves caret to end", async ({
    page,
  }) => {
    const titleLiteral = page.locator(".editor-surface .letter-title [data-literal]").first();
    const lastLiteral = page.locator(".editor-surface > .PARAGRAPH").last().locator("[data-literal]").last();
    const signature = page.getByTestId("brev-editor-saksbehandler").first();
    const userInfo = page.locator(".editor").getByText("Fødselsnummer:");

    const titleBox = await titleLiteral.boundingBox();
    const lastBox = await lastLiteral.boundingBox();
    const signatureBox = await signature.boundingBox();
    const userInfoBox = await userInfo.boundingBox();
    expect(titleBox && lastBox && signatureBox && userInfoBox).toBeTruthy();

    await page.mouse.move(titleBox!.x + 5, titleBox!.y + titleBox!.height / 2);
    await page.mouse.down();
    await page.mouse.move(signatureBox!.x + 15, signatureBox!.y + signatureBox!.height / 2, { steps: 10 });
    await page.mouse.up();

    const forwardSelected = await page.evaluate(() => globalThis.getSelection()?.toString() ?? "");
    expect(forwardSelected).toContain("Copy me");
    expect(forwardSelected).toContain("First Middle Last");

    await lastLiteral.click();
    await page.keyboard.press("End");

    await page.mouse.move(lastBox!.x + lastBox!.width - 2, lastBox!.y + lastBox!.height / 2);
    await page.mouse.down();
    await page.mouse.move(userInfoBox!.x + 15, userInfoBox!.y + userInfoBox!.height / 2, { steps: 10 });
    await page.mouse.up();

    const backwardSelected = await page.evaluate(() => globalThis.getSelection()?.toString() ?? "");
    expect(backwardSelected).toContain("Copy me");
    expect(backwardSelected).toContain("First Middle Last");

    const editorBox = await page.locator(".editor").boundingBox();
    expect(editorBox).toBeTruthy();
    await page.mouse.click(editorBox!.x + editorBox!.width / 2, editorBox!.y + editorBox!.height - 6);

    await expect.poll(() => page.evaluate(() => globalThis.getSelection()?.isCollapsed)).toBe(true);
    await page.keyboard.type("!");
    await expect(lastLiteral).toHaveText("Last!");
  });
});

test.describe("LetterEditor Tab between fritekst fields", () => {
  test("Tab scrolls the next fritekst into view", async ({ page }) => {
    await setupBrevRoute(
      page,
      makeBrevResponse(
        editedLetter({
          blocks: [
            paragraph([_literal({ text: "Første fritekst", tags: [ElementTags.FRITEKST] })]),
            ...Array.from({ length: 60 }, (_, index) => paragraph([_literal(`Avsnitt ${index + 1}`)])),
            paragraph([_literal({ text: "Andre fritekst", tags: [ElementTags.FRITEKST] })]),
          ],
        }),
      ),
    );
    await navigateToEditor(page);
    const next = page.locator(".editor-surface [data-literal]", { hasText: "Andre fritekst" });
    await expect(next).not.toBeInViewport();

    await page.locator(".editor-surface [data-literal]", { hasText: "Første fritekst" }).click();
    await page.keyboard.press("Tab");

    await expect.poll(() => page.evaluate(() => getSelection()?.toString())).toBe("Andre fritekst");
    await expect(next).toBeInViewport();
  });
});
