import { describe, expect, test } from "vitest";

import { type Adresse } from "~/types/apiTypes";
import { ManueltAdressertTil } from "~/types/brev";
import { enhetsadresselinjer, mapEndreMottakerValueTilMottaker, mottakerTilRequest } from "~/utils/AdresseUtils";

function adresse(overstyringer: Partial<Adresse> = {}): Adresse {
  return {
    navn: "Test Testesen",
    linje1: "Gateveien 1",
    linje2: null,
    linje3: null,
    postnr: "0001",
    poststed: "Oslo",
    land: "NO",
    manueltAdressertTil: ManueltAdressertTil.BRUKER,
    ...overstyringer,
  };
}

describe("mapEndreMottakerValueTilMottaker", () => {
  test("mapper et samhandlervalg til samhandler", () => {
    expect(mapEndreMottakerValueTilMottaker({ type: "Samhandler", tssId: "80000123456" })).toEqual({
      type: "Samhandler",
      tssId: "80000123456",
      navn: null,
    });
  });

  test("beholder organisasjonsnavnet i visningen, men sender bare nummeret", () => {
    const valg = { type: "Organisasjon", organisasjonsnummer: "974551918", navn: "FLORØ NAV" } as const;
    const mottaker = mapEndreMottakerValueTilMottaker(valg);
    expect(mottaker).toEqual(valg);
    expect(mottakerTilRequest(mottaker)).toEqual({ type: "Organisasjon", organisasjonsnummer: "974551918" });
  });

  test("mapper land NO til norsk adresse med postnummer og poststed", () => {
    expect(mapEndreMottakerValueTilMottaker({ type: "ManuellAdresse", adresse: adresse() })).toMatchObject({
      type: "NorskAdresse",
      postnummer: "0001",
      poststed: "Oslo",
      adresselinje1: "Gateveien 1",
    });
  });

  test("mapper andre land til utenlandsk adresse med landkode", () => {
    expect(
      mapEndreMottakerValueTilMottaker({
        type: "ManuellAdresse",
        adresse: adresse({ land: "SE", postnr: "", poststed: "" }),
      }),
    ).toMatchObject({
      type: "UtenlandskAdresse",
      landkode: "SE",
      adresselinje1: "Gateveien 1",
    });
  });

  /*
  Land kan ikke bli null via skjemaet - valideringen stopper det. Testen låser likevel oppførselen,
  fordi Adresse.land er Nullable<string> og en framtidig kaller kan sende inn en adresse fra en
  annen kilde. Da skal vi feile høylytt framfor å sende landkode: null videre til PEN.
  */
  test("kaster dersom land mangler, i stedet for å sende en adresse uten landkode videre", () => {
    expect(() =>
      mapEndreMottakerValueTilMottaker({ type: "ManuellAdresse", adresse: adresse({ land: null }) }),
    ).toThrow("Teknisk feil - manuell adresse mangler land");
  });
});

describe("enhetsadresselinjer", () => {
  const enhet = {
    organisasjonsnummer: "974551918",
    navn: "FLORØ NAV",
    organisasjonsform: { kode: "BEDR" },
    konkurs: false,
    underAvvikling: false,
  };
  const adresse = (gate: string) => ({ adresse: [gate], postnummer: "6701", poststed: "MÅLØY", landkode: "NO" });

  test("foretrekker postadresse foran forretnings- og beliggenhetsadresse", () => {
    expect(
      enhetsadresselinjer({
        ...enhet,
        postadresse: adresse("Postboks 294"),
        forretningsadresse: adresse("Gata 1"),
        beliggenhetsadresse: adresse("Gata 2"),
      }),
    ).toEqual(["Postboks 294", "6701 MÅLØY"]);
  });

  test("faller tilbake til beliggenhetsadresse og gir tom liste uten adresse", () => {
    expect(enhetsadresselinjer({ ...enhet, beliggenhetsadresse: adresse("Gata 2") })).toEqual(["Gata 2", "6701 MÅLØY"]);
    expect(enhetsadresselinjer(enhet)).toEqual([]);
  });
});
