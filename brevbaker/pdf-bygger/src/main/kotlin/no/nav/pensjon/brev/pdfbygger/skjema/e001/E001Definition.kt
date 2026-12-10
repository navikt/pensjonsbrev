package no.nav.pensjon.brev.pdfbygger.skjema.e001

import no.nav.brev.skjema.E001Skjema
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition

object E001Definition : SkjemaDefinition<E001Skjema>(
    id = E001Skjema.ID,
    title = E001Skjema.TITTEL,
    modelClass = E001Skjema::class.java,
    pages = listOf("side1.html", "side2.html", "side3.html", "side4.html", "side5.html"),
    css = listOf("e001.css"),
)
