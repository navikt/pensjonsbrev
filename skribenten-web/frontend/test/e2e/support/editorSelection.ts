import { expect, type Page } from "@playwright/test";

type TextPosition = readonly [text: string, offset: number];

/** Place a caret or range in the letter and wait for the editor to process the native selection change. */
export async function selectEditorRange(page: Page, from: TextPosition, to: TextPosition = from) {
  const editor = page.getByRole("textbox", { name: "Brevinnhold" });
  await expect(editor).toBeEditable();
  await expect(async () => {
    const held = await editor.evaluate(
      async (root, { from, to }) => {
        const find = (text: string) =>
          [...root.querySelectorAll("[data-literal]")].find((literal) => literal.textContent === text)?.firstChild;
        const start = find(from[0]);
        const end = find(to[0]);
        if (!start || !end) return false;

        root.focus();
        const changed = new Promise<boolean>((resolve) => {
          const listener = new AbortController();
          const timeout = setTimeout(() => {
            listener.abort();
            resolve(false);
          }, 500);
          document.addEventListener(
            "selectionchange",
            () =>
              requestAnimationFrame(() => {
                clearTimeout(timeout);
                resolve(true);
              }),
            { once: true, signal: listener.signal },
          );
        });
        const range = document.createRange();
        range.setStart(start, from[1]);
        range.setEnd(end, to[1]);
        const selection = getSelection()!;
        selection.removeAllRanges();
        selection.addRange(range);

        if (!(await changed)) return false;
        const current = selection.rangeCount ? selection.getRangeAt(0) : undefined;
        return (
          document.activeElement === root &&
          current?.startContainer === find(from[0]) &&
          current?.startOffset === from[1] &&
          current?.endContainer === find(to[0]) &&
          current?.endOffset === to[1]
        );
      },
      { from, to },
    );
    // A late render can restore the old caret before selectionchange has reached the editor.
    expect(held, `Selection from ${JSON.stringify(from)} to ${JSON.stringify(to)} did not settle`).toBe(true);
  }).toPass({ timeout: 5_000 });
}
