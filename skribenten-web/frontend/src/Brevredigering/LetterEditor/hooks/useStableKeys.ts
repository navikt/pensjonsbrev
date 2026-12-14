import { isEqual } from "lodash";
import { useRef } from "react";

type KeyOptions<T> = {
  getId?: (item: T) => number | null | undefined;
  getType?: (item: T) => string | undefined;
};

/**
 * Keeps React keys attached to surviving items when siblings are inserted, removed, or edited, so unchanged DOM text
 * nodes are reused rather than rewritten (which drops Chrome's spelling marks).
 */
export function reconcileKeys<T>(
  prevItems: readonly T[],
  prevKeys: readonly string[],
  nextItems: readonly T[],
  createKey: () => string,
  options?: KeyOptions<T>,
): string[] {
  const result = new Array<string | undefined>(nextItems.length);
  const usedPrev = new Array<boolean>(prevItems.length).fill(false);

  const prevByRef = new Map<T, number[]>();
  for (let i = 0; i < prevItems.length; i++) {
    const indices = prevByRef.get(prevItems[i]);
    if (indices) {
      indices.push(i);
    } else {
      prevByRef.set(prevItems[i], [i]);
    }
  }
  for (let i = 0; i < nextItems.length; i++) {
    const indices = prevByRef.get(nextItems[i]);
    if (indices && indices.length > 0) {
      const prevIndex = indices.shift()!;
      usedPrev[prevIndex] = true;
      result[i] = prevKeys[prevIndex];
    }
  }

  if (options?.getId) {
    const idKey = (item: T): string | null => {
      const id = options.getId?.(item);
      if (id == null) return null;
      return options.getType ? `${options.getType(item) ?? ""}:${id}` : String(id);
    };

    const prevById = new Map<string, number[]>();
    for (let i = 0; i < prevItems.length; i++) {
      if (usedPrev[i]) continue;
      const key = idKey(prevItems[i]);
      if (key == null) continue;
      const indices = prevById.get(key);
      if (indices) {
        indices.push(i);
      } else {
        prevById.set(key, [i]);
      }
    }
    for (let i = 0; i < nextItems.length; i++) {
      if (result[i] !== undefined) continue;
      const key = idKey(nextItems[i]);
      if (key == null) continue;
      const indices = prevById.get(key);
      if (indices && indices.length > 0) {
        const prevIndex = indices.shift()!;
        usedPrev[prevIndex] = true;
        result[i] = prevKeys[prevIndex];
      }
    }
  }

  for (let i = 0; i < nextItems.length; i++) {
    if (result[i] !== undefined) continue;
    if (i < prevItems.length && !usedPrev[i] && isEqual(prevItems[i], nextItems[i])) {
      usedPrev[i] = true;
      result[i] = prevKeys[i];
    }
  }

  for (let i = 0; i < nextItems.length; i++) {
    if (result[i] !== undefined) continue;
    for (let j = 0; j < prevItems.length; j++) {
      if (usedPrev[j]) continue;
      if (isEqual(prevItems[j], nextItems[i])) {
        usedPrev[j] = true;
        result[i] = prevKeys[j];
        break;
      }
    }
  }

  for (let i = 0; i < nextItems.length; i++) {
    if (result[i] !== undefined) continue;
    if (i < prevItems.length && !usedPrev[i]) {
      if (!options?.getType || options.getType(prevItems[i]) === options.getType(nextItems[i])) {
        usedPrev[i] = true;
        result[i] = prevKeys[i];
      }
    }
  }

  for (let i = 0; i < nextItems.length; i++) {
    if (result[i] === undefined) {
      result[i] = createKey();
    }
  }

  return result as string[];
}

export function useStableKeys<T>(items: readonly T[], options?: KeyOptions<T>): readonly string[] {
  const stateRef = useRef<{ items: readonly T[]; keys: readonly string[]; nextId: number }>({
    items: [],
    keys: [],
    nextId: 0,
  });

  if (stateRef.current.items === items) {
    return stateRef.current.keys;
  }

  let nextId = stateRef.current.nextId;
  const keys = reconcileKeys(stateRef.current.items, stateRef.current.keys, items, () => `k${nextId++}`, options);
  stateRef.current = { items, keys, nextId };
  return keys;
}
