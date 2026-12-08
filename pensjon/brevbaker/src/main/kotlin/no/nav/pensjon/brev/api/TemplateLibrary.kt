package no.nav.pensjon.brev.api

import no.nav.pensjon.brev.api.model.FeatureToggleSingleton
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.BrevbakerBrevdata
import no.nav.pensjon.brev.api.model.maler.Brevkode
import no.nav.pensjon.brev.template.BrevTemplate

interface TemplateLibrary<Kode : Brevkode<Kode>, out T : BrevTemplate<BrevbakerBrevdata, Kode>> {
    fun listTemplatesWithMetadata(): List<TemplateDescription>
    fun listTemplatekeys(): Set<String>
    fun getTemplate(kode: Kode): BrevTemplate<BrevbakerBrevdata, out Brevkode<*>>? // TODO: Endre til å returnere T etter overstyrings-mekanisme er fjerna
}

class TemplateLibraryImpl<Kode : Brevkode<Kode>, out T : BrevTemplate<BrevbakerBrevdata, Kode>>(templates: Set<T>) : TemplateLibrary<Kode, T> {
    private val templates: Map<String, T> = templates.associateBy { it.kode.kode() }

    override fun listTemplatesWithMetadata() =
        templates.values.filter { it.isVisibleInBrevvelger() }.map { it.description() }

    override fun listTemplatekeys() = templates.filterValues { it.isVisibleInBrevvelger() }.keys

    // Sjekker med vilje ikke mot funksjonsbryter her, for å åpne for å hente ut kladder basert på malen sjøl om vi ikke ønsker nye kladder basert på malen
    override fun getTemplate(kode: Kode): BrevTemplate<BrevbakerBrevdata, out Brevkode<*>>? = templates[kode.kode()]

    private fun T.isVisibleInBrevvelger() =
        featureToggle?.let { toggle -> FeatureToggleSingleton.isEnabled(toggle) } ?: true
}