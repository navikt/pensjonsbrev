import { act, cleanup, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { ApiProblem } from "./api";
import { useServerResult } from "./useServerResult";

beforeEach(() => vi.useFakeTimers());
afterEach(() => {
  cleanup();
  vi.useRealTimers();
});
const advance = () =>
  act(async () => {
    await vi.advanceTimersByTimeAsync(20);
  });

describe("useServerResult", () => {
  it("debounces input and discards late results, including during the next debounce window", async () => {
    const first = Promise.withResolvers<string>();
    const second = Promise.withResolvers<string>();
    const fetcher = vi
      .fn<() => Promise<string>>()
      .mockReturnValueOnce(first.promise)
      .mockReturnValueOnce(second.promise);
    const { result, rerender } = renderHook((input) => useServerResult(input, fetcher, true, 20), {
      initialProps: "old",
    });
    await advance();
    expect(result.current.loading).toBe(true);
    rerender("new");
    await act(async () => {
      first.resolve("outdated");
    });
    expect(result.current.data).toBeUndefined();
    await advance();
    await act(async () => {
      second.resolve("current");
    });
    expect(result.current.data).toBe("current");
    expect(result.current.stale).toBe(false);
    expect(fetcher).toHaveBeenCalledTimes(2);
  });

  it("cancels superseded timers before invoking the fetcher", async () => {
    const fetcher = vi.fn().mockResolvedValue("latest");
    const { result, rerender } = renderHook((input) => useServerResult(input, fetcher, true, 20), {
      initialProps: "a",
    });
    rerender("b");
    rerender("c");
    await advance();
    expect(fetcher).toHaveBeenCalledTimes(1);
    expect(result.current.data).toBe("latest");
  });

  it("keeps older data stale after a failed newer request and supports explicit retry", async () => {
    const fetcher = vi
      .fn<() => Promise<string>>()
      .mockResolvedValueOnce("old output")
      .mockRejectedValueOnce(new ApiProblem({ message: "Logg inn", status: 401 }))
      .mockResolvedValueOnce("new output");
    const { result, rerender } = renderHook((input) => useServerResult(input, fetcher, true, 20), {
      initialProps: "a",
    });
    await advance();
    rerender("b");
    expect(result.current.stale).toBe(true);
    await advance();
    expect(result.current.data).toBe("old output");
    expect(result.current.error?.status).toBe(401);
    expect(result.current.stale).toBe(true);
    act(() => result.current.refresh());
    await advance();
    expect(result.current.data).toBe("new output");
    expect(result.current.error).toBeUndefined();
    expect(result.current.stale).toBe(false);
  });

  it("ignores in-flight responses while disabled and after unmount", async () => {
    const pending = Promise.withResolvers<string>();
    const fetcher = vi.fn().mockReturnValue(pending.promise);
    const { result, rerender, unmount } = renderHook((enabled) => useServerResult("input", fetcher, enabled, 20), {
      initialProps: true,
    });
    await advance();
    rerender(false);
    expect(result.current.loading).toBe(false);
    await act(async () => {
      pending.resolve("ignored");
    });
    expect(result.current.data).toBeUndefined();
    const unmounted = Promise.withResolvers<string>();
    fetcher.mockReturnValueOnce(unmounted.promise);
    rerender(true);
    await advance();
    unmount();
    await act(async () => {
      unmounted.resolve("ignored too");
    });
    expect(result.current.data).toBeUndefined();
  });

  it("normalizes synchronous fetch failures rather than escaping the timer", async () => {
    const fetcher = () => {
      throw new Error("Feil");
    };
    const { result } = renderHook(() => useServerResult("input", fetcher, true, 20));
    await advance();
    expect(result.current.error?.message).toBe("Feil");
    expect(result.current.loading).toBe(false);
  });
});
