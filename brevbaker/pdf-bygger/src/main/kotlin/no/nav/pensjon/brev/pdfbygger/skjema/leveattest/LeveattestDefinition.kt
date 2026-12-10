package no.nav.pensjon.brev.pdfbygger.skjema.leveattest

import no.nav.brev.skjema.LeveattestSkjema
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition

object LeveattestDefinition : SkjemaDefinition<LeveattestSkjema>(
    id = LeveattestSkjema.ID,
    title = LeveattestSkjema.TITTEL,
    modelClass = LeveattestSkjema::class.java,
    pages = listOf("side1.html", "side2.html"),
    css = listOf("leveattest.css"),
    navSkjemaId = "NAV 21-03.05",
)
