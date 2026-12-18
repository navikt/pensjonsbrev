package no.nav.pensjon.brev.brevoppskrift.auth

import com.auth0.jwk.JwkProvider
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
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
    if (principal<DraftUser>() == null) {
        throw ApiFailure(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Innlogging kreves.")
    }

    val values = request.headers.getAll(HttpHeaders.Authorization).orEmpty()
    val parts = values.singleOrNull()?.trim()?.split(Regex("\\s+"), limit = 2)
    val token = parts?.takeIf {
        it.size == 2 && it[0].equals("Bearer", ignoreCase = true) && it[1].isNotBlank() && it[1].none(Char::isWhitespace)
    }?.get(1) ?: throw ApiFailure(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Innlogging kreves.")

    return UserAccessToken(token)
}

fun AuthenticationConfig.draftAuthentication(config: AzureSettings, jwks: JwkProvider) {
    jwt(ENTRA_AUTH) {
        verifier(jwks, config.issuer) {
            withAudience(config.audience.value)
            withClaimPresence("sub")
            withClaimPresence("exp")
            withClaimPresence("nbf")
            withClaimPresence("iat")
        }
        validate { credential ->
            val payload = credential.payload
            val navIdent = payload.getClaim("NAVident").asString()?.takeIf { it.isNotBlank() }
            val name = payload.getClaim("name").asString()?.takeIf { it.isNotBlank() }
            val azp = payload.getClaim("azp").asString()
            if (config.preAuthApps.none { it.clientId.value.equals(azp, ignoreCase = true) } || navIdent == null || name == null) {
                null
            } else {
                DraftUser(
                    navIdent = NavIdent(navIdent),
                    name = AuthorName(name),
                    canEdit = payload.getClaim("groups").asList(String::class.java)?.any { it.equals(config.editorGroupId.value, ignoreCase = true) } == true,
                )
            }
        }
        challenge { _, _ ->
            call.respondProblem(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Innlogging kreves.")
        }
    }
}
