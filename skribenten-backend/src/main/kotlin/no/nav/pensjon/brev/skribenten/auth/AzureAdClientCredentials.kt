package no.nav.pensjon.brev.skribenten.auth

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.bearerAuth

class AzureAdClientCredentialsAuthorizationException(val error: TokenResponse.ErrorResponse) : Exception(
    "Feil ved henting av systemtoken correlation_id: ${error.correlation_id} Error codes:${error.error_codes}"
)

class AzureAdClientCredentialsConfig {
    lateinit var scope: String
    lateinit var appTokenService: AppTokenService
}

val AzureAdClientCredentials = createClientPlugin("AzureAdClientCredentials", ::AzureAdClientCredentialsConfig) {
    val scope = pluginConfig.scope
    val appTokenService = pluginConfig.appTokenService

    onRequest { request, _ ->
        request.apply { bearerAuth(appTokenService.getClientCredentialsToken(scope).accessToken) }
    }
}
