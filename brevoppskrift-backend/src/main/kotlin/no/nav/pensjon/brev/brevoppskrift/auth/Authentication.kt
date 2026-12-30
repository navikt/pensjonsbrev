package no.nav.pensjon.brev.brevoppskrift.auth

import com.auth0.jwk.JwkProvider
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.parseAuthorizationHeader
import io.ktor.server.auth.principal
import io.ktor.server.auth.AuthenticationConfig
import io.ktor.server.auth.jwt.jwt
import no.nav.pensjon.brev.brevoppskrift.AzureConfig
import no.nav.pensjon.brev.brevoppskrift.api.ApiFailure
import no.nav.pensjon.brev.brevoppskrift.api.respondProblem

const val ENTRA_AUTH = "entra"

interface AzureSettings {
    val issuer: String
    val audience: EntraAudience
    val jwksUri: String
    val preAuthApps: List<AzureConfig.PreAuthorizedApp>
    val editorGroupId: EntraGroupId
}

data class DraftUser(
    val navIdent: NavIdent,
    val name: AuthorName,
    val canEdit: Boolean,
)

class UserAccessToken internal constructor(private val value: String) {
    internal fun rawValue(): String = value

    override fun toString() = "[redacted]"
}

fun ApplicationCall.validatedBearerToken(): UserAccessToken {
    val header = request.parseAuthorizationHeader() as? HttpAuthHeader.Single
    if (principal<DraftUser>() == null || header == null) {
        throw ApiFailure(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Innlogging kreves.")
    }
    return UserAccessToken(header.blob)
}

fun AuthenticationConfig.draftAuthentication(config: AzureSettings, jwks: JwkProvider) {
    jwt(ENTRA_AUTH) {
        verifier(jwks, config.issuer) {
            withAudience(config.audience.value)
            listOf("sub", "exp", "nbf", "iat").forEach(::withClaimPresence)
        }
        validate { credential ->
            val payload = credential.payload
            fun claim(name: String) = payload.getClaim(name).asString()?.takeIf { it.isNotBlank() }

            val isPreAuthorized = config.preAuthApps.any { it.clientId.value.equals(claim("azp"), ignoreCase = true) }
            val navIdent = claim("NAVident")
            val name = claim("name")
            if (!isPreAuthorized || navIdent == null || name == null) return@validate null

            val groups = payload.getClaim("groups").asList(String::class.java).orEmpty()
            DraftUser(
                navIdent = NavIdent(navIdent),
                name = AuthorName(name),
                canEdit = groups.any { it.equals(config.editorGroupId.value, ignoreCase = true) },
            )
        }
        challenge { _, _ ->
            call.respondProblem(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Innlogging kreves.")
        }
    }
}
