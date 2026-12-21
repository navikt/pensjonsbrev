import { QueryClient } from "@tanstack/react-query";
import { createMemoryHistory, createRouter } from "@tanstack/react-router";
import axios from "axios";
import { afterEach, describe, expect, it, vi } from "vitest";

import { getBrevmetadata } from "~/api/brev-queries";
import { routeTree } from "~/routeTree.gen";
import { createInnblikkPathResolver } from "~/utils/innblikkPath";

const eblankett = { id: "E001", dokumentkategoriCode: "E_BLANKETT" };
const queryClient = new QueryClient();
queryClient.setQueryData(getBrevmetadata.queryKey, [eblankett, { ...eblankett, id: "ugyldig/verdi" }]);
const router = createRouter({ routeTree, context: { queryClient }, history: createMemoryHistory() });
const resolvePath = createInnblikkPathResolver(router, queryClient);

it.each([
  ["", "<ukjent>"],
  ["https://[", "<ukjent>"],
  ["https://ekstern.example/personvern", "<ekstern>"],
  ["/ukjent/123", "<ukjent>"],
  ["/saksnummer/123/brevvelger/ukjent", "<ukjent>"],
  [`${location.origin}/personvern?skjult=verdi#fragment`, "/personvern"],
  ["/saksnummer/123/brevvelger", "/saksnummer/:saksId/brevvelger"],
  ["/saksnummer/123/brevvelger/kladd/42", "/saksnummer/:saksId/brevvelger/kladd/:kladdId"],
  ["/saksnummer/123/brev/42/vedlegg/abc", "/saksnummer/:saksId/brev/:brevId/vedlegg/:vedleggId"],
  ["/saksnummer/123/brevvelger/mal/E001", "<ukjent>"],
  ["/saksnummer/123/brevvelger/mal/eblankett/E001", "/saksnummer/:saksId/brevvelger/mal/eblankett/E001"],
  ["/saksnummer/123/brevvelger/mal/eblankett/999", "/saksnummer/:saksId/brevvelger/mal/eblankett/:templateId"],
  ["/saksnummer/123/brevvelger/mal/exstream/E001", "/saksnummer/:saksId/brevvelger/mal/exstream/:templateId"],
  ["/saksnummer/123/brevvelger/mal/privat/E001", "/saksnummer/:saksId/brevvelger/mal/:maltype/:templateId"],
  ["/saksnummer/123/brevvelger/mal/eblankett/e001", "/saksnummer/:saksId/brevvelger/mal/eblankett/:templateId"],
  [
    "/saksnummer/123/brevvelger/mal/eblankett/ugyldig%2Fverdi",
    "/saksnummer/:saksId/brevvelger/mal/eblankett/:templateId",
  ],
])("gjør %s om til %s", async (value, expected) => {
  expect(await resolvePath(value, "url")).toBe(expected);
  expect(await resolvePath(value, "referrer")).toBe(value ? expected : "");
});

describe("eksterne henvisningskilder", () => {
  it.each([
    ["prod", "https://pensjon-psak.intern.nav.no"],
    ["prod", "https://pensjon-psak.nais.adeo.no"],
    ["prod", "https://pensjon-penny.intern.nav.no"],
    ["q2", "https://pensjon-psak-q2.intern.dev.nav.no"],
    ["q2", "https://pensjon-psak-q2.ansatt.dev.nav.no"],
    ["q2", "https://pensjon-penny-q2.intern.dev.nav.no"],
    ["q2", "https://pensjon-penny-q2.ansatt.dev.nav.no"],
  ])("beholder bare opphavet til henvisningssiden %s: %s", async (policy, origin) => {
    const referrer = `${origin}/bruker/123?valg=42#detaljer`;
    const resolve = createInnblikkPathResolver(router, queryClient, policy);
    expect(await resolve(referrer, "referrer")).toBe(origin);
    expect(await resolve(referrer, "url")).toBe("<ekstern>");
    const other = createInnblikkPathResolver(router, queryClient, policy === "q2" ? "prod" : "q2");
    expect(await other(referrer, "referrer")).toBe("<ekstern>");
  });

  it.each([
    [undefined, "https://pensjon-penny.intern.nav.no"],
    ["ukjent", "https://pensjon-penny.intern.nav.no"],
    ["prod", "https://pensjon-penny.intern.nav.no.example.org"],
    ["prod", "https://pensjon-penny.intern.nav.no@andre.example.org"],
    ["prod", "https://pensjon-penny.intern.nav.no:8443"],
    ["prod", "http://pensjon-penny.intern.nav.no"],
    ["prod", "blob:https://pensjon-penny.intern.nav.no/123"],
  ])("holder andre henvisningssider skjult (%s, %s)", async (policy, referrer) => {
    const resolve = createInnblikkPathResolver(router, queryClient, policy);
    expect(await resolve(referrer, "referrer")).toBe("<ekstern>");
  });

  it("sender ikke brukernavn fra en godkjent henvisningsside", async () => {
    const resolve = createInnblikkPathResolver(router, queryClient, "prod");
    expect(await resolve("https://bruker@pensjon-penny.intern.nav.no/sak/123", "referrer")).toBe(
      "https://pensjon-penny.intern.nav.no",
    );
  });
});

describe("verifisering mot brevkatalogen", () => {
  const mal = "/saksnummer/123/brevvelger/mal/eblankett/E001";
  const verified = "/saksnummer/:saksId/brevvelger/mal/eblankett/E001";
  const masked = "/saksnummer/:saksId/brevvelger/mal/eblankett/:templateId";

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
    expect(await resolve("/personvern", "url")).toBe("/personvern");
    client.setQueryData(getBrevmetadata.queryKey, [eblankett]);
    expect(await resolve(mal, "url")).toBe(verified);
    expect(get).not.toHaveBeenCalled();
  });

  it("bruker svaret fra brevvelgerens pågående forespørsel", async () => {
    const { client, request, get, resolve } = setup();
    const chooserQuery = client.query(getBrevmetadata);
    const path = resolve(mal, "url");
    await vi.advanceTimersByTimeAsync(100);
    request.resolve({ data: [eblankett] });
    expect(await path).toBe(verified);
    await chooserQuery;
    expect(get).toHaveBeenCalledTimes(1);
  });

  it("beholder maskeringen hvis oppslaget feiler", async () => {
    const { request, resolve } = setup();
    const path = resolve(mal, "url");
    request.reject(new Error("Katalogen er utilgjengelig"));
    expect(await path).toBe(masked);
  });

  it("slutter å vente uten å avbryte oppslaget som brevvelgeren bruker", async () => {
    const { client, request, get, resolve } = setup();
    const path = resolve(mal, "referrer");
    const chooserQuery = client.query(getBrevmetadata);
    await vi.advanceTimersByTimeAsync(500);
    expect(await path).toBe(masked);

    request.resolve({ data: [eblankett] });
    expect(await chooserQuery).toEqual([eblankett]);
    expect(await resolve(mal, "referrer")).toBe(verified);
    expect(get).toHaveBeenCalledTimes(1);
  });
});
