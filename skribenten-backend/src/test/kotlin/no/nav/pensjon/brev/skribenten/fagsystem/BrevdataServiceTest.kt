package no.nav.pensjon.brev.skribenten.fagsystem

import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.override
import no.nav.pensjon.brev.skribenten.services.FakeEnhetsregisterClient
import no.nav.pensjon.brev.skribenten.services.FakeSamhandlerService
import no.nav.pensjon.brev.skribenten.services.PenClientStub
import no.nav.pensjon.brev.skribenten.services.Registerenhet
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated

// TODO: Fjern @Isolated når testen ikke lenger bruker Features.override
@Isolated
class BrevdataServiceTest {
    private val orgnr = OrgNr("974551918")
    private val mottaker = Dto.Mottaker.organisasjon(orgnr)
    private val enhetsregister = FakeEnhetsregisterClient(
        enheter = mapOf(orgnr to Registerenhet(orgnr, "Testorganisasjon AS", Registerenhet.Organisasjonsform("AS"))),
    )

    private fun brevdataService(enhetsregisterClient: FakeEnhetsregisterClient = enhetsregister) =
        BrevdataService(PenClientStub(), FakeSamhandlerService(), enhetsregisterClient)

    @AfterEach
    fun skruAvBryter() {
        Features.override(Features.brukEnhetsregisteret, false)
    }

    @Test
    suspend fun `bruker navn fra Enhetsregisteret naar bryteren er paa`() {
        Features.override(Features.brukEnhetsregisteret, true)

        assertThat(brevdataService().hentAnnenMottakerNavn(mottaker)).isEqualTo("Testorganisasjon AS")
    }

    @Test
    suspend fun `bruker organisasjonsnummer naar bryteren er av`() {
        Features.override(Features.brukEnhetsregisteret, false)

        assertThat(brevdataService().hentAnnenMottakerNavn(mottaker)).isEqualTo(orgnr.value)
    }

    @Test
    suspend fun `bruker organisasjonsnummer naar enheten ikke finnes`() {
        Features.override(Features.brukEnhetsregisteret, true)

        assertThat(brevdataService(FakeEnhetsregisterClient()).hentAnnenMottakerNavn(mottaker)).isEqualTo(orgnr.value)
    }

    @Test
    suspend fun `bruker organisasjonsnummer naar Enhetsregisteret er utilgjengelig`() {
        Features.override(Features.brukEnhetsregisteret, true)

        assertThat(brevdataService(FakeEnhetsregisterClient(utilgjengelig = true)).hentAnnenMottakerNavn(mottaker))
            .isEqualTo(orgnr.value)
    }
}
