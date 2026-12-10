package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.brevredigering.domain.Brevredigering
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevmalFinnesIkke
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringError
import no.nav.pensjon.brev.skribenten.brevredigering.domain.FerdigRedigertPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.UgyldigModelspesifikasjon
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.fagsystem.BrevdataService
import no.nav.pensjon.brev.skribenten.fagsystem.BrevmalService
import no.nav.pensjon.brevbaker.api.model.LetterMarkupWithDataUsage
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification.FieldType

/**
 * Kontrollerer at brevet ikke har ubesvarte tekstvalg som brukes i brevet. Kalles i samme transaksjon som
 * klarmarkering, attestering og sending, slik at kontrollen gjelder den versjonen av brevet som ferdigstilles.
 */
class TekstvalgKontroll(
    private val brevmalService: BrevmalService,
    private val brevdataService: BrevdataService,
    private val ferdigRedigertPolicy: FerdigRedigertPolicy,
) {

    /**
     * @param dataUsage bruk fra en rendring av brevet med gjeldende saksbehandlervalg. Mangler den, rendres brevet
     * bare om det finnes ubesvarte tekstvalg.
     */
    suspend fun kontroller(
        brev: Brevredigering,
        dataUsage: Set<LetterMarkupWithDataUsage.Property>? = null,
    ): Outcome<Unit, BrevredigeringError> {
        val modelSpec = brevmalService.getModelSpecification(brev.brevkode)
            ?: return failure(BrevmalFinnesIkke(brev.brevkode))
        val saksbehandlerValgType = modelSpec.saksbehandlerValgType() ?: return success(Unit)
        val saksbehandlerValgSpec = modelSpec.types[saksbehandlerValgType]
            ?: return failure(UgyldigModelspesifikasjon(brev.brevkode, saksbehandlerValgType))
        val tekstvalg = saksbehandlerValgSpec
            .mapNotNull { (navn, felt) -> (felt as? FieldType.Enum)?.let { navn to it } }
            .toMap()

        if (ferdigRedigertPolicy.ubesvarteTekstvalg(brev.saksbehandlerValg, tekstvalg).isEmpty()) {
            return success(Unit)
        }

        val usage = dataUsage
            ?: brevmalService.renderMarkup(brev, brevdataService.hentBrevdata(brev)).letterDataUsage
        return ferdigRedigertPolicy.harBesvartTekstvalg(brev.saksbehandlerValg, tekstvalg, saksbehandlerValgType, usage)
    }

    private fun TemplateModelSpecification.saksbehandlerValgType(): String? =
        (types[letterModelTypeName]?.get("saksbehandlerValg") as? FieldType.Object)?.typeName
}
