import { type CDPSession, expect, type Page, test } from "@playwright/test";

import { type EditedLetter, FontType, type LiteralValue } from "~/types/brevbakerTypes";
import { editorInfo } from "~test/e2e/support/editorFixtures";
import { setupSakStubs } from "~test/e2e/support/helpers";
import { brevResponse, editedLetter } from "~test/support/brevFixtures";
import { literal as _literal, cell, item, itemList, paragraph, row, table } from "~test/support/letterEditorTestUtils";

/**
 * Native typing, dead keys/IME and spellcheck replacements must reach the model without changing history semantics.
 */

const bold = (text: string): LiteralValue => ({ ..._literal(text), fontType: FontType.BOLD });

const letter = editedLetter({
  title: { text: [_literal("Vedtak om kafe")], deletedContent: [] },
  blocks: [
    paragraph([_literal("Vi drar til kaf i morgen.")]),
    paragraph([_literal("Vi har motatt "), bold("soknaden"), _literal(" din.")]),
    paragraph([_literal("")]),
    paragraph([itemList({ items: [item(_literal("Punkt med kaf"))] })]),
    paragraph([
      table([cell(_literal("Sted")), cell(_literal("Tid"))], [row(cell(_literal("Kaf")), cell(_literal("Mandag")))]),
    ]),
  ],
}) as EditedLetter;

async function openEditor(page: Page) {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
  });

  await setupSakStubs(page);
  const response = brevResponse({ info: editorInfo(), redigertBrev: letter });
  await page.route("**/bff/skribenten-backend/sak/123456/brev/1**", (route) =>
    route.fulfill({ json: response, contentType: "application/json" }),
  );
  await page.goto("/saksnummer/123456/brev/1");
  await page.locator(".editor").waitFor({ state: "visible", timeout: 15_000 });
  return errors;
}

const literalSelector = ".editor [data-literal]";

/** Places the DOM caret, or a selection when `to` is given, in literals found by their text. */
async function select(page: Page, from: [text: string, offset: number], to?: [text: string, offset: number]) {
  await page.evaluate(
    ({ selector, from, to }) => {
      const find = (text: string) => {
        const literal = [...document.querySelectorAll<HTMLElement>(selector)].find((el) => el.textContent === text);
        if (!literal?.firstChild) throw new Error(`No literal with text "${text}"`);
        return literal;
      };
      const start = find(from[0]);
      start.closest<HTMLElement>('[contenteditable="true"]')!.focus();
      const range = document.createRange();
      range.setStart(start.firstChild!, from[1]);
      if (to) range.setEnd(find(to[0]).firstChild!, to[1]);
      else range.collapse(true);
      getSelection()!.removeAllRanges();
      getSelection()!.addRange(range);
    },
    { selector: literalSelector, from, to },
  );
  // Selection changes reach the model through the asynchronous selectionchange event.
  await page.waitForTimeout(50);
}

/** A dead key or IME: one or more composition updates, then the committed text. */
async function compose(cdp: CDPSession, updates: string[], committed: string) {
  for (const text of updates) {
    await cdp.send("Input.imeSetComposition", { text, selectionStart: text.length, selectionEnd: text.length });
  }
  await cdp.send("Input.insertText", { text: committed });
}

/** Fires the beforeinput event Chrome sends when a spellcheck suggestion or autocorrection is chosen. */
async function chooseSpellingSuggestion(
  page: Page,
  word: [text: string, start: number, end: number],
  replacement: string,
) {
  return page.evaluate(
    ({ selector, word, replacement }) => {
      const literal = [...document.querySelectorAll<HTMLElement>(selector)].find((el) => el.textContent === word[0])!;
      const dataTransfer = new DataTransfer();
      dataTransfer.setData("text/plain", replacement);
      const target = new StaticRange({
        startContainer: literal.firstChild!,
        startOffset: word[1],
        endContainer: literal.firstChild!,
        endOffset: word[2],
      });
      const event = new InputEvent("beforeinput", {
        inputType: "insertReplacementText",
        dataTransfer,
        targetRanges: [target],
        bubbles: true,
        cancelable: true,
      });
      literal.dispatchEvent(event);
      return event.defaultPrevented;
    },
    { selector: literalSelector, word, replacement },
  );
}

const blockTexts = (page: Page) =>
  page.evaluate(() =>
    [...document.querySelectorAll(".editor-surface > div")].map((block) =>
      (block.textContent ?? "").replaceAll(/[\u200B\u2060]/g, ""),
    ),
  );

async function observeInput(page: Page) {
  return page.getByRole("textbox", { name: "Brevinnhold" }).evaluateHandle((root) => {
    const events: { type: string; inputType: string; prevented: boolean; cancelable: boolean }[] = [];
    for (const type of ["beforeinput", "input"]) {
      root.addEventListener(type, (event) => {
        const input = event as InputEvent;
        events.push({
          type,
          inputType: input.inputType,
          prevented: input.defaultPrevented,
          cancelable: input.cancelable,
        });
      });
    }
    return events;
  });
}

test.describe("native input reaches the letter model", () => {
  test("native typing in titles, styled text, lists and tables is saved without replacing text nodes", async ({
    page,
  }) => {
    const errors = await openEditor(page);
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev**", (route) =>
      route.fulfill({ json: brevResponse({ info: editorInfo(), redigertBrev: route.request().postDataJSON() }) }),
    );
    const events = await observeInput(page);
    for (const text of ["Vedtak om kafe", "Vi drar til kaf i morgen.", "soknaden", "Punkt med kaf", "Sted", "Kaf"]) {
      const element = page.locator(literalSelector).filter({ hasText: new RegExp(`^${text.replaceAll(".", "\\.")}$`) });
      const node = await element.evaluateHandle((element) => element.firstChild);
      await select(page, [text, 2]);
      await page.keyboard.type("X");
      await expect(element).toHaveCount(0);
      expect(await node.evaluate((node) => node?.isConnected)).toBe(true);
      expect(await node.evaluate((node) => node?.textContent)).toBe(`${text.slice(0, 2)}X${text.slice(2)}`);
      await node.dispose();
    }
    const saved = await page.waitForRequest(
      (request) => request.url().includes("/redigertBrev") && request.method() === "PUT",
    );
    const document = saved.postDataJSON() as EditedLetter;
    expect(document.title.text[0]).toMatchObject({ editedText: "VeXdtak om kafe" });
    expect(document.blocks[0].content[0]).toMatchObject({ editedText: "ViX drar til kaf i morgen." });
    expect(document.blocks[1].content[1]).toMatchObject({ editedText: "soXknaden", fontType: FontType.BOLD });
    expect(document.blocks[3].content[0]).toMatchObject({
      items: [{ content: [{ editedText: "PuXnkt med kaf" }] }],
    });
    expect(document.blocks[4].content[0]).toMatchObject({
      header: { colSpec: [{ headerContent: { text: [{ editedText: "StXed" }] } }, {}] },
      rows: [{ cells: [{ text: [{ editedText: "KaXf" }] }, {}] }],
    });
    expect(await events.jsonValue()).toEqual(
      Array.from({ length: 6 }, () => [
        { type: "beforeinput", inputType: "insertText", prevented: false, cancelable: true },
        { type: "input", inputType: "insertText", prevented: false, cancelable: false },
      ]).flat(),
    );
    expect(errors).toEqual([]);
  });

  test("placeholder and range replacement fall back to the model before resuming native typing", async ({ page }) => {
    const errors = await openEditor(page);
    const events = await observeInput(page);
    const empty = page.locator(".editor-surface > .PARAGRAPH").nth(2);
    await empty.locator("[data-literal]").click();
    await page.keyboard.type("AB");
    await expect(empty).toHaveText("AB");
    await select(page, ["AB", 0], ["AB", 2]);
    await page.keyboard.type("XY");
    await expect(empty).toHaveText("XY");
    expect(
      (await events.jsonValue()).filter((event) => event.type === "beforeinput").map((event) => event.prevented),
    ).toEqual([true, false, true, false]);

    for (const [missingMethod, character] of [
      [false, "Z"],
      [true, "W"],
    ] as const) {
      await page.getByRole("textbox", { name: "Brevinnhold" }).evaluate((element, missingMethod) => {
        element.addEventListener(
          "beforeinput",
          (event) => {
            Object.defineProperty(event, "getTargetRanges", { value: missingMethod ? undefined : () => [] });
          },
          { capture: true, once: true },
        );
      }, missingMethod);
      await page.keyboard.type(character);
      expect((await events.jsonValue()).at(-1)).toMatchObject({ type: "beforeinput", prevented: true });
    }
    await expect(empty).toHaveText("XYZW");
    await page.keyboard.press("ControlOrMeta+z");
    await expect(empty).toHaveText("X");
    await page.keyboard.press("ControlOrMeta+Shift+z");
    await expect(empty).toHaveText("XYZW");
    expect(errors).toEqual([]);
  });

  test("an admitted insertion normalizes unexpected local text nodes without losing the edit or caret", async ({
    page,
  }) => {
    const errors = await openEditor(page);
    await select(page, ["Vi drar til kaf i morgen.", 3]);
    await page.getByRole("textbox", { name: "Brevinnhold" }).evaluate((root) => {
      root.addEventListener(
        "input",
        () => {
          const node = getSelection()!.focusNode as Text;
          node.splitText(1);
        },
        { capture: true, once: true },
      );
    });
    await page.keyboard.type("XY");
    const first = page.locator(".editor-surface > .PARAGRAPH").first().locator("[data-literal]");
    await expect(first).toHaveText("Vi XYdrar til kaf i morgen.");
    expect(await first.evaluate((element) => element.childNodes.length)).toBe(1);
    expect(await page.evaluate(() => getSelection()?.focusOffset)).toBe(5);
    await page.keyboard.press("ControlOrMeta+z");
    await expect(first).toHaveText("Vi drar til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("an earlier autosave response cannot overwrite subsequent native typing", async ({ page }) => {
    const errors = await openEditor(page);
    let releaseFirstSave = () => {};
    const firstSave = new Promise<void>((resolve) => {
      releaseFirstSave = resolve;
    });
    let saves = 0;
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev**", async (route) => {
      const document = route.request().postDataJSON() as EditedLetter;
      if (++saves === 1) await firstSave;
      await route.fulfill({ json: brevResponse({ info: editorInfo(), redigertBrev: document }) });
    });
    await select(page, ["Vi drar til kaf i morgen.", 3]);
    const firstRequest = page.waitForRequest(
      (request) => request.url().includes("/redigertBrev") && request.method() === "PUT",
    );
    await page.keyboard.type("A");
    expect((await firstRequest).postDataJSON().blocks[0].content[0].editedText).toBe("Vi Adrar til kaf i morgen.");
    await page.keyboard.type("BC");
    const secondRequest = page.waitForRequest(
      (request) => request.url().includes("/redigertBrev") && request.method() === "PUT",
    );
    releaseFirstSave();
    expect((await secondRequest).postDataJSON().blocks[0].content[0].editedText).toBe("Vi ABCdrar til kaf i morgen.");
    await expect(page.locator(".editor-surface > .PARAGRAPH").first()).toHaveText("Vi ABCdrar til kaf i morgen.");
    expect(await page.evaluate(() => getSelection()?.focusOffset)).toBe(6);
    expect(errors).toEqual([]);
  });

  test("browser history commands are blocked while app shortcuts and toolbar retain ownership", async ({ page }) => {
    const errors = await openEditor(page);
    const events = await observeInput(page);
    const host = page.getByRole("textbox", { name: "Brevinnhold" });
    const cdp = await page.context().newCDPSession(page);
    await select(page, ["Vi drar til kaf i morgen.", 3]);
    await page.keyboard.type("ABC");
    await select(page, ["soknaden", 0], ["soknaden", 8]);
    await page.keyboard.press("ControlOrMeta+b");
    const snapshot = async () => ({
      html: await host.innerHTML(),
      undo: await page.getByTestId("undo-button").isEnabled(),
      redo: await page.getByTestId("redo-button").isEnabled(),
    });
    const nativeHistoryDoesNothing = async () => {
      const before = await snapshot();
      for (const command of ["Undo", "Redo", "Undo"]) {
        await cdp.send("Input.dispatchKeyEvent", { type: "rawKeyDown", commands: [command] });
        expect(await snapshot()).toEqual(before);
      }
    };
    await nativeHistoryDoesNothing();
    await page.getByTestId("undo-button").click();
    await expect(host.locator("[data-font-type=BOLD]")).toHaveText("soknaden");
    await nativeHistoryDoesNothing();
    await page.keyboard.press("ControlOrMeta+z");
    await expect(host).not.toContainText("ABC");
    await nativeHistoryDoesNothing();
    await page.getByTestId("redo-button").click();
    await expect(host).toContainText("Vi ABCdrar");
    await nativeHistoryDoesNothing();
    await page.keyboard.press("ControlOrMeta+Shift+z");
    await expect(host.locator("[data-font-type=BOLD]")).toHaveCount(0);
    await page.keyboard.press("ControlOrMeta+z");
    await select(page, ["Vi ABCdrar til kaf i morgen.", 6]);
    await page.keyboard.type("Z");
    await expect(page.getByTestId("redo-button")).toBeDisabled();
    await nativeHistoryDoesNothing();
    const historyEvents = (await events.jsonValue()).filter((event) => event.inputType.startsWith("history"));
    expect(historyEvents.length).toBeGreaterThan(0);
    expect(historyEvents.every((event) => event.type === "beforeinput" && event.cancelable && event.prevented)).toBe(
      true,
    );
    expect(errors).toEqual([]);
    await cdp.detach();
  });

  test("native and model typing preserve rolling history groups and mixed-edit boundaries", async ({ context }) => {
    const results: unknown[][] = [];
    for (const native of [false, true]) {
      const page = await context.newPage();
      let now = 1_800_000_000_000;
      await page.clock.setFixedTime(now);
      const errors = await openEditor(page);
      if (!native) {
        await page.getByRole("textbox", { name: "Brevinnhold" }).evaluate((root) => {
          root.addEventListener(
            "beforeinput",
            (event) => {
              if ((event as InputEvent).inputType === "insertText") event.preventDefault();
            },
            { capture: true },
          );
        });
      }
      await select(page, ["Vi drar til kaf i morgen.", 3]);
      const snapshots: unknown[] = [];
      const capture = async () =>
        snapshots.push(
          await page.getByRole("textbox", { name: "Brevinnhold" }).evaluate((root) => ({
            html: root.innerHTML,
            offset: getSelection()?.focusOffset,
            selection: getSelection()?.toString(),
          })),
        );
      for (const [gap, key] of [
        [0, "A"],
        [999, "B"],
        [1000, "C"],
        [1001, "D"],
        [800, "E"],
        [800, "F"],
        [100, "Backspace"],
      ] as const) {
        now += gap;
        await page.clock.setFixedTime(now);
        await page.keyboard.press(key);
        await capture();
      }
      for (const key of [
        "ControlOrMeta+z",
        "ControlOrMeta+Shift+z",
        "ArrowLeft",
        "X",
        "Shift+ArrowLeft",
        "R",
        "ControlOrMeta+b",
        "Y",
        "End",
        "Enter",
        "N",
        "E",
        "W",
      ]) {
        await page.keyboard.press(key);
        await capture();
      }
      for (let i = 0; i < 9; i++) {
        await page.keyboard.press("ControlOrMeta+z");
        await capture();
      }
      for (let i = 0; i < 9; i++) {
        await page.keyboard.press("ControlOrMeta+Shift+z");
        await capture();
      }
      await page.keyboard.press("ControlOrMeta+z");
      await page.keyboard.type("Different");
      await expect(page.getByTestId("redo-button")).toBeDisabled();
      await capture();
      await page.keyboard.type("  end  <br>&nbsp;");
      await capture();
      await page.keyboard.insertText("🇳🇴👍🏽");
      await page.keyboard.press("Backspace");
      await capture();
      results.push(snapshots);
      expect(errors).toEqual([]);
      await page.close();
    }
    expect(results[1]).toEqual(results[0]);
  });

  test("ArrowLeft collapses a range at a paragraph start without moving into the title", async ({ page }) => {
    const errors = await openEditor(page);
    await select(page, ["Vi drar til kaf i morgen.", 0], ["Vi drar til kaf i morgen.", 7]);
    await page.keyboard.press("ArrowLeft");
    await page.keyboard.type("!");
    await expect(page.locator(".editor-surface > .PARAGRAPH").first()).toHaveText("!Vi drar til kaf i morgen.");
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Vedtak om kafe");
    expect(errors).toEqual([]);
  });

  test("Shift+Arrow selects across the title and body for replacement and undo", async ({ page }) => {
    const errors = await openEditor(page);
    const title = page.getByRole("heading", { level: 1 });
    const firstParagraph = page.locator(".editor-surface > .PARAGRAPH").first();
    await expect(page.locator('.editor [contenteditable="true"]')).toHaveCount(1);
    await select(page, ["Vi drar til kaf i morgen.", 1]);
    await page.keyboard.press("Shift+ArrowLeft");
    await page.keyboard.press("Shift+ArrowLeft");
    await page.keyboard.press("Shift+ArrowLeft");
    await expect.poll(() => page.evaluate(() => getSelection()?.toString().replace(/\s/g, ""))).toBe("eV");
    await page.keyboard.type("!");
    await expect(title).toHaveText("Vedtak om kaf!");
    await expect(firstParagraph).toHaveText("i drar til kaf i morgen.");
    await page.keyboard.press("ControlOrMeta+z");
    await expect(title).toHaveText("Vedtak om kafe");
    await expect(firstParagraph).toHaveText("Vi drar til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("cutting the title and body leaves an editable H1 for paste", async ({ page }) => {
    const errors = await openEditor(page);
    const title = page.getByRole("heading", { level: 1 });
    const host = page.getByRole("textbox", { name: "Brevinnhold" });
    await select(page, ["Vi drar til kaf i morgen.", 1]);
    await page.keyboard.press("ControlOrMeta+a");
    const copied = await host.evaluate((root) => {
      const clipboardData = new DataTransfer();
      root.dispatchEvent(new ClipboardEvent("cut", { bubbles: true, cancelable: true, clipboardData }));
      return clipboardData.getData("text/plain");
    });
    expect(copied).toMatch(/^Vedtak om kafe\nVi drar/);
    expect(copied).toContain("Mandag");
    await expect(title).toHaveText(/^[\u200B]*$/);
    await host.evaluate((root) => {
      const clipboardData = new DataTransfer();
      clipboardData.setData("text/plain", "Ny tittel\nNytt avsnitt");
      root.dispatchEvent(new ClipboardEvent("paste", { bubbles: true, cancelable: true, clipboardData }));
    });
    await expect(title).toHaveText("Ny tittel");
    await expect(host.getByText("Nytt avsnitt", { exact: true })).toBeVisible();
    await page.keyboard.press("ControlOrMeta+z");
    await page.keyboard.press("ControlOrMeta+z");
    await expect(title).toHaveText("Vedtak om kafe");
    await expect(host.getByRole("cell", { name: "Mandag" })).toBeVisible();
    expect(errors).toEqual([]);
  });

  test("Shift+Enter adds no line break in the letter title", async ({ page }) => {
    const errors = await openEditor(page);

    await select(page, ["Vedtak om kafe", "Vedtak".length]);
    await page.keyboard.press("Shift+Enter");
    await page.keyboard.type("Z");

    await expect(page.locator(".letter-title br")).toHaveCount(0);
    await expect(page.locator(".letter-title")).toHaveText("VedtakZ om kafe");
    expect(errors).toEqual([]);
  });

  test("a dead key in the middle of a word", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 15]);
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[0]).toBe("Vi drar til kaféZ i morgen.");
    expect(errors).toEqual([]);
  });

  test("a dead key at the start of a literal after another literal", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, [" din.", 0]);
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[1]).toBe("Vi har motatt soknadenéZ din.");
    expect(errors).toEqual([]);
  });

  test("a dead key in an empty paragraph", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await page.locator(".editor-surface > .PARAGRAPH").nth(2).locator("[data-literal]").click();
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[2]).toBe("éZ");
    expect(errors).toEqual([]);
  });

  test("a dead key replacing a selection within one literal", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3], ["Vi drar til kaf i morgen.", 7]);
    await compose(cdp, ["¨"], "ü");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[0]).toBe("Vi üZ til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("a cancelled composition over a selection leaves the selection", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3], ["Vi drar til kaf i morgen.", 7]);
    await cdp.send("Input.imeSetComposition", { text: "¨", selectionStart: 1, selectionEnd: 1 });
    await cdp.send("Input.imeSetComposition", { text: "", selectionStart: 0, selectionEnd: 0 });
    await expect.poll(async () => (await blockTexts(page))[0]).toBe("Vi drar til kaf i morgen.");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[0]).toBe("Vi Z til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("a dead key replacing a selection across literals", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi har motatt ", 7], [" din.", 1]);
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[1]).toBe("Vi har éZdin.");
    expect(errors).toEqual([]);
  });

  test("a dead key in a list item and in a table cell", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Punkt med kaf", 13]);
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");
    await select(page, ["Kaf", 3]);
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");

    const texts = await blockTexts(page);
    expect(texts[3]).toBe("Punkt med kaféZ");
    expect(texts[4]).toContain("KaféZ");
    expect(errors).toEqual([]);
  });

  test("a dead key in the letter title", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vedtak om kafe", 13]);
    await compose(cdp, ["´"], "é");
    await page.keyboard.type("Z");

    await expect(page.locator(".letter-title")).toHaveText("Vedtak om kaféZe");
    expect(errors).toEqual([]);
  });

  test("a multi-step IME composition", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3]);
    await compose(cdp, ["k", "か", "かf", "かふ"], "カフェ");
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[0]).toBe("Vi カフェZdrar til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("the text being composed stays visible until the composition ends", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3]);
    for (const text of ["k", "か", "かf", "かふ"]) {
      await cdp.send("Input.imeSetComposition", { text, selectionStart: text.length, selectionEnd: text.length });
      // Let selection changes and any re-render run, as they would between key presses.
      await page.waitForTimeout(100);
      expect((await blockTexts(page))[0]).toBe(`Vi ${text}drar til kaf i morgen.`);
    }
    await cdp.send("Input.insertText", { text: "カフェ" });

    expect((await blockTexts(page))[0]).toBe("Vi カフェdrar til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("an autosave during a composition doesn't move the caret or change the text being composed", async ({
    page,
  }) => {
    const errors = await openEditor(page);
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev**", (route) =>
      route.fulfill({
        json: brevResponse({ info: editorInfo(), redigertBrev: route.request().postDataJSON() }),
        contentType: "application/json",
      }),
    );
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3]);
    await page.keyboard.type("x");
    const autosave = page.waitForResponse(
      (response) => response.url().includes("/redigertBrev") && response.request().method() === "PUT",
      { timeout: 15_000 },
    );
    await cdp.send("Input.imeSetComposition", { text: "かふ", selectionStart: 2, selectionEnd: 2 });
    await autosave;
    await page.waitForTimeout(300);
    expect((await blockTexts(page))[0]).toBe("Vi xかふdrar til kaf i morgen.");

    await cdp.send("Input.insertText", { text: "カフェ" });
    await page.keyboard.type("Z");

    expect((await blockTexts(page))[0]).toBe("Vi xカフェZdrar til kaf i morgen.");
    expect(errors).toEqual([]);
  });

  test("the model caret stays where the composition started until it is committed", async ({ page }) => {
    const errors = await openEditor(page);
    await page.goto("/saksnummer/123456/brev/1?debug=true");
    await page.locator(".editor").waitFor({ state: "visible", timeout: 15_000 });
    const modelFocus = page.locator("[data-debug-panel-stats] > div").filter({ hasText: "FOCUS:" });
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3]);
    for (const text of ["k", "か", "かふ"]) {
      await cdp.send("Input.imeSetComposition", { text, selectionStart: text.length, selectionEnd: text.length });
      await page.waitForTimeout(100);
      await expect(modelFocus).toContainText("cursorPosition: 3");
    }
    await cdp.send("Input.insertText", { text: "カフェ" });

    await expect(modelFocus).toContainText("cursorPosition: 6");
    expect(errors).toEqual([]);
  });

  test("Enter that commits a composition doesn't split the paragraph", async ({ page }) => {
    const errors = await openEditor(page);
    const cdp = await page.context().newCDPSession(page);

    await select(page, ["Vi drar til kaf i morgen.", 3]);
    await cdp.send("Input.imeSetComposition", { text: "かふ", selectionStart: 2, selectionEnd: 2 });
    await page.waitForTimeout(100);
    // An IME sends the Enter that commits the composition as a composing key event.
    await page.evaluate(() => {
      const target = getSelection()!.anchorNode!.parentElement!;
      const init = { key: "Enter", isComposing: true, keyCode: 229, bubbles: true, cancelable: true };
      target.dispatchEvent(new KeyboardEvent("keydown", init));
    });
    await cdp.send("Input.insertText", { text: "カフェ" });
    await page.keyboard.type("Z");

    const texts = await blockTexts(page);
    expect(texts[0]).toBe("Vi カフェZdrar til kaf i morgen.");
    expect(texts[1]).toBe("Vi har motatt soknaden din.");
    expect(errors).toEqual([]);
  });

  test("a spellcheck suggestion replaces the misspelled word in the model", async ({ page }) => {
    const errors = await openEditor(page);

    // The caret is elsewhere: the correction applies to the word the browser targets, not to the caret.
    await select(page, [" din.", 5]);
    expect(await chooseSpellingSuggestion(page, ["Vi har motatt ", 7, 13], "mottatt")).toBe(true);
    await expect.poll(() => blockTexts(page).then((texts) => texts[1])).toBe("Vi har mottatt soknaden din.");

    await page.keyboard.type("Z");
    expect((await blockTexts(page))[1]).toBe("Vi har mottattZ soknaden din.");
    expect(errors).toEqual([]);
  });

  test("a spellcheck suggestion in bold text keeps the bold", async ({ page }) => {
    const errors = await openEditor(page);

    await select(page, ["soknaden", 8]);
    expect(await chooseSpellingSuggestion(page, ["soknaden", 0, 8], "søknaden")).toBe(true);
    await expect(page.locator(".editor [data-font-type=BOLD]")).toHaveText("søknaden");

    await page.keyboard.type("Z");
    await expect(page.locator(".editor [data-font-type=BOLD]")).toHaveText("søknadenZ");
    expect(errors).toEqual([]);
  });

  test("Backspace and Delete remove a whole flag or emoji, not half of it", async ({ page }) => {
    const errors = await openEditor(page);
    const paragraph = page.locator(".editor-surface > .PARAGRAPH").first();
    await select(page, ["Vi drar til kaf i morgen.", 2]);
    await page.keyboard.insertText("🇳🇴👍🏽🇸🇪");

    await page.keyboard.press("Backspace");
    await expect(paragraph).toHaveText("Vi🇳🇴👍🏽 drar til kaf i morgen.");
    await page.keyboard.press("ArrowLeft");
    await page.keyboard.press("ArrowLeft");
    await page.keyboard.press("Delete");
    await expect(paragraph).toHaveText("Vi👍🏽 drar til kaf i morgen.");
    await page.keyboard.press("Delete");
    await expect(paragraph).toHaveText("Vi drar til kaf i morgen.");

    await page.keyboard.type("!");
    await expect(paragraph).toHaveText("Vi! drar til kaf i morgen.");
    expect(errors).toEqual([]);
  });
});
