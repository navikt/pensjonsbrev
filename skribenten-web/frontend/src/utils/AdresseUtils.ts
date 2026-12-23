import { type AdresseVisningTag } from "~/components/AdresseVisning";

import { type Adresse, type KontaktAdresseResponse, type SamhandlerPostadresse } from "../types/apiTypes";
import { type Mottaker } from "../types/brev";
import { type Registerenhet } from "../types/skribenten-api";

// Shared tag constants for recipient display
export const MOTTAKER_TAG_BRUKER = { label: "Bruker", color: "info", variant: "outline" } satisfies AdresseVisningTag;
export const MOTTAKER_TAG_VERGE = {
  label: "Verge",
  color: "warning",
  variant: "outline",
} satisfies AdresseVisningTag;
export const MOTTAKER_TAG_SAMHANDLER = {
  label: "Samhandler",
  color: "neutral",
  variant: "outline",
} satisfies AdresseVisningTag;

export const erAdresseKontaktAdresse = (
  adresse: SamhandlerPostadresse | KontaktAdresseResponse,
): adresse is KontaktAdresseResponse => "adresseString" in adresse && "adresselinjer" in adresse && "type" in adresse;

export const enhetsadresse = (enhet: Registerenhet) =>
  enhet.postadresse ?? enhet.forretningsadresse ?? enhet.beliggenhetsadresse;

export const enhetsadresselinjer = (enhet: Registerenhet): string[] => {
  const adresse = enhetsadresse(enhet);
  if (!adresse) return [];
  const postLinje = [adresse.postnummer, adresse.poststed].filter(Boolean).join(" ");
  return [...adresse.adresse, postLinje].filter(Boolean);
};

export type EndreMottakerValg =
  | { type: "Samhandler"; tssId: string }
  | { type: "Organisasjon"; organisasjonsnummer: string; navn: string }
  | { type: "ManuellAdresse"; adresse: Adresse };

export const mottakerTilRequest = (mottaker: Mottaker): Mottaker =>
  mottaker.type === "Organisasjon"
    ? { type: mottaker.type, organisasjonsnummer: mottaker.organisasjonsnummer }
    : mottaker;

export const mapEndreMottakerValueTilMottaker = (valg: EndreMottakerValg): Mottaker => {
  if (valg.type === "Organisasjon") return valg;
  if (valg.type === "Samhandler") {
    return {
      type: "Samhandler",
      tssId: valg.tssId,
      navn: null,
    };
  } else {
    const v = valg.adresse;
    if (v.land === null) {
      throw new Error("Teknisk feil - manuell adresse mangler land");
    }
    return v.land === "NO"
      ? {
          type: "NorskAdresse",
          navn: v.navn,
          postnummer: v.postnr!,
          poststed: v.poststed!,
          adresselinje1: v.linje1,
          adresselinje2: v.linje2,
          adresselinje3: v.linje3,
          manueltAdressertTil: v.manueltAdressertTil,
        }
      : {
          type: "UtenlandskAdresse",
          navn: v.navn,
          adresselinje1: v.linje1!,
          adresselinje2: v.linje2,
          adresselinje3: v.linje3,
          landkode: v.land,
          manueltAdressertTil: v.manueltAdressertTil,
        };
  }
};
