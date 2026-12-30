import { type AxiosAdapter, AxiosError, type AxiosResponse, type InternalAxiosRequestConfig } from "axios";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { draft, record } from "~test/fixtures/workshop";

import { ApiProblem, workshopApi, workshopHttp } from "./api";

function respond(config: InternalAxiosRequestConfig, status: number, data: unknown): AxiosResponse {
  return { data, status, statusText: "", headers: { "content-type": "application/json" }, config };
}

describe("workshop API", () => {
  const original = workshopHttp.defaults.adapter;
  let calls: InternalAxiosRequestConfig[];
  const stub = (adapter: AxiosAdapter) => {
    workshopHttp.defaults.adapter = (config) => {
      calls.push(config);
      return adapter(config);
    };
  };
  const reject = (status: number, body: unknown) =>
    stub(async (config) => {
      throw new AxiosError("rejected", "ERR_BAD_REQUEST", config, undefined, respond(config, status, body));
    });

  beforeEach(() => {
    calls = [];
    stub(async (config) => respond(config, 200, record()));
  });
  afterEach(() => {
    workshopHttp.defaults.adapter = original;
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it("sends same-origin JSON writes without fetching or retrying CSRF tokens", async () => {
    stub(async (config) => respond(config, 200, { files: [], issues: [] }));
    await workshopApi.generate(draft());
    await workshopApi.generate(draft());
    expect(calls.map((config) => [config.method, config.baseURL, config.url])).toEqual([
      ["post", "/api/v1", "/generer"],
      ["post", "/api/v1", "/generer"],
    ]);
    for (const config of calls) {
      expect(config.withCredentials).toBe(true);
      expect(config.headers.getContentType()).toBe("application/json");
      expect(config.headers.has("X-CSRF-Token")).toBe(false);
      expect(JSON.parse(config.data)).toEqual({ draft: draft() });
    }
  });

  it("normalizes records returned from reads and writes and preserves revision preconditions", async () => {
    const wire = { ...record(), draft: { formatVersion: 1, metadata: draft().metadata, title: { NN: "Tittel" } } };
    stub(async (config) => respond(config, 200, wire));
    for (const result of [
      await workshopApi.draft(record().id),
      await workshopApi.create({ sourceId: "kilde" }),
      await workshopApi.save(record().id, 3, draft()),
      await workshopApi.setStatus(record().id, 3, "READY"),
      await workshopApi.approveBaseline(record().id, 3),
    ]) {
      expect(result.draft.outline).toEqual([]);
      expect(result.draft.title).toEqual({ NN: "Tittel" });
    }
    expect(JSON.parse(calls[1].data)).toEqual({ sourceId: "kilde" });
    expect(JSON.parse(calls[2].data)).toEqual({ revision: 3, draft: draft() });
    expect(JSON.parse(calls[3].data)).toEqual({ revision: 3, status: "READY" });
    expect(JSON.parse(calls[4].data)).toEqual({ revision: 3 });
  });

  it("encodes the template code when requesting its Skribenten statistics", async () => {
    await workshopApi.statistics("BREV/1");
    expect(calls[0].url).toBe("/statistikk/BREV%2F1");
  });

  it.each([
    [401, "UNAUTHORIZED"],
    [403, "CSRF_REJECTED"],
    [409, "REVISION_CONFLICT"],
    [413, "DRAFT_TOO_LARGE"],
    [429, "BUSY"],
    [503, "UNAVAILABLE"],
  ])("preserves status %s without retrying a write", async (status, code) => {
    reject(status, { status, code, detail: "Avvist", currentRevision: 7 });
    await expect(workshopApi.save(record().id, 3, draft())).rejects.toMatchObject({
      status,
      code,
      message: "Avvist",
      currentRevision: 7,
      unavailable: status === 503,
    });
    expect(calls).toHaveLength(1);
  });

  it("does not mistake HTML or a failed PR lookup for absence of a PR job", async () => {
    reject(404, { status: 404, code: "PR_NOT_FOUND" });
    expect(await workshopApi.pullRequest(record().id)).toBeNull();
    stub(async (config) => {
      const response = respond(config, 404, "<html>SPA</html>");
      response.headers["content-type"] = "text/html";
      throw new AxiosError("not API", "ERR_BAD_REQUEST", config, undefined, response);
    });
    await expect(workshopApi.pullRequest(record().id)).rejects.toMatchObject({ unavailable: true, status: 404 });
    stub(async (config) => ({
      ...respond(config, 200, "<html>SPA</html>"),
      headers: { "content-type": "text/html" },
    }));
    await expect(workshopApi.me()).rejects.toMatchObject({ unavailable: true });
    reject(401, { status: 401 });
    await expect(workshopApi.pullRequest(record().id)).rejects.toMatchObject({ status: 401 });
  });

  it.each(["DRAFT_NOT_FOUND", "NOT_FOUND", undefined])("preserves other PR lookup 404 errors (%s)", async (code) => {
    reject(404, { status: 404, code, detail: "Fant ikke ressursen." });
    await expect(workshopApi.pullRequest(record().id)).rejects.toMatchObject({
      status: 404,
      code,
      detail: "Fant ikke ressursen.",
    });
    expect(calls).toHaveLength(1);
  });

  it("accepts empty archive responses and fills omitted preview warnings", async () => {
    stub(async (config) =>
      config.url?.endsWith("/arkiver")
        ? { ...respond(config, 204, ""), headers: {} }
        : respond(config, 200, { html: "<p>Hei</p>" }),
    );
    await expect(workshopApi.archive(record().id, 2, "DONE")).resolves.toBeUndefined();
    expect(JSON.parse(calls[0].data)).toEqual({ revision: 2, reason: "DONE" });
    expect(await workshopApi.preview(draft(), "NN", "scenario")).toEqual({ html: "<p>Hei</p>", warnings: [] });
    expect(JSON.parse(calls[1].data)).toEqual({ draft: draft(), language: "NN", scenarioId: "scenario" });
  });

  it("encodes source and draft identifiers as single path segments", async () => {
    await workshopApi.draft("id/?x=#");
    stub(async (config) => respond(config, 200, draft()));
    await workshopApi.catalogDraft("source/?x=#");
    expect(calls.map((config) => config.url)).toEqual(["/utkast/id%2F%3Fx%3D%23", "/katalog/source%2F%3Fx%3D%23"]);
  });

  it("allows the backend's 30-second AI deadline but bounds stalled requests", async () => {
    vi.useFakeTimers();
    workshopHttp.defaults.adapter = "xhr";
    vi.spyOn(XMLHttpRequest.prototype, "send").mockImplementation(function (this: XMLHttpRequest) {
      setTimeout(() => this.dispatchEvent(new ProgressEvent("timeout")), this.timeout);
    });
    let settled = false;
    const outcome = workshopApi.aiNynorsk("Hei", "NB").catch((error: unknown) => {
      settled = true;
      return error;
    });
    await vi.advanceTimersByTimeAsync(30_000);
    expect(settled).toBe(false);
    await vi.advanceTimersByTimeAsync(15_000);
    expect(await outcome).toBeInstanceOf(ApiProblem);
    expect(await outcome).toMatchObject({ unavailable: true });
  });
});
