package no.nav.pensjon.brev.brevoppskrift

import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import no.nav.pensjon.brev.brevoppskrift.lagring.DatabaseConfig
import no.nav.pensjon.brev.brevoppskrift.lagring.DatabaseSettings
import no.nav.pensjon.brev.brevoppskrift.auth.AzureSettings
import java.net.URI
import no.nav.pensjon.brev.brevoppskrift.auth.EntraAudience
import no.nav.pensjon.brev.brevoppskrift.auth.EntraClientId
import no.nav.pensjon.brev.brevoppskrift.auth.EntraGroupId
import no.nav.pensjon.brev.brevoppskrift.integrasjoner.*

@Serializable
data class BrevoppskriftConfig(
    val azure: AzureConfig,
    val database: DatabaseConfig,
    val integrations: IntegrationsConfig = IntegrationsConfig(),
    val skribentenStatistics: SkribentenStatisticsConfig,
) : AzureSettings by azure, DatabaseSettings by database, NotificationSettings by integrations, ExternalIntegrationSettings by integrations

@Serializable
data class AzureConfig(
    override val issuer: String,
    override val audience: EntraAudience,
    override val jwksUri: String,
    val tokenEndpoint: String,
    val clientSecret: String,
    @Serializable(with = PreAuthorizedAppsSerializer::class)
    override val preAuthApps: List<PreAuthorizedApp>,
    override val editorGroupId: EntraGroupId,
) : AzureSettings {
    init {
        require(listOf(issuer, audience.value, jwksUri, tokenEndpoint, clientSecret, editorGroupId.value).all { it.isNotBlank() }) {
            "Azure configuration must not be blank"
        }
        val tokenUri = runCatching { URI(tokenEndpoint) }.getOrNull()
        require(tokenUri != null && tokenUri.scheme == "https" && !tokenUri.host.isNullOrBlank() &&
            tokenUri.userInfo == null && tokenUri.query == null && tokenUri.fragment == null
        ) { "Azure token endpoint must be an HTTPS URL" }
    }

    override fun toString() =
        "AzureConfig(issuer=$issuer, audience=$audience, jwksUri=$jwksUri, tokenEndpoint=$tokenEndpoint, clientSecretConfigured=${clientSecret.isNotBlank()}, preAuthApps=$preAuthApps, editorGroupId=$editorGroupId)"

    @Serializable
    data class PreAuthorizedApp(val name: String, val clientId: EntraClientId)
}

@Serializable
data class SkribentenStatisticsConfig(
    val baseUrl: String,
    val scope: String,
) {
    init {
        val uri = runCatching { URI(baseUrl) }.getOrNull()
        require(
            uri != null &&
                uri.scheme in setOf("http", "https") &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null &&
                uri.query == null &&
                uri.fragment == null &&
                uri.path in setOf("", "/") &&
                scope.startsWith("api://") &&
                scope.endsWith("/.default") &&
                scope.none(Char::isWhitespace)
        ) { "Skribenten statistics requires a valid base URL and scope" }
    }
}

// HOCON exposes the Nais environment variable as a JSON string, not a list, to Ktor getAs.
object PreAuthorizedAppsSerializer : KSerializer<List<AzureConfig.PreAuthorizedApp>> {
    override val descriptor = PrimitiveSerialDescriptor("PreAuthorizedApps", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): List<AzureConfig.PreAuthorizedApp> =
        Json.decodeFromString(decoder.decodeString())

    override fun serialize(encoder: Encoder, value: List<AzureConfig.PreAuthorizedApp>) {
        encoder.encodeString(Json.encodeToString(value))
    }
}

@Serializable
data class IntegrationsConfig(
    override val webUrl: WorkshopUrl = WorkshopUrl("https://pensjon-brevoppskrift.intern.dev.nav.no"),
    override val vertex: VertexConfig = VertexConfig(),
    override val slackWebhookUrl: SlackWebhookUrl? = null,
    override val github: GitHubConfig = GitHubConfig(),
) : NotificationSettings, ExternalIntegrationSettings

@Serializable
data class VertexConfig(
    val projectId: VertexProjectId? = null,
    val location: VertexLocation? = null,
    val model: VertexModelId? = null,
) {
    init {
        require(listOf(projectId, location, model).all { it == null } ||
            listOf(projectId?.value, location?.value, model?.value).all { it != null && it !in setOf(".", "..") && PATH_SEGMENT_PATTERN.matches(it) }
        ) { "Vertex requires valid projectId, location and model" }
    }

    private companion object {
        val PATH_SEGMENT_PATTERN = Regex("[A-Za-z0-9_.-]+")
    }
}

@Serializable
data class GitHubConfig(
    val appId: GitHubAppId? = null,
    val installationId: GitHubInstallationId? = null,
    val privateKey: String? = null,
) {
    val enabled: Boolean get() = appId != null

    init {
        require(listOf(appId, installationId, privateKey).all { it == null } ||
            (appId != null && installationId != null && !privateKey.isNullOrBlank() &&
                listOf(appId.value, installationId.value).all { Regex("[1-9][0-9]*").matches(it) })
        ) { "GitHub requires valid appId, installationId and privateKey" }
    }

    override fun toString() = "GitHubConfig(appId=$appId, installationId=$installationId, privateKeyConfigured=${privateKey != null})"
}
