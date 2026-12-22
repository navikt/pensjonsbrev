package no.nav.pensjon.brev.skribenten.brevredigering.application

import no.nav.pensjon.brev.skribenten.FeatureToggleService
import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.brevredigering.domain.OrganisasjonsmottakerFeil
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.Mottakervalg
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.model.Organisasjonsmottaker
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterClient
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterUtilgjengelig

class VerifiserOrganisasjonsmottaker(
    private val enhetsregister: EnhetsregisterClient,
    private val toggles: FeatureToggleService,
) {
    suspend operator fun invoke(valg: Mottakervalg?): Outcome<Dto.Mottaker?, OrganisasjonsmottakerFeil> =
        when (valg) {
            is Mottakervalg.Organisasjon -> verifiserOrganisasjon(valg)
            is Dto.Mottaker -> success(valg)
            null -> success(null)
        }

    private suspend fun verifiserOrganisasjon(valg: Mottakervalg.Organisasjon): Outcome<Dto.Mottaker, OrganisasjonsmottakerFeil> {
        if (!toggles.isEnabled(Features.brukEnhetsregisteret)) {
            return failure(OrganisasjonsmottakerFeil.IkkeAktivert)
        }
        val orgnr = OrgNr.validert(valg.organisasjonsnummer.trim())
            ?: return failure(OrganisasjonsmottakerFeil.UgyldigOrganisasjonsnummer)
        return try {
            val enhet = enhetsregister.hent(orgnr, oppdater = true)
                ?: return failure(OrganisasjonsmottakerFeil.IkkeFunnet)
            val navn = enhet.navn.filterNot(Char::isISOControl).trim()
            if (navn.isEmpty() || enhet.organisasjonsnummer != orgnr) {
                return failure(OrganisasjonsmottakerFeil.RegisterUtilgjengelig)
            }
            success(Dto.Mottaker.organisasjon(Organisasjonsmottaker(orgnr, navn)))
        } catch (_: EnhetsregisterUtilgjengelig) {
            failure(OrganisasjonsmottakerFeil.RegisterUtilgjengelig)
        }
    }
}
