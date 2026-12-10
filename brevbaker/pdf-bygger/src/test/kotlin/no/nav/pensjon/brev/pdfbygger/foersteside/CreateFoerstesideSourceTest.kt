package no.nav.pensjon.brev.pdfbygger.foersteside

import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import no.nav.pensjon.brev.pdfbygger.createFoerstesideSource
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CreateFoerstesideSourceTest {

    private fun create(config: MapApplicationConfig, development: Boolean): FoerstesideSource {
        lateinit var source: FoerstesideSource
        testApplication {
            application { source = createFoerstesideSource(config, development) }
            startApplication()
        }
        return source
    }

    @Test
    fun `bruker dummy-forside lokalt naar url mangler`() {
        assertSame(StubFoersteside, create(MapApplicationConfig(), development = true))
    }

    @Test
    fun `feiler utenfor utvikling naar url mangler`() {
        assertThrows<IllegalStateException> { create(MapApplicationConfig(), development = false) }
    }

    @Test
    fun `bruker foerstesidegenerator naar url er satt`() {
        val config = MapApplicationConfig(
            "foerstesidegenerator.url" to "http://foersteside",
            "foerstesidegenerator.scope" to "api://scope/.default",
            "azureAD.tokenEndpoint" to "http://token",
            "azureAD.clientId" to "klient",
            "azureAD.clientSecret" to "hemmelig",
        )
        assertInstanceOf(FoerstesidegeneratorClient::class.java, create(config, development = false))
    }
}
