import fs from "node:fs";
import path from "node:path";

import { expect, type Locator, type Page, test } from "@playwright/test";
import { formatISO } from "date-fns";

import { AUTOSAVE_TIMER, SAKSBEHANDLERVALG_TIMER } from "~/components/ManagedLetterEditor/autosave_timer";
import { type BrevResponse, type OppdaterBrevRequest } from "~/types/brev";
import { setupSakStubs } from "~test/e2e/support/helpers";

const fixturesDir = path.resolve("test/e2e/fixtures");
const brev = JSON.parse(fs.readFileSync(path.join(fixturesDir, "brevResponse.json"), "utf-8"));
const orienteringOmSaksbehandlingstidResponse = JSON.parse(
  fs.readFileSync(path.join(fixturesDir, "orienteringOmSaksbehandlingstidResponse.json"), "utf-8"),
);
const orienteringOmSaksbehandlingstidResponseMedSoknadOversendesTilUtlandet = JSON.parse(
  fs.readFileSync(
    path.join(fixturesDir, "orienteringOmSaksbehandlingstidResponseMedSoknadOversendesTilUtlandet.json"),
    "utf-8",
  ),
);
for (const response of [
  brev,
  orienteringOmSaksbehandlingstidResponse,
  orienteringOmSaksbehandlingstidResponseMedSoknadOversendesTilUtlandet,
]) {
  response.info.saksId = 123456;
}

const pauseTime = new Date("2026-01-01T12:00:00Z");

async function openEditorWithClock(page: Page, field: Locator, url = "/saksnummer/123456/brev/1") {
  await page.clock.install({ time: new Date("2026-01-01T11:59:00Z") });
  await page.goto(url);
  await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
  await expect(field).toBeEnabled();
}

async function openEditorWithPausedClock(page: Page, field: Locator, url?: string) {
  await openEditorWithClock(page, field, url);
  await page.clock.pauseAt(pauseTime);
}

test.describe("autolagring", () => {
  const hurtiglagreTidspunkt = formatISO(new Date());

  test.beforeEach(async ({ page }) => {
    await setupSakStubs(page);

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: brev }),
    );

    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => route.fulfill({ path: "test/e2e/fixtures/modelSpecification.json", contentType: "application/json" }),
    );
  });

  test("lagrer endring av tekst-felt automatisk", async ({ page }) => {
    let capturedBody: Record<string, unknown> | undefined;

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      async (route) => {
        if (route.request().method() === "PUT") {
          capturedBody = route.request().postDataJSON();
          await route.fulfill({
            json: {
              ...brev,
              saksbehandlerValg: capturedBody?.saksbehandlerValg,
              info: { ...brev.info, sistredigert: hurtiglagreTidspunkt },
            },
          });
        } else {
          await route.fallback();
        }
      },
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();

    await expect(page.getByLabel("Ytelse")).toBeVisible();

    const saved = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );
    await page.getByLabel("Ytelse").fill("Supplerende stønad");
    await saved;

    expect(capturedBody).toBeDefined();
    expect((capturedBody as Record<string, unknown>).saksbehandlerValg).toMatchObject({
      ytelse: "Supplerende stønad",
      land: "Spania",
      svartidUker: "10",
    });

    await expect(page.getByText("Lagret")).toBeVisible();
  });

  test("angrer og gjør om regenerert brevtekst fra saksbehandlervalg", async ({ page }) => {
    const oppdatertBrev = JSON.parse(JSON.stringify(brev));
    oppdatertBrev.redigertBrev.blocks[0].content[3].text = "Supplerende stønad";
    oppdatertBrev.saksbehandlerValg = {
      ...brev.saksbehandlerValg,
      ytelse: "Supplerende stønad",
    };
    oppdatertBrev.info.sistredigert = hurtiglagreTidspunkt;

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      async (route) => {
        if (route.request().method() === "PUT") {
          await route.fulfill({ json: oppdatertBrev });
        } else {
          await route.fallback();
        }
      },
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();
    await expect(page.locator("span", { hasText: "alderspensjon" })).toBeVisible();

    await expect(page.getByLabel("Ytelse")).toBeVisible();

    const savePromise = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );
    await page.getByLabel("Ytelse").fill("Supplerende stønad");
    await savePromise;

    await expect(page.locator("span", { hasText: "Supplerende stønad" })).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad");

    await page.getByRole("button", { name: "Angre (Undo)" }).click();
    await expect(page.locator("span", { hasText: "alderspensjon" })).toBeVisible();
    await expect(page.locator("span", { hasText: "Supplerende stønad" })).not.toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("alderspensjon");

    await page.getByRole("button", { name: "Gjør om (Redo)" }).click();
    await expect(page.locator("span", { hasText: "Supplerende stønad" })).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad");
  });

  for (const undoMethod of ["button", "keyboard"] as const) {
    test(`angrer og gjør om et radiovalg med ${undoMethod}`, async ({ page }) => {
      const brevUtenRadiovalg = structuredClone(brev);
      delete brevUtenRadiovalg.saksbehandlerValg.ettEllerIngenAvMangeAlternativer;
      const oppdatertBrev = structuredClone(brevUtenRadiovalg);
      oppdatertBrev.redigertBrev.blocks[0].content[3].text = "Valgt tekst";
      oppdatertBrev.saksbehandlerValg = {
        ...brevUtenRadiovalg.saksbehandlerValg,
        ettEllerIngenAvMangeAlternativer: "RULLEKAKE",
      };

      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
        route.fulfill({ json: brevUtenRadiovalg }),
      );
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", (route) =>
        route.request().method() === "PUT" ? route.fulfill({ json: oppdatertBrev }) : route.fallback(),
      );
      await page.goto("/saksnummer/123456/brev/1");

      const radio = page.getByRole("radio", { name: "Rullekake", exact: true });
      await expect(radio).not.toBeChecked();
      await radio.check();
      await expect(page.locator("span", { hasText: "Valgt tekst" })).toBeVisible();
      await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeEnabled();

      if (undoMethod === "button") {
        await page.getByRole("button", { name: "Angre (Undo)" }).click();
      } else {
        await page.locator(".editor-surface").focus();
        const isMac = await page.evaluate(() => /Mac|iPod|iPad/.test(navigator.userAgent));
        await page.keyboard.press(isMac ? "Meta+z" : "Control+z");
      }
      await expect(page.locator("span", { hasText: "alderspensjon" })).toBeVisible();
      await expect(radio).not.toBeChecked();

      await page.getByRole("button", { name: "Gjør om (Redo)" }).click();
      await expect(page.locator("span", { hasText: "Valgt tekst" })).toBeVisible();
      await expect(radio).toBeChecked();
    });
  }

  test("autolagrer når tekstfelt tømmes", async ({ page }) => {
    let capturedBody: Record<string, unknown> | undefined;

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      async (route) => {
        if (route.request().method() === "PUT") {
          capturedBody = route.request().postDataJSON();
          await route.fulfill({
            json: {
              ...brev,
              saksbehandlerValg: capturedBody?.saksbehandlerValg,
              info: { ...brev.info, sistredigert: hurtiglagreTidspunkt },
            },
          });
        } else {
          await route.fallback();
        }
      },
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.locator("span", { hasText: "Spania" })).toBeVisible();

    const saved = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );
    await page.getByLabel("Land").fill("");
    await saved;

    expect(capturedBody).toBeDefined();
    expect((capturedBody as Record<string, unknown>).saksbehandlerValg).toMatchObject({
      ytelse: "alderspensjon",
      land: null,
      svartidUker: "10",
    });
  });

  test("nullstiller feilmelding fra forrige lagring når ny autolagring lykkes", async ({ page }) => {
    const lagringer: OppdaterBrevRequest[] = [];
    let tekstlagringer = 0;
    const secondSaveGate = Promise.withResolvers<void>();

    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", async (route) => {
      if (route.request().method() !== "PUT") return route.fallback();

      tekstlagringer++;
      return route.fulfill({
        json: {
          ...brev,
          redigertBrev: route.request().postDataJSON(),
          info: { ...brev.info, sistredigert: hurtiglagreTidspunkt },
        },
      });
    });

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      async (route) => {
        if (route.request().method() !== "PUT") return route.fallback();

        const body: OppdaterBrevRequest = route.request().postDataJSON();
        lagringer.push(body);
        if (lagringer.length === 1) {
          return route.fulfill({
            status: 422,
            json: { reason: "FritekstFelterUredigert" },
          });
        }

        await secondSaveGate.promise;
        return route.fulfill({
          json: {
            ...brev,
            redigertBrev: body.redigertBrev,
            saksbehandlerValg: body.saksbehandlerValg,
            info: { ...brev.info, sistredigert: hurtiglagreTidspunkt },
          },
        });
      },
    );

    const ytelse = page.getByLabel("Ytelse");
    await openEditorWithClock(page, ytelse);

    const failedSavePromise = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );
    await ytelse.fill("Supplerende stønad");
    await failedSavePromise;

    await expect(page.getByText(/Klarte ikke lagre/)).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad");
    expect(lagringer).toHaveLength(1);

    const retrySavePromise = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );
    // Samme mislykkede revisjon forsøkes ikke igjen uten en ny endring.
    await page.clock.fastForward(AUTOSAVE_TIMER);
    expect(lagringer).toHaveLength(1);
    await ytelse.fill("Supplerende stønad A");
    await expect.poll(() => lagringer.length).toBe(2);
    await expect(page.getByText("Lagrer...", { exact: true })).toBeVisible();
    await expect(page.getByText(/Klarte ikke lagre/)).toBeHidden();

    secondSaveGate.resolve();
    await retrySavePromise;

    await expect(page.getByText("Lagret")).toBeVisible();
    await expect(page.getByText(/Klarte ikke lagre/)).toBeHidden();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad A");
    await page.clock.fastForward(AUTOSAVE_TIMER);
    expect(lagringer).toHaveLength(2);
    expect(lagringer.map((request) => request.saksbehandlerValg.ytelse)).toEqual([
      "Supplerende stønad",
      "Supplerende stønad A",
    ]);
    expect(tekstlagringer).toBe(0);

    await page.getByRole("button", { name: "Angre (Undo)" }).click();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad");
    await page.getByRole("button", { name: "Gjør om (Redo)" }).click();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad A");
  });

  test("angre gjenoppretter markøren der teksten ble limt inn etter en mislykket valglagring", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", (route) =>
      route.fulfill({ status: 422, json: { reason: "FritekstFelterUredigert" } }),
    );
    const rullekake = page.getByRole("radio", { name: "Rullekake", exact: true });
    await openEditorWithPausedClock(page, rullekake);
    await rullekake.check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText(/Klarte ikke lagre/)).toBeVisible();

    const text = page.locator("[data-literal-index]", { hasText: "Dersom vi trenger flere opplysninger" });
    await text.click();
    await text.press("Home");
    await text.pressSequentially("X");
    const beforePaste = await text.evaluate((element) => element.textContent);
    await text.evaluate((element) => {
      globalThis.getSelection()!.collapse(element.firstChild, element.textContent!.length);
      const clipboardData = new DataTransfer();
      clipboardData.setData("text/html", "<p>Linje én</p><p>Linje to</p>");
      element.dispatchEvent(new ClipboardEvent("paste", { bubbles: true, cancelable: true, clipboardData }));
    });
    const pastedLine = page.locator("[data-literal-index]", { hasText: "Linje to" });
    await expect(pastedLine).toBeVisible();

    await page.getByRole("button", { name: "Angre (Undo)" }).click();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    // The letter is one editable root, which is editable again once the undo is done.
    await expect(page.locator(".editor-surface")).toHaveAttribute("contenteditable", "true");
    await expect(text).toHaveText(beforePaste);
    await expect(pastedLine).toHaveCount(0);
    await expect
      .poll(() =>
        text.evaluate((element) => {
          const selection = globalThis.getSelection();
          return element.contains(selection?.focusNode ?? null) ? selection?.focusOffset : null;
        }),
      )
      .toBe(beforePaste.length);
  });

  test("native typing keeps rolling snapshot history groups while a template merge is pending", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", (route) =>
      route.fulfill({ status: 422, json: { reason: "FritekstFelterUredigert" } }),
    );
    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    await page.clock.install();
    await page.clock.pauseAt(new Date());
    await page.getByRole("radio", { name: "Rullekake", exact: true }).check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText(/Klarte ikke lagre/)).toBeVisible();

    const text = page.locator("[data-literal-index]", { hasText: "Dersom vi trenger flere opplysninger" });
    const original = (await text.textContent())!;
    await text.click();
    await page.keyboard.press("Home");
    for (const [gap, character] of [
      [0, "A"],
      [999, "B"],
      [1000, "C"],
      [1001, "D"],
      [800, "E"],
      [800, "F"],
    ] as const) {
      await page.clock.runFor(gap);
      await page.keyboard.type(character);
    }
    await expect(text).toHaveText(`ABCDEF${original}`);
    for (const [shortcut, prefixes] of [
      ["ControlOrMeta+z", ["ABC", "AB", ""]],
      ["ControlOrMeta+Shift+z", ["AB", "ABC", "ABCDEF"]],
    ] as const) {
      for (const prefix of prefixes) {
        await page.keyboard.press(shortcut);
        await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
        await expect(page.locator(".editor-surface")).toHaveAttribute("contenteditable", "true");
        await expect(text).toHaveText(`${prefix}${original}`);
        expect(await page.evaluate(() => getSelection()?.focusOffset)).toBe(prefix.length);
      }
    }
  });

  test("ny tekstendring lagrer siste gyldige valg uten å nullstille nyere skjemaverdier", async ({ page }) => {
    const lagringer: OppdaterBrevRequest[] = [];
    let tekstlagringer = 0;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", (route) => {
      if (route.request().method() !== "PUT") return route.fallback();
      const body: OppdaterBrevRequest = route.request().postDataJSON();
      lagringer.push(body);
      return lagringer.length === 1
        ? route.fulfill({ status: 422, json: { reason: "FritekstFelterUredigert" } })
        : route.fulfill({ json: { ...brev, ...body } });
    });
    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=false", (route) => {
      if (route.request().method() !== "PUT") return route.fallback();
      tekstlagringer++;
      return route.fulfill({ json: { ...brev, redigertBrev: route.request().postDataJSON() } });
    });

    const ytelse = page.getByLabel("Ytelse");
    await openEditorWithClock(page, ytelse);
    const failedSave = page.waitForResponse((response) => response.status() === 422);
    await ytelse.fill("Supplerende stønad");
    await failedSave;
    await expect(page.getByText(/Klarte ikke lagre/)).toBeVisible();

    await page.clock.pauseAt(pauseTime);
    await page.getByRole("textbox", { name: "Underskrift" }).fill("Ny underskrift");
    // Nye feltendringer utsetter skjemalagringen, men ikke autolagringen av underskriften.
    await page.clock.runFor(2000);
    await page.getByLabel("Ytelse").fill("Supplerende stønad A");
    await page.clock.runFor(2000);
    await page.getByLabel("Ytelse").fill("Supplerende stønad B");

    const textSave = page.waitForResponse((response) =>
      response.url().endsWith("/sak/123456/brev/1?frigiReservasjon=false"),
    );
    await page.clock.runFor(1000);
    await textSave;
    expect(tekstlagringer).toBe(0);
    expect(lagringer).toHaveLength(2);
    expect(lagringer[1].saksbehandlerValg.ytelse).toBe("Supplerende stønad");
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad B");

    const formSave = page.waitForResponse((response) =>
      response.url().endsWith("/sak/123456/brev/1?frigiReservasjon=false"),
    );
    await page.clock.resume();
    await formSave;
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Supplerende stønad B");
    await expect(page.getByRole("textbox", { name: "Underskrift" })).toHaveValue("Ny underskrift");
    expect(lagringer).toHaveLength(3);
    expect(lagringer[2].saksbehandlerValg.ytelse).toBe("Supplerende stønad B");
    expect(lagringer[2].redigertBrev.signatur.saksbehandlerNavn).toBe("Ny underskrift");
  });

  test("autolagrer signatur", async ({ page }) => {
    let autoSaveCount = 0;
    let capturedBody: Record<string, unknown> | undefined;

    await page.route("**/bff/skribenten-backend/brev/1/redigertBrev?frigiReservasjon=*", async (route) => {
      if (route.request().method() === "PUT") {
        autoSaveCount++;
        capturedBody = route.request().postDataJSON();
        await route.fulfill({
          json: {
            ...brev,
            redigertBrev: capturedBody,
            info: { ...brev.info, sistredigert: hurtiglagreTidspunkt },
          },
        });
      } else {
        await route.fallback();
      }
    });

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();
    await expect(page.getByTestId("brev-editor-saksbehandler")).toContainText("Sak S. Behandler");

    const saved = page.waitForResponse(
      (resp) => resp.url().includes("/brev/1/redigertBrev") && resp.request().method() === "PUT",
    );
    await page.getByLabel("Underskrift").fill("Min nye underskrift");

    await expect(page.getByTestId("brev-editor-saksbehandler")).toContainText("Min nye underskrift");
    await saved;

    expect(autoSaveCount).toBe(1);
    expect(capturedBody).toBeDefined();
    expect((capturedBody as Record<string, Record<string, unknown>>).signatur.saksbehandlerNavn).toContain(
      "Min nye underskrift",
    );

    await expect(page.getByTestId("brev-editor-saksbehandler")).toContainText("Min nye underskrift");
  });

  test("autolagring av boolean felter", async ({ page }) => {
    await page.route(
      "**/bff/skribenten-backend/brevmal/UT_ORIENTERING_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) =>
        route.fulfill({
          path: "test/e2e/fixtures/modelSpecificationOrienteringOmSaksbehandlingstid.json",
          contentType: "application/json",
        }),
    );

    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({
        json: orienteringOmSaksbehandlingstidResponse,
      }),
    );

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      async (route) => {
        if (route.request().method() === "PUT") {
          await route.fulfill({
            json: orienteringOmSaksbehandlingstidResponseMedSoknadOversendesTilUtlandet,
          });
        } else {
          await route.fallback();
        }
      },
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Søknaden din vil også bli oversendt utlandet fordi")).toHaveCount(0);

    const responsePromise = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );

    await page.getByRole("checkbox", { name: /oversendes til utlandet/i }).click({ force: true });

    await responsePromise;

    await expect(page.getByText("Søknaden din vil også bli oversendt utlandet fordi")).toBeVisible();
  });

  test("tekstvalg som setter inn tekst plasserer markøren på slutten av teksten og scroller den fram", async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1200, height: 500 });
    await page.route(
      "**/bff/skribenten-backend/brevmal/UT_ORIENTERING_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) =>
        route.fulfill({
          path: "test/e2e/fixtures/modelSpecificationOrienteringOmSaksbehandlingstid.json",
          contentType: "application/json",
        }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: orienteringOmSaksbehandlingstidResponse }),
    );
    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      (route) =>
        route.request().method() === "PUT"
          ? route.fulfill({ json: orienteringOmSaksbehandlingstidResponseMedSoknadOversendesTilUtlandet })
          : route.fallback(),
    );

    await page.goto("/saksnummer/123456/brev/1");
    await page.locator(".editor").waitFor();
    await page.getByRole("checkbox", { name: /oversendes til utlandet/i }).click({ force: true });

    const inserted = page.locator(".inserted-flash-text");
    await expect(inserted).toContainText("Søknaden din vil også bli oversendt utlandet fordi");
    await expect(page.locator(".editor-surface")).toBeFocused();
    await expect
      .poll(() =>
        page.evaluate(() => {
          const selection = getSelection();
          const literal = selection?.anchorNode?.parentElement?.closest(".inserted-flash-text");
          return selection?.isCollapsed && literal ? selection.anchorOffset === literal.textContent?.length : false;
        }),
      )
      .toBe(true);
    await expect
      .poll(() =>
        page.evaluate(() => {
          const caret = getSelection()!.getRangeAt(0).getBoundingClientRect();
          let container = document.querySelector(".editor")?.parentElement ?? null;
          while (container && !/auto|scroll/.test(getComputedStyle(container).overflowY)) {
            container = container.parentElement;
          }
          const visible = container!.getBoundingClientRect();
          return container!.scrollTop > 0 && caret.top >= visible.top && caret.bottom <= visible.bottom;
        }),
      )
      .toBe(true);
  });

  test("deaktiverer undo/redo mens tekstvalg lagres", async ({ page }) => {
    let saveResolve: (() => void) | undefined;

    const oppdatertBrev = JSON.parse(JSON.stringify(brev));
    oppdatertBrev.redigertBrev.blocks[0].content[3].text = "Supplerende stønad";
    oppdatertBrev.saksbehandlerValg = { ...brev.saksbehandlerValg, ytelse: "Supplerende stønad" };
    oppdatertBrev.info.sistredigert = hurtiglagreTidspunkt;

    const oppdatertBrev2 = JSON.parse(JSON.stringify(oppdatertBrev));
    oppdatertBrev2.redigertBrev.blocks[0].content[3].text = "Uføretrygd";
    oppdatertBrev2.saksbehandlerValg = { ...brev.saksbehandlerValg, ytelse: "Uføretrygd" };

    let saveCount = 0;

    await page.route(
      (url: URL) => url.pathname.includes("/sak/123456/brev/1") && url.search.includes("frigiReservasjon"),
      async (route) => {
        if (route.request().method() !== "PUT") return route.fallback();
        saveCount++;
        if (saveCount === 1) {
          await route.fulfill({ json: oppdatertBrev });
        } else {
          await new Promise<void>((resolve) => {
            saveResolve = resolve;
          });
          await route.fulfill({ json: oppdatertBrev2 });
        }
      },
    );

    await page.goto("/saksnummer/123456/brev/1");
    await expect(page.getByText("Lagret")).toBeVisible();

    await expect(page.getByLabel("Ytelse")).toBeVisible();

    const firstSavePromise = page.waitForResponse(
      (resp) =>
        resp.url().includes("/sak/123456/brev/1") &&
        resp.url().includes("frigiReservasjon") &&
        resp.request().method() === "PUT",
    );
    await page.getByLabel("Ytelse").fill("Supplerende stønad");
    await firstSavePromise;

    await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeEnabled();

    await page.getByLabel("Ytelse").fill("Uføretrygd");

    await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeDisabled();
    await expect(page.getByRole("button", { name: "Gjør om (Redo)" })).toBeDisabled();

    // Valget lagres først etter debouncen, så vent til forespørselen faktisk er sendt.
    await expect.poll(() => saveResolve).toBeDefined();
    saveResolve?.();

    await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeEnabled();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Uføretrygd");
  });

  test("debouncer boolean og enum sammen og beholder nyere valg og uferdig overstyring", async ({ page }) => {
    const specification = JSON.parse(fs.readFileSync(path.join(fixturesDir, "modelSpecification.json"), "utf-8"));
    specification.types[
      "no.nav.pensjon.brev.api.model.maler.redigerbar.InformasjonOmSaksbehandlingstidDto.SaksbehandlerValg"
    ].ekstraTekstvalg = { type: "scalar", nullable: true, kind: "BOOLEAN", displayText: "Ekstra tekstvalg" };
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => route.fulfill({ json: specification }),
    );
    const requests: OppdaterBrevRequest[] = [];
    const first = Promise.withResolvers<void>();
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", async (route) => {
      const request: OppdaterBrevRequest = route.request().postDataJSON();
      requests.push(request);
      if (requests.length === 1) await first.promise;
      await route.fulfill({ json: { ...brev, ...request } });
    });
    const ekstraTekstvalg = page.getByRole("checkbox", { name: "Ekstra tekstvalg" });
    await openEditorWithPausedClock(page, ekstraTekstvalg);
    await ekstraTekstvalg.check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER - 1);
    expect(requests).toHaveLength(0);
    await page.getByRole("radio", { name: "Rullekake", exact: true }).check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER - 1);
    expect(requests).toHaveLength(0);
    await page.getByRole("radio", { name: "Ostekake", exact: true }).check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect.poll(() => requests.length).toBe(1);
    await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeDisabled();
    await page.getByRole("radio", { name: "Gulrotkake", exact: true }).check();
    await page.getByLabel("Ytelse").fill("Ny ytelse");
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    expect(requests).toHaveLength(1);
    first.resolve();
    await expect.poll(() => requests.length).toBe(2);
    await expect(page.getByLabel("Ytelse")).toHaveValue("Ny ytelse");
    expect(requests.map((request) => request.saksbehandlerValg.ettEllerIngenAvMangeAlternativer)).toEqual([
      "OSTEKAKE",
      "GULROTKAKE",
    ]);
    expect(requests.every((request) => request.saksbehandlerValg.ekstraTekstvalg === true)).toBe(true);
    expect(requests[1].saksbehandlerValg.ytelse).toBe("alderspensjon");
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    await expect(page.getByLabel("Ytelse")).toHaveValue("Ny ytelse");
    await page.clock.resume();
    await expect.poll(() => requests.length).toBe(3);
    expect(requests[2].saksbehandlerValg.ytelse).toBe("Ny ytelse");
  });

  test("Fortsett lagrer ventende tekstvalg før reservasjonen frigis", async ({ page }) => {
    const requests: { frigiReservasjon: string | null; body: OppdaterBrevRequest }[] = [];
    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && url.searchParams.has("frigiReservasjon"),
      async (route) => {
        if (route.request().method() !== "PUT") return route.fallback();
        const url = new URL(route.request().url());
        const body: OppdaterBrevRequest = route.request().postDataJSON();
        requests.push({ frigiReservasjon: url.searchParams.get("frigiReservasjon"), body });
        await route.fulfill({ json: { ...brev, ...body } });
      },
    );
    const rullekake = page.getByRole("radio", { name: "Rullekake", exact: true });
    await openEditorWithPausedClock(page, rullekake);
    await rullekake.check();
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page).toHaveURL(/brevbehandler/, { timeout: 20_000 });
    await page.clock.runFor(AUTOSAVE_TIMER + SAKSBEHANDLERVALG_TIMER);

    expect(requests).toHaveLength(2);
    expect(requests[0].frigiReservasjon).toBe("false");
    expect(requests[0].body.saksbehandlerValg.ettEllerIngenAvMangeAlternativer).toBe("RULLEKAKE");
    expect(requests[1].frigiReservasjon).toBe("true");
    expect(requests[1].body.saksbehandlerValg.ettEllerIngenAvMangeAlternativer).toBe("RULLEKAKE");
  });

  test("Fortsett varsler om fritekst som tekstvalget legger til før debouncen", async ({ page }) => {
    const specification = JSON.parse(fs.readFileSync(path.join(fixturesDir, "modelSpecification.json"), "utf-8"));
    specification.types[
      "no.nav.pensjon.brev.api.model.maler.redigerbar.InformasjonOmSaksbehandlingstidDto.SaksbehandlerValg"
    ].ekstraTekstvalg = { type: "scalar", nullable: true, kind: "BOOLEAN", displayText: "Ekstra tekstvalg" };
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => route.fulfill({ json: specification }),
    );

    const requests: { frigiReservasjon: string | null; body: OppdaterBrevRequest }[] = [];
    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && url.searchParams.has("frigiReservasjon"),
      async (route) => {
        if (route.request().method() !== "PUT") return route.fallback();
        const url = new URL(route.request().url());
        const body: OppdaterBrevRequest = route.request().postDataJSON();
        requests.push({ frigiReservasjon: url.searchParams.get("frigiReservasjon"), body });
        const response: BrevResponse = { ...structuredClone(brev), ...body };
        if (body.saksbehandlerValg.ekstraTekstvalg) {
          const firstLiteral = response.redigertBrev.blocks[0].content.find((content) => content.type === "LITERAL");
          if (firstLiteral?.type !== "LITERAL") throw new Error("Expected a literal in the fixture");
          response.redigertBrev.blocks[0].content.push({
            ...firstLiteral,
            id: 987_654_321,
            text: "Fritekst lagt til av tekstvalget",
            editedText: null,
            tags: ["FRITEKST"],
          });
        }
        await route.fulfill({ json: response });
      },
    );

    const ekstraTekstvalg = page.getByRole("checkbox", { name: "Ekstra tekstvalg" });
    await openEditorWithPausedClock(page, ekstraTekstvalg);
    await ekstraTekstvalg.check();
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();

    await expect(page.getByRole("heading", { name: "Du må fylle ut 1 fritekstfelt" })).toBeVisible();
    expect(requests).toHaveLength(1);
    expect(requests[0].frigiReservasjon).toBe("false");
    expect(requests[0].body.saksbehandlerValg.ekstraTekstvalg).toBe(true);
    await expect(page.getByText("Fritekst lagt til av tekstvalget")).toBeVisible();
  });

  test("angrer hvert enumvalg selv om bare siste verdi ble sendt til backend", async ({ page }) => {
    const requests: OppdaterBrevRequest[] = [];
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", async (route) => {
      const request: OppdaterBrevRequest = route.request().postDataJSON();
      requests.push(request);
      const response = structuredClone(brev);
      response.saksbehandlerValg = request.saksbehandlerValg;
      response.redigertBrev = request.redigertBrev;
      response.redigertBrev.blocks[0].content[3].text =
        request.saksbehandlerValg.ettEllerIngenAvMangeAlternativer ?? "alderspensjon";
      await route.fulfill({ json: response });
    });
    const rullekake = page.getByRole("radio", { name: "Rullekake", exact: true });
    await openEditorWithPausedClock(page, rullekake);
    await rullekake.check();
    await page.getByRole("radio", { name: "Ostekake", exact: true }).check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    expect(requests).toHaveLength(1);
    await page.getByRole("button", { name: "Angre (Undo)" }).click();
    await expect(page.getByRole("radio", { name: "Rullekake", exact: true })).toBeChecked();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText("RULLEKAKE", { exact: true })).toBeVisible();
    expect(requests).toHaveLength(2);
    await page.getByRole("button", { name: "Gjør om (Redo)" }).click();
    await expect(page.getByRole("radio", { name: "Ostekake", exact: true })).toBeChecked();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText("OSTEKAKE", { exact: true })).toBeVisible();
  });

  test("oppdaterer bare feil for valg som gjenopprettes med redo", async ({ page }) => {
    const specification = JSON.parse(fs.readFileSync(path.join(fixturesDir, "modelSpecification.json"), "utf-8"));
    const valgType = specification.types[specification.letterModelTypeName].saksbehandlerValg.typeName;
    specification.types[valgType].annetValg = {
      ...specification.types[valgType].ettEllerIngenAvMangeAlternativer,
      displayText: "Et annet valg",
    };
    const startBrev = structuredClone(brev);
    delete startBrev.saksbehandlerValg.ettEllerIngenAvMangeAlternativer;
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?reserver=true", (route) =>
      route.fulfill({ json: startBrev }),
    );
    await page.route(
      "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
      (route) => route.fulfill({ json: specification }),
    );
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", (route) =>
      route.fulfill({ json: { ...startBrev, ...route.request().postDataJSON() } }),
    );

    const førsteValg = page.getByRole("radiogroup", { name: "Kanskje ta stilling til" });
    const andreValg = page.getByRole("radiogroup", { name: "Et annet valg" });
    const rullekake = førsteValg.getByRole("radio", { name: "Rullekake", exact: true });
    await openEditorWithPausedClock(page, rullekake);

    await rullekake.check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    await page.getByRole("button", { name: "Angre (Undo)" }).click();
    await expect(rullekake).not.toBeChecked();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect(page.getByText("Lagret", { exact: true })).toBeVisible();

    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.getByRole("button", { name: "Bli her", exact: true }).click();
    await expect(førsteValg.getByText("Obligatorisk: du må velge et alternativ")).toBeVisible();
    await expect(andreValg.getByText("Obligatorisk: du må velge et alternativ")).toBeVisible();

    await page.getByRole("button", { name: "Gjør om (Redo)" }).click();
    await expect(rullekake).toBeChecked();
    await expect(førsteValg.getByText("Obligatorisk: du må velge et alternativ")).toHaveCount(0);
    await expect(andreValg.getByText("Obligatorisk: du må velge et alternativ")).toBeVisible();
  });

  test("bevarer teksthistorikk før, mellom og etter valg", async ({ page }) => {
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", async (route) => {
      const request: OppdaterBrevRequest = route.request().postDataJSON();
      const response = structuredClone(brev);
      response.saksbehandlerValg = request.saksbehandlerValg;
      response.redigertBrev = request.redigertBrev;
      response.redigertBrev.blocks[0].content[3].text =
        request.saksbehandlerValg.ettEllerIngenAvMangeAlternativer ?? "alderspensjon";
      await route.fulfill({ json: response });
    });
    await openEditorWithPausedClock(page, page.getByRole("radio", { name: "Rullekake", exact: true }));
    const text = page.getByText("Dersom vi trenger flere opplysninger", { exact: false });
    const typeAtEnd = async (suffix: string) => {
      await text.click();
      await page.locator(":focus").press("End");
      await page.locator(":focus").pressSequentially(suffix);
    };
    const mergeChoice = async () => {
      await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
      await expect(page.getByText("Lagret", { exact: true })).toBeVisible();
    };

    await typeAtEnd(" FØR");
    await page.getByRole("radio", { name: "Rullekake", exact: true }).check();
    await mergeChoice();
    await typeAtEnd(" MELLOM");
    await page.getByRole("radio", { name: "Ostekake", exact: true }).check();
    await mergeChoice();
    await typeAtEnd(" ETTER");

    const undo = page.getByRole("button", { name: "Angre (Undo)" });
    await undo.click();
    await expect(text).not.toContainText("ETTER");
    await expect(text).toContainText("MELLOM");
    await undo.click();
    await expect(page.getByRole("radio", { name: "Rullekake", exact: true })).toBeChecked();
    await mergeChoice();
    await undo.click();
    await expect(text).not.toContainText("MELLOM");
    await expect(text).toContainText("FØR");
    await undo.click();
    await mergeChoice();
    await undo.click();
    await expect(text).not.toContainText("FØR");

    const redo = page.getByRole("button", { name: "Gjør om (Redo)" });
    for (let i = 0; i < 5; i++) {
      await redo.click();
      if (i % 2 === 1) await mergeChoice();
    }
    await expect(text).toContainText("FØR");
    await expect(text).toContainText("MELLOM");
    await expect(text).toContainText("ETTER");
  });

  for (const activation of ["mouse", "mouse-label", "keyboard"] as const) {
    test(`bevarer markøren etter tekstvalg med ${activation} og flytter bare fokus ved museklikk`, async ({ page }) => {
      const specification = JSON.parse(fs.readFileSync(path.join(fixturesDir, "modelSpecification.json"), "utf-8"));
      specification.types[
        "no.nav.pensjon.brev.api.model.maler.redigerbar.InformasjonOmSaksbehandlingstidDto.SaksbehandlerValg"
      ].ekstraTekstvalg = { type: "scalar", nullable: true, kind: "BOOLEAN", displayText: "Ekstra tekstvalg" };
      await page.route(
        "**/bff/skribenten-backend/brevmal/INFORMASJON_OM_SAKSBEHANDLINGSTID/modelSpecification",
        (route) => route.fulfill({ json: specification }),
      );
      const svar = Promise.withResolvers<void>();
      await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", async (route) => {
        const request: OppdaterBrevRequest = route.request().postDataJSON();
        const response = { ...structuredClone(brev), ...request };
        // Å slå av et valg gir ingen utheving. Flettingen flytter avsnittet der markøren sto.
        if (request.saksbehandlerValg.ekstraTekstvalg === false) {
          await svar.promise;
          response.redigertBrev.blocks.splice(1, 1);
        }
        await route.fulfill({ json: response });
      });
      const ekstraTekstvalg = page.getByRole("checkbox", { name: "Ekstra tekstvalg" });
      await openEditorWithPausedClock(page, ekstraTekstvalg, "/saksnummer/123456/brev/1?debug=true");
      await ekstraTekstvalg.check();
      await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
      await expect(page.getByText("Lagret", { exact: true })).toBeVisible();

      const fjernetAvsnitt = page.locator(".editor-surface").getByText("Saksbehandlingstiden vår er vanligvis");
      const text = page.locator("[data-literal-index]", { hasText: "flere opplysninger fra deg" });
      // The letter is one editable root: it is frozen and focused as a whole, with the caret in a literal.
      const editor = page.locator(".editor-surface");
      await expect(fjernetAvsnitt).toBeVisible();
      await text.click();
      await page.keyboard.press("Home");
      await page.keyboard.press("ArrowRight");
      await page.keyboard.press("ArrowRight");
      const caretOffset = await text.evaluate((element) => {
        const selection = globalThis.getSelection();
        if (!selection?.isCollapsed || !element.contains(selection.anchorNode)) return -1;
        return selection.anchorOffset;
      });
      expect(caretOffset).toBeGreaterThan(0);

      if (activation === "mouse") {
        await ekstraTekstvalg.uncheck();
      } else if (activation === "mouse-label") {
        await page.getByText("Ekstra tekstvalg", { exact: true }).click();
      } else {
        await ekstraTekstvalg.focus();
        await page.keyboard.press("Space");
      }
      await expect(ekstraTekstvalg).not.toBeChecked();
      await expect(editor).toHaveAttribute("contenteditable", "false");
      await expect(page.getByRole("button", { name: "Angre (Undo)" })).toBeDisabled();

      await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
      await expect(editor).toHaveAttribute("contenteditable", "false");
      svar.resolve();
      await expect(fjernetAvsnitt).toHaveCount(0);
      await expect(editor).toHaveAttribute("contenteditable", "true");
      if (activation === "keyboard") {
        await expect(ekstraTekstvalg).toBeFocused();
      }
      await expect(page.locator("[data-debug-panel-stats]")).toContainText(
        new RegExp(`FOCUS:\\s*block: 1\\s*content: 0\\s*cursorPosition: ${caretOffset}(?!\\d)`),
      );

      const remappedText = page.locator('[data-literal-index=\'{"blockIndex":1,"contentIndex":0}\']');
      if (activation === "keyboard") {
        for (let tab = 0; tab < 30; tab++) {
          await page.keyboard.press("Tab");
          if (await editor.evaluate((element) => element === document.activeElement)) break;
        }
      }
      await expect(editor).toBeFocused();
      expect(
        await remappedText.evaluate((element) => {
          const selection = globalThis.getSelection();
          return element.contains(selection?.anchorNode ?? null) ? selection?.anchorOffset : -1;
        }),
      ).toBe(caretOffset);
      await page.keyboard.type(" FOKUS");

      await expect(remappedText).toContainText("FOKUS");
    });
  }

  test("tilbakestilling av malen fjerner en feltfeil og lar brukeren lagre og gå videre", async ({ page }) => {
    const requests: { frigiReservasjon: string | null; body: OppdaterBrevRequest }[] = [];
    await page.route(
      (url) => url.pathname.endsWith("/sak/123456/brev/1") && url.searchParams.has("frigiReservasjon"),
      async (route) => {
        const body: OppdaterBrevRequest = route.request().postDataJSON();
        requests.push({ frigiReservasjon: new URL(route.request().url()).searchParams.get("frigiReservasjon"), body });
        await route.fulfill({ json: { ...brev, ...body } });
      },
    );
    await page.route("**/bff/skribenten-backend/brev/1/tilbakestill", (route) => route.fulfill({ json: brev }));
    const svartid = page.getByLabel("Svartid uker");
    await openEditorWithPausedClock(page, svartid);
    await svartid.fill("abc");
    await expect(page.getByText("Må være et tall")).toBeVisible();
    await page.getByTestId("tilbakestill-mal-button").click();
    await page.getByRole("button", { name: "Ja, tilbakestill malen" }).click();
    await expect(svartid).toHaveValue("10");
    await expect(page.getByText("Må være et tall")).toHaveCount(0);

    await page.getByRole("radio", { name: "Rullekake", exact: true }).check();
    await page.clock.runFor(SAKSBEHANDLERVALG_TIMER);
    await expect.poll(() => requests.length).toBe(1);
    expect(requests[0].body.saksbehandlerValg.svartidUker).toBe("10");
    expect(requests[0].body.saksbehandlerValg.ettEllerIngenAvMangeAlternativer).toBe("RULLEKAKE");
    await page.getByRole("button", { name: "Fortsett", exact: true }).click();
    await expect(page).toHaveURL(/brevbehandler/, { timeout: 20_000 });
    expect(requests.at(-1)?.frigiReservasjon).toBe("true");
  });

  test("tilbakestilling av malen forkaster verdier som venter på feltets debounce", async ({ page }) => {
    const requests: OppdaterBrevRequest[] = [];
    await page.route("**/bff/skribenten-backend/sak/123456/brev/1?frigiReservasjon=false", async (route) => {
      requests.push(route.request().postDataJSON());
      await route.fulfill({ json: brev });
    });
    await page.route("**/bff/skribenten-backend/brev/1/tilbakestill", (route) => route.fulfill({ json: brev }));
    const ytelse = page.getByLabel("Ytelse");
    await openEditorWithPausedClock(page, ytelse);
    await ytelse.fill("Supplerende stønad");
    await page.getByTestId("tilbakestill-mal-button").click();
    await page.getByText("Ja, tilbakestill malen").click();

    await expect(ytelse).toHaveValue("alderspensjon");
    await page.clock.runFor(AUTOSAVE_TIMER + SAKSBEHANDLERVALG_TIMER);
    await expect(ytelse).toHaveValue("alderspensjon");
    expect(requests).toHaveLength(0);
  });
});
