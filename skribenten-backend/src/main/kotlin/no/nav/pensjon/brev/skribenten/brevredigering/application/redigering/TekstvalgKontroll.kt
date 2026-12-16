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
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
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

    suspend fun kontroller(
        brev: Brevredigering,
        pesysData: BrevdataResponse.Data? = null,
    ): Outcome<Unit, BrevredigeringError> =
        when (val resultat = finnUbesvarteTekstvalg(brev, pesysData)) {
            is Outcome.Failure -> failure(resultat.error)
            is Outcome.Success ->
                if (resultat.value.isEmpty()) success(Unit)
                else failure(FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart(resultat.value))
        }

    /** Visningsnavnene til tekstvalgene som brukes i brevet, men mangler et gyldig svar. */
    suspend fun finnUbesvarteTekstvalg(
        brev: Brevredigering,
        pesysData: BrevdataResponse.Data? = null,
    ): Outcome<List<String>, BrevredigeringError> {
        val modelSpec = brevmalService.getModelSpecification(brev.brevkode)
            ?: return failure(BrevmalFinnesIkke(brev.brevkode))
        val saksbehandlerValgType = modelSpec.saksbehandlerValgType() ?: return success(emptyList())
        val saksbehandlerValgSpec = modelSpec.types[saksbehandlerValgType]
            ?: return failure(UgyldigModelspesifikasjon(brev.brevkode, saksbehandlerValgType))
        val tekstvalg = saksbehandlerValgSpec
            .mapNotNull { (navn, felt) -> (felt as? FieldType.Enum)?.let { navn to it } }
            .toMap()

        val ubesvarteTekstvalg = ferdigRedigertPolicy.ubesvarteTekstvalg(brev.saksbehandlerValg, tekstvalg)
        if (ubesvarteTekstvalg.isEmpty()) {
            return success(emptyList())
        }

        val saksbehandlerValgForRendring = SaksbehandlervalgMap(
            brev.saksbehandlerValg.map { (navn, verdi) -> navn to if (navn in ubesvarteTekstvalg) null else verdi }
        )
        val brevdata = pesysData ?: brevdataService.hentBrevdata(brev)
        val usage = brevmalService.renderMarkup(
            brev,
            brevdata,
            saksbehandlerValgForRendring,
        ).letterDataUsage
        return success(
            ferdigRedigertPolicy.brukteUbesvarteTekstvalg(brev.saksbehandlerValg, tekstvalg, saksbehandlerValgType, usage)
        )
    }

    private fun TemplateModelSpecification.saksbehandlerValgType(): String? =
        (types[letterModelTypeName]?.get("saksbehandlerValg") as? FieldType.Object)?.typeName
}
