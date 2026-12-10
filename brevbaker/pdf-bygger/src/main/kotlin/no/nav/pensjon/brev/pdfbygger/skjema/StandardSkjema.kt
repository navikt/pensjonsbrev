package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definition
import no.nav.pensjon.brev.pdfbygger.skjema.leveattest.LeveattestDefinition

val standardSkjemaRegistry = SkjemaRegistry(listOf(E001Definition, LeveattestDefinition))
