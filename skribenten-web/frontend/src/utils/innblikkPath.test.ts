import { QueryClient } from "@tanstack/react-query";
import { createMemoryHistory, createRouter } from "@tanstack/react-router";
import axios from "axios";
import { afterEach, describe, expect, it, vi } from "vitest";

import { getBrevmetadata } from "~/api/brev-queries";
import { routeTree } from "~/routeTree.gen";
import { createInnblikkPathResolver } from "~/utils/innblikkPath";

const queryClient = new QueryClient();
queryClient.setQueryData(getBrevmetadata.queryKey, [{ id: "E001" }, { id: "ugyldig/verdi" }]);
const router = createRouter({ routeTree, context: { queryClient }, history: createMemoryHistory() });
const resolvePath = createInnblikkPathResolver(router, queryClient);

it.each([
  ["", "<ukjent>"],
  ["https://[", "<ukjent>"],
  ["https://ekstern.example/personvern", "<ekstern>"],
  ["/ukjent/123", "<ukjent>"],
  ["/saksnummer/123/brevvelger/ukjent", "<ukjent>"],
  [`${location.origin}/personvern?skjult=verdi#fragment`, "/personvern"],
  ["/saksnummer/123/brevvelger/kladd/42", "/saksnummer/:saksId/brevvelger/kladd/:kladdId"],
  ["/saksnummer/123/brev/42/vedlegg/abc", "/saksnummer/:saksId/brev/:brevId/vedlegg/:vedleggId"],
  ["/saksnummer/123/brevvelger/mal/E001", "/saksnummer/:saksId/brevvelger/mal/E001"],
  ["/saksnummer/123/brevvelger/mal/e001", "/saksnummer/:saksId/brevvelger/mal/:templateId"],
  ["/saksnummer/123/brevvelger/mal/ugyldig%2Fverdi", "/saksnummer/:saksId/brevvelger/mal/:templateId"],
])("gjør %s om til %s", async (value, expected) => {
  expect(await resolvePath(value)).toBe(expected);
});

describe("verifisering mot brevkatalogen", () => {
  const mal = "/saksnummer/123/brevvelger/mal/E001";
  const verified = "/saksnummer/:saksId/brevvelger/mal/E001";
  const masked = "/saksnummer/:saksId/brevvelger/mal/:templateId";

  function setup() {
    vi.useFakeTimers();
    const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: Infinity } } });
    const request = Promise.withResolvers<{ data: { id: string }[] }>();
    const get = vi.spyOn(axios, "get").mockReturnValue(request.promise);
    return { client, request, get, resolve: createInnblikkPathResolver(router, client) };
  }

  afterEach(() => {
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it("henter ikke metadata for andre ruter eller når katalogen finnes i hurtigbufferen", async () => {
    const { client, get, resolve } = setup();
    expect(await resolve("/personvern")).toBe("/personvern");
    client.setQueryData(getBrevmetadata.queryKey, [{ id: "E001" }]);
    expect(await resolve(mal)).toBe(verified);
    expect(get).not.toHaveBeenCalled();
  });

  it("bruker svaret fra brevvelgerens pågående forespørsel", async () => {
    const { client, request, get, resolve } = setup();
    const chooserQuery = client.ensureQueryData(getBrevmetadata);
    const path = resolve(mal);
    await vi.advanceTimersByTimeAsync(100);
    request.resolve({ data: [{ id: "E001" }] });
    expect(await path).toBe(verified);
    await chooserQuery;
    expect(get).toHaveBeenCalledTimes(1);
  });

  it("beholder maskeringen hvis oppslaget feiler", async () => {
    const { request, resolve } = setup();
    const path = resolve(mal);
    request.reject(new Error("Katalogen er utilgjengelig"));
    expect(await path).toBe(masked);
  });

  it("slutter å vente uten å avbryte oppslaget som brevvelgeren bruker", async () => {
    const { client, request, get, resolve } = setup();
    const path = resolve(mal);
    const chooserQuery = client.ensureQueryData(getBrevmetadata);
    await vi.advanceTimersByTimeAsync(500);
    expect(await path).toBe(masked);

    request.resolve({ data: [{ id: "E001" }] });
    expect(await chooserQuery).toEqual([{ id: "E001" }]);
    expect(await resolve(mal)).toBe(verified);
    expect(get).toHaveBeenCalledTimes(1);
  });
});
