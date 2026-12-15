import { beforeEach, describe, expect, it, vi } from "vitest";

import {
  type ClickTrackingData,
  createOpenTrackingHandler,
  getClickTrackingAttributes,
  trackClick,
} from "~/utils/clickTracking";

const { trackMock } = vi.hoisted(() => ({ trackMock: vi.fn() }));
vi.mock("~/utils/innblikk", () => ({ trackEvent: trackMock }));

beforeEach(() => {
  trackMock.mockClear();
});

// Interpret the attributes on a clicked element as sporing.js does.
const eventFromAttributes = (attributes: Record<string, string | undefined>) => {
  const data: Record<string, string> = {};
  for (const [name, value] of Object.entries(attributes)) {
    const key = /data-(?:sporing|umami)-event-([\w-_]+)/.exec(name)?.[1];
    if (key && value !== undefined) data[key] = value;
  }
  return [attributes["data-sporing-event"], data];
};

const withoutUndefined = (data: Record<string, unknown>) =>
  Object.fromEntries(Object.entries(data).filter(([, value]) => value !== undefined));

describe("getClickTrackingAttributes and trackClick", () => {
  it.each<ClickTrackingData>([
    { lenketekst: "Lag nytt brev", komponent: "brevbehandler", destinasjon: "/saksnummer/:saksId/brevvelger" },
    { lenketekst: "Slett rad", komponent: "tabellmeny" },
  ])("sends the same event and data as the attributes ($lenketekst)", (click) => {
    trackClick(click);
    const [name, data] = trackMock.mock.calls.at(-1) as [string, Record<string, unknown>];

    expect([name, withoutUndefined(data)]).toEqual(eventFromAttributes(getClickTrackingAttributes(click)));
    expect(name).toBe("navigere");
  });

  it("omits the destinasjon attribute when no destination is provided", () => {
    expect(getClickTrackingAttributes({ lenketekst: "Avbryt", komponent: "endre mottaker" })).not.toHaveProperty(
      "data-sporing-event-destinasjon",
    );
  });
});

describe("createOpenTrackingHandler", () => {
  it("only sends an event when the element opens", () => {
    const trackOpen = createOpenTrackingHandler({ lenketekst: "Kladder", komponent: "brevvelger" });

    trackOpen(false);
    expect(trackMock).not.toHaveBeenCalled();

    trackOpen(true);
    expect(trackMock).toHaveBeenCalledWith("accordion åpnet", { lenketekst: "Kladder", komponent: "brevvelger" });
  });
});
