package no.nav.pensjon.brev.pdfbygger.foersteside

fun interface FoerstesideSource {
    suspend fun createFoersteside(request: GenererFoerstesideRequest): ByteArray
}

data class GenererFoerstesideRequest(
    val spraakkode: Spraakkode,
    val netsPostboks: String,
    val bruker: Bruker,
    val tema: String,
    val arkivtittel: String,
    val vedleggsliste: List<String>,
    val navSkjemaId: String?,
    val overskriftstittel: String,
    val dokumentlisteFoersteside: List<String>,
    val foerstesidetype: Foerstesidetype,
    val enhetsnummer: String,
    val arkivsak: Arkivsak,
) {
    data class Bruker(val brukerId: String, val brukerType: BrukerType = BrukerType.PERSON)
    enum class BrukerType { PERSON, ORGANISASJON }
    enum class Foerstesidetype { ETTERSENDELSE, LOESPOST, SKJEMA, NAV_INTERN }
    data class Arkivsak(val arkivsaksnummer: String, val arkivsaksystem: String = "PSAK")
    enum class Spraakkode { NB, NN, EN }
}

data class GenererFoerstesideResponse(val foersteside: ByteArray, val loepenummer: String)
