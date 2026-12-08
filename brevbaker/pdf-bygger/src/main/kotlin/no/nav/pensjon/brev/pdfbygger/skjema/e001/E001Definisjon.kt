package no.nav.pensjon.brev.pdfbygger.skjema.e001

import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinisjon

object E001Definisjon : SkjemaDefinisjon<E001Skjema>(
    id = "E001",
    tittel = "E001 Anmodning om / meddelelse av opplysninger",
    modellKlasse = E001Skjema::class.java,
    sider = listOf("side1.html", "side2.html", "side3.html", "side4.html", "side5.html"),
    css = listOf("e001.css"),
)
