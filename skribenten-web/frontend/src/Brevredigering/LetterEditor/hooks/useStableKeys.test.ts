import { describe, expect, test } from "vitest";

import { reconcileKeys } from "./useStableKeys";

type Node = { id: number | null; type?: string; text?: string };

function createCounter() {
  let n = 0;
  return () => `k${n++}`;
}

describe("reconcileKeys", () => {
  test("keeps keys for id:null items when new id:null items are inserted or removed before them", () => {
    const nextKey = createCounter();
    const a: Node = { id: 1, text: "A" };
    const b: Node = { id: null, text: "B" };
    const c: Node = { id: null, text: "C" };
    const d: Node = { id: null, text: "D" };

    const initial = [a, b, c, d];
    const initialKeys = reconcileKeys([], [], initial, nextKey, { getId: (x) => x.id });

    const inserted: Node = { id: null, text: "Inserted" };
    const afterInsert = [a, b, inserted, c, d];
    const afterInsertKeys = reconcileKeys(initial, initialKeys, afterInsert, nextKey, { getId: (x) => x.id });

    expect(afterInsertKeys[0]).toBe(initialKeys[0]);
    expect(afterInsertKeys[1]).toBe(initialKeys[1]);
    expect(afterInsertKeys[3]).toBe(initialKeys[2]);
    expect(afterInsertKeys[4]).toBe(initialKeys[3]);
    expect(new Set(afterInsertKeys).size).toBe(afterInsertKeys.length);

    const afterDeleteTemplateBlock = [b, inserted, c, d];
    const afterDeleteKeys = reconcileKeys(afterInsert, afterInsertKeys, afterDeleteTemplateBlock, nextKey, {
      getId: (x) => x.id,
    });

    expect(afterDeleteKeys).toEqual(afterInsertKeys.slice(1));
  });

  test("keeps keys for following content when a table is inserted inside a block", () => {
    const nextKey = createCounter();
    const lit1: Node = { id: 10, type: "LITERAL", text: "Før" };
    const nl: Node = { id: null, type: "NEW_LINE" };
    const lit2: Node = { id: 11, type: "LITERAL", text: "Etter med feilstaving" };

    const initial = [lit1, nl, lit2];
    const initialKeys = reconcileKeys([], [], initial, nextKey, { getId: (x) => x.id, getType: (x) => x.type });

    const table: Node = { id: null, type: "TABLE" };
    const afterInsert = [lit1, table, nl, lit2];
    const afterInsertKeys = reconcileKeys(initial, initialKeys, afterInsert, nextKey, {
      getId: (x) => x.id,
      getType: (x) => x.type,
    });

    expect(afterInsertKeys[0]).toBe(initialKeys[0]);
    expect(afterInsertKeys[2]).toBe(initialKeys[1]);
    expect(afterInsertKeys[3]).toBe(initialKeys[2]);
    expect(new Set(afterInsertKeys).size).toBe(afterInsertKeys.length);
  });

  test("preserves keys for in-place edits and full JSON reloads (autosave)", () => {
    const nextKey = createCounter();
    const initial: Node[] = [
      { id: 1, type: "PARAGRAPH", text: "A" },
      { id: null, type: "PARAGRAPH", text: "B" },
      { id: 2, type: "PARAGRAPH", text: "C" },
      { id: null, type: "PARAGRAPH", text: "D" },
    ];
    const initialKeys = reconcileKeys([], [], initial, nextKey, { getId: (x) => x.id, getType: (x) => x.type });

    const editedInPlace: Node[] = [
      initial[0],
      { id: null, type: "PARAGRAPH", text: "B edited" },
      initial[2],
      initial[3],
    ];
    const editedKeys = reconcileKeys(initial, initialKeys, editedInPlace, nextKey, {
      getId: (x) => x.id,
      getType: (x) => x.type,
    });
    expect(editedKeys).toEqual(initialKeys);

    const reloadedFromBackend: Node[] = editedInPlace.map((item) => ({ ...item }));
    const reloadedKeys = reconcileKeys(editedInPlace, editedKeys, reloadedFromBackend, nextKey, {
      getId: (x) => x.id,
      getType: (x) => x.type,
    });
    expect(reloadedKeys).toEqual(editedKeys);
  });

  test("keeps keys unique when ids repeat and does not reuse a key across different types", () => {
    const nextKey = createCounter();
    const initial: Node[] = [
      { id: 2, type: "LITERAL" },
      { id: 2, type: "LITERAL" },
    ];
    const initialKeys = reconcileKeys([], [], initial, nextKey, { getId: (x) => x.id, getType: (x) => x.type });

    const replacedWithList: Node[] = [{ id: null, type: "ITEM_LIST" }, initial[1]];
    const nextKeys = reconcileKeys(initial, initialKeys, replacedWithList, nextKey, {
      getId: (x) => x.id,
      getType: (x) => x.type,
    });

    expect(nextKeys[0]).not.toBe(initialKeys[0]);
    expect(nextKeys[1]).toBe(initialKeys[1]);
    expect(new Set(nextKeys).size).toBe(nextKeys.length);
  });

  test("keeps keys for cloned id:null items shifted back on undo (Immer patch replay)", () => {
    const nextKey = createCounter();
    const beforeUndo: Node[] = [
      { id: 1, type: "PARAGRAPH", text: "Template" },
      { id: null, type: "PARAGRAPH", text: "Inserted" },
      { id: null, type: "PARAGRAPH", text: "User text below" },
    ];
    const keysBeforeUndo = reconcileKeys([], [], beforeUndo, nextKey, { getId: (x) => x.id, getType: (x) => x.type });

    const afterUndo: Node[] = [beforeUndo[0], { id: null, type: "PARAGRAPH", text: "User text below" }];
    const keysAfterUndo = reconcileKeys(beforeUndo, keysBeforeUndo, afterUndo, nextKey, {
      getId: (x) => x.id,
      getType: (x) => x.type,
    });

    expect(keysAfterUndo).toEqual([keysBeforeUndo[0], keysBeforeUndo[2]]);
  });

  test("keeps the surviving item's key when removing the first of two cloned duplicate-id items", () => {
    const nextKey = createCounter();
    const initial: Node[] = [
      { id: 2, type: "PARAGRAPH", text: "First edited" },
      { id: 2, type: "PARAGRAPH", text: "Second edited" },
    ];
    const initialKeys = reconcileKeys([], [], initial, nextKey, { getId: (x) => x.id, getType: (x) => x.type });

    const afterRemovingFirst: Node[] = [{ id: 2, type: "PARAGRAPH", text: "Second edited" }];
    const nextKeys = reconcileKeys(initial, initialKeys, afterRemovingFirst, nextKey, {
      getId: (x) => x.id,
      getType: (x) => x.type,
    });

    expect(nextKeys).toEqual([initialKeys[1]]);
  });
});
