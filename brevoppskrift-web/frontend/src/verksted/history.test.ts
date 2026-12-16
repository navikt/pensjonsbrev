import { describe, expect, it } from "vitest";

import { createHistory, pushHistory, redo, undo } from "./history";

describe("history", () => {
  it("coalesces typing but separates fields and clears redo after a new edit", () => {
    let history = pushHistory(createHistory(""), "H", "title");
    history = pushHistory(history, "Hei", "title");
    history = pushHistory(history, "Hei!", "paragraph");
    expect(undo(history).present).toBe("Hei");
    expect(undo(undo(history)).present).toBe("");
    expect(redo(undo(history)).present).toBe("Hei!");
    history = pushHistory(undo(history), "Hallo", "title");
    expect(redo(history).present).toBe("Hallo");
    expect(history.future).toEqual([]);
  });

  it("bounds history and preserves no-op changes", () => {
    let history = createHistory(0);
    for (let next = 1; next <= 250; next++) history = pushHistory(history, next);
    expect(history.past).toHaveLength(200);
    for (let step = 0; step < 201; step++) history = undo(history);
    expect(history.present).toBe(50);
    expect(pushHistory(history, 50)).toBe(history);
    for (let step = 0; step < 201; step++) history = redo(history);
    expect(history.present).toBe(250);
  });
});
