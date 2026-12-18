package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.brevredigering.domain.FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.fagsystem.BrevdataService
import no.nav.pensjon.brev.skribenten.fagsystem.BrevmalService
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification.FieldType

/**
 * Kontrollerer at brevet ikke har ubesvarte tekstvalg som brukes i brevet. Kalles i samme transaksjon som
 * klarmarkering, attestering og sending, slik at kontrollen gjelder den versjonen av brevet som ferdigstilles.
 */
class TekstvalgPolicy(
    private val brevmalService: BrevmalService,
    private val brevdataService: BrevdataService,
) {

    suspend fun alleValgErTatt(
        brev: Brevredigering,
        pesysData: BrevdataResponse.Data? = null,
    ): Outcome<Unit, BrevredigeringError> {
        val modelSpec = brevmalService.getModelSpecification(brev.brevkode)
            ?: return failure(BrevmalFinnesIkke(brev.brevkode))
        val saksbehandlerValgType = modelSpec.saksbehandlerValgType() ?: return success(Unit)
        val saksbehandlerValgSpec = modelSpec.types[saksbehandlerValgType]
            ?: return failure(UgyldigModelspesifikasjon(brev.brevkode, saksbehandlerValgType))
        val tekstvalg = saksbehandlerValgSpec
            .mapNotNull { (navn, felt) -> (felt as? FieldType.Enum)?.let { navn to it } }
            .toMap()

        val ubesvarteTekstvalg = ubesvarteTekstvalg(brev.saksbehandlerValg, tekstvalg)
        if (ubesvarteTekstvalg.isEmpty()) {
            return success(Unit)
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
        val brukteValg = usage.filter { it.typeName == saksbehandlerValgType }.map { it.propertyName }.toSet()
        val visningsnavn = ubesvarteTekstvalg.filterKeys { it in brukteValg }
            .map { (navn, felt) -> TekstvalgVisningsnavn(felt.displayText ?: navn) }
        return if (visningsnavn.isEmpty()) success(Unit) else failure(TekstvalgUbesvart(visningsnavn))
    }

    private fun TemplateModelSpecification.saksbehandlerValgType(): String? =
        (types[letterModelTypeName]?.get("saksbehandlerValg") as? FieldType.Object)?.typeName
}

internal fun ubesvarteTekstvalg(
    saksbehandlerValg: SaksbehandlervalgMap,
    tekstvalg: Map<String, FieldType.Enum>,
): Map<String, FieldType.Enum> =
    tekstvalg.filter { (navn, felt) ->
        when (val verdi = saksbehandlerValg[navn]) {
            is SaksbehandlervalgVerdi.String -> verdi.value.isBlank() || felt.values.none { it.value == verdi.value }
            else -> true
        }
    }

@JvmInline
value class TekstvalgVisningsnavn(val verdi: String)
