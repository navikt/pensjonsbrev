import { trackEvent } from "~/utils/innblikk";

/**
 * Klikk som skal vises i Klikkoversikten i Innblikk.
 *
 * Klikkoversikten viser bare hendelsene `navigere` og `accordion åpnet`, og bare når de har `lenketekst`
 * eller `destinasjon`. Alle klikk vi vil se der, sendes derfor som `navigere`, også knapper som ikke navigerer.
 *
 * Verdiene sendes som de er. Bruk faste tekster uten personopplysninger, saksnummer eller andre dynamiske verdier.
 */
export interface Klikk {
  /** Den synlige teksten på knappen eller lenken, eller ikonets tittel/aria-label. */
  lenketekst: string;
  /** Hvor i grensesnittet elementet ligger, for eksempel `brevbehandler` eller `endre mottaker`. */
  komponent: string;
  /** Rutemal (`/saksnummer/:saksId/brevbehandler`) eller fast ekstern adresse. Aldri en konkret URL med ID-er. */
  destinasjon?: string;
}

export const KLIKK_HENDELSE = "navigere";
export const ÅPNET_HENDELSE = "accordion åpnet";

export type Klikksporing = {
  "data-sporing-event": typeof KLIKK_HENDELSE;
  "data-sporing-event-lenketekst": string;
  "data-sporing-event-komponent": string;
  "data-sporing-event-destinasjon"?: string;
};

/**
 * Attributter som får sporingsskriptet til å sende klikket selv.
 *
 * Må ligge på selve `<button>`- eller `<a>`-elementet; skriptet ser bare på nærmeste `a,button`.
 * Ikke bruk på lenker som navigerer i samme fane via ruteren (TanStack `Link`): skriptet stopper klikket og
 * laster siden på nytt med `location.href`. Bruk {@link sporKlikk} der.
 */
export function klikksporing({ lenketekst, komponent, destinasjon }: Klikk): Klikksporing {
  return {
    "data-sporing-event": KLIKK_HENDELSE,
    "data-sporing-event-lenketekst": lenketekst,
    "data-sporing-event-komponent": komponent,
    ...(destinasjon === undefined ? {} : { "data-sporing-event-destinasjon": destinasjon }),
  };
}

/** Sender et klikk med samme navn og data som {@link klikksporing}, for elementer der attributter ikke virker. */
export function sporKlikk({ lenketekst, komponent, destinasjon }: Klikk): void {
  trackEvent(KLIKK_HENDELSE, { lenketekst, komponent, destinasjon });
}

/** Lager en `onOpenChange`/`onToggle`-handler som sender `accordion åpnet` når elementet åpnes. */
export function sporÅpning({ lenketekst, komponent }: Omit<Klikk, "destinasjon">): (open: boolean) => void {
  return (open) => {
    if (open) trackEvent(ÅPNET_HENDELSE, { lenketekst, komponent });
  };
}
