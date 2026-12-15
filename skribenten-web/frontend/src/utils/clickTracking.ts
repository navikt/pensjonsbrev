import { trackEvent } from "~/utils/innblikk";

/**
 * Clicks to show in Innblikk's Klikkoversikt.
 *
 * Klikkoversikt only shows `navigere` and `accordion åpnet` events with `lenketekst` or
 * `destinasjon`. Send all clicks as `navigere`, including buttons that do not navigate.
 *
 * Values are sent as-is. Use fixed text without personal data, case numbers or other dynamic values.
 */
export interface ClickTrackingData {
  /** The visible button or link text, or the icon's title/aria-label. */
  lenketekst: string;
  /** The element's location in the UI, for example `brevbehandler` or `endre mottaker`. */
  komponent: string;
  /** A route template (`/saksnummer/:saksId/brevbehandler`) or fixed external URL, never a URL containing IDs. */
  destinasjon?: string;
}

export const CLICK_EVENT = "navigere";
export const OPEN_EVENT = "accordion åpnet";

export type ClickTrackingAttributes = {
  "data-sporing-event": typeof CLICK_EVENT;
  "data-sporing-event-lenketekst": string;
  "data-sporing-event-komponent": string;
  "data-sporing-event-destinasjon"?: string;
};

/**
 * Attributes that instruct the tracking script to send the click.
 *
 * These must be on the `<button>` or `<a>` itself; the script only inspects the closest `a,button`.
 * Do not use for same-tab links: the script waits for tracking before navigating.
 * Use {@link trackClick} instead to avoid blocking navigation.
 */
export function getClickTrackingAttributes({
  lenketekst,
  komponent,
  destinasjon,
}: ClickTrackingData): ClickTrackingAttributes {
  return {
    "data-sporing-event": CLICK_EVENT,
    "data-sporing-event-lenketekst": lenketekst,
    "data-sporing-event-komponent": komponent,
    ...(destinasjon === undefined ? {} : { "data-sporing-event-destinasjon": destinasjon }),
  };
}

/** Sends the same event as {@link getClickTrackingAttributes}, for elements where attributes cannot be used. */
export function trackClick({ lenketekst, komponent, destinasjon }: ClickTrackingData): void {
  trackEvent(CLICK_EVENT, { lenketekst, komponent, destinasjon });
}

/** Creates an `onOpenChange`/`onToggle` handler that sends `accordion åpnet` when opened. */
export function createOpenTrackingHandler({
  lenketekst,
  komponent,
}: Omit<ClickTrackingData, "destinasjon">): (open: boolean) => void {
  return (open) => {
    if (open) trackEvent(OPEN_EVENT, { lenketekst, komponent });
  };
}
