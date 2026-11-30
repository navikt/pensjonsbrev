import { beforeEach, describe, expect, it, vi } from "vitest";

import { createVisibleTimeTracker } from "./visibleTime";

describe("visible time", () => {
  let time: number;
  let visibility: DocumentVisibilityState;
  const normalize = vi.fn(async (context: { url: string; referrer: string }) => context);
  const send = vi.fn();
  const context = (url: string, referrer = "") => ({ url, referrer });

  beforeEach(() => {
    time = 0;
    visibility = "visible";
    vi.spyOn(document, "visibilityState", "get").mockImplementation(() => visibility);
    normalize.mockClear();
    send.mockClear();
  });

  it("counts only visible ready time and handles overlapping page lifecycle signals", async () => {
    const tracker = createVisibleTimeTracker(normalize, send, () => time);
    tracker.visit("/a", "editor", context("/masked-a", "/previous"));
    time = 1000;
    tracker.ready("/a", true);
    tracker.ready("/a", true);
    await Promise.resolve();
    time = 3500;
    visibility = "hidden";
    tracker.visibilityChanged();
    tracker.pagehide();
    time = 13500;
    tracker.pageshow();
    visibility = "visible";
    tracker.visibilityChanged();
    time = 15000;
    tracker.visit("/b", "brevbehandler", context("/masked-b", "/masked-a"));
    expect(send.mock.calls).toEqual([
      [context("/masked-a", "/previous"), "editor", 2500],
      [context("/masked-a", "/previous"), "editor", 1500],
    ]);
  });

  it("splits concrete visits even when their normalized paths match, but not query-only visits", async () => {
    const tracker = createVisibleTimeTracker(normalize, send, () => time);
    tracker.visit("/draft/1", "brevvelger", context("/draft/:id", "/start"));
    await Promise.resolve();
    time = 10.4;
    tracker.visit("/draft/1", "brevvelger", context("/draft/:id", "/start"));
    tracker.visit("/draft/2", "brevvelger", context("/draft/:id", "/draft/:id"));
    await Promise.resolve();
    time = 30.8;
    tracker.visit("/elsewhere", undefined, context("/elsewhere"));
    expect(send.mock.calls).toEqual([
      [context("/draft/:id", "/start"), "brevvelger", 10],
      [context("/draft/:id", "/draft/:id"), "brevvelger", 20],
    ]);
  });

  it("rounds cumulative time rather than every fractional interval", async () => {
    const tracker = createVisibleTimeTracker(normalize, send, () => time);
    tracker.visit("/a", "brevvelger", context("/a"));
    await Promise.resolve();
    time = 0.6;
    visibility = "hidden";
    tracker.visibilityChanged();
    visibility = "visible";
    tracker.visibilityChanged();
    time = 1.2;
    tracker.pagehide();
    expect(send.mock.calls).toEqual([[context("/a"), "brevvelger", 1]]);
  });

  it("drops intervals whose privacy context is not ready or failed", async () => {
    const pending = Promise.withResolvers<{ url: string; referrer: string }>();
    const tracker = createVisibleTimeTracker(
      () => pending.promise,
      send,
      () => time,
    );
    tracker.visit("/a", "brevvelger", context("/raw"));
    time = 100;
    tracker.pagehide();
    pending.resolve(context("/masked"));
    await pending.promise;
    tracker.pageshow();
    time = 125;
    tracker.pagehide();
    expect(send.mock.calls).toEqual([[context("/masked"), "brevvelger", 25]]);
  });

  it("fails closed when normalization rejects", async () => {
    const tracker = createVisibleTimeTracker(
      async () => {
        throw new Error("unavailable");
      },
      send,
      () => time,
    );
    tracker.visit("/a", "brevvelger", context("/raw"));
    await Promise.resolve();
    time = 100;
    tracker.pagehide();
    expect(send).not.toHaveBeenCalled();
  });

  it("accepts readiness signalled before the completed visit and ignores stale readiness", async () => {
    const tracker = createVisibleTimeTracker(normalize, send, () => time);
    tracker.ready("/a", true);
    tracker.visit("/a", "editor", context("/a"));
    await Promise.resolve();
    time = 10;
    tracker.visit("/b", "attestering", context("/b", "/a"));
    await Promise.resolve();
    time = 20;
    tracker.ready("/a", true);
    tracker.ready("/b", true);
    time = 30;
    tracker.pagehide();
    expect(send.mock.calls).toEqual([
      [context("/a"), "editor", 10],
      [context("/b", "/a"), "attestering", 10],
    ]);
  });
});
