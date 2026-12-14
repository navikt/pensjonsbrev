import { beforeEach, describe, expect, it, vi } from "vitest";

import { type Klikk, klikksporing, sporKlikk, sporÅpning } from "~/utils/klikksporing";

const { trackMock } = vi.hoisted(() => ({ trackMock: vi.fn() }));
vi.mock("~/utils/innblikk", () => ({ trackEvent: trackMock }));

beforeEach(() => {
  trackMock.mockClear();
});

// Samme tolkning som sporing.js gjør av attributtene på et klikket element.
const somSporingsskriptetSender = (attributter: Record<string, string | undefined>) => {
  const data: Record<string, string> = {};
  for (const [navn, verdi] of Object.entries(attributter)) {
    const nøkkel = /data-(?:sporing|umami)-event-([\w-_]+)/.exec(navn)?.[1];
    if (nøkkel && verdi !== undefined) data[nøkkel] = verdi;
  }
  return [attributter["data-sporing-event"], data];
};

const utenUndefined = (data: Record<string, unknown>) =>
  Object.fromEntries(Object.entries(data).filter(([, verdi]) => verdi !== undefined));

describe("klikksporing og sporKlikk", () => {
  it.each<Klikk>([
    { lenketekst: "Lag nytt brev", komponent: "brevbehandler", destinasjon: "/saksnummer/:saksId/brevvelger" },
    { lenketekst: "Slett rad", komponent: "tabellmeny" },
  ])("sender samme hendelse og data som attributtene ($lenketekst)", (klikk) => {
    sporKlikk(klikk);
    const [navn, data] = trackMock.mock.calls.at(-1) as [string, Record<string, unknown>];

    expect([navn, utenUndefined(data)]).toEqual(somSporingsskriptetSender(klikksporing(klikk)));
    expect(navn).toBe("navigere");
  });

  it("utelater destinasjon-attributtet når destinasjon mangler", () => {
    expect(klikksporing({ lenketekst: "Avbryt", komponent: "endre mottaker" })).not.toHaveProperty(
      "data-sporing-event-destinasjon",
    );
  });
});

describe("sporÅpning", () => {
  it("sender bare når elementet åpnes", () => {
    const spor = sporÅpning({ lenketekst: "Kladder", komponent: "brevvelger" });

    spor(false);
    expect(trackMock).not.toHaveBeenCalled();

    spor(true);
    expect(trackMock).toHaveBeenCalledWith("accordion åpnet", { lenketekst: "Kladder", komponent: "brevvelger" });
  });
});
