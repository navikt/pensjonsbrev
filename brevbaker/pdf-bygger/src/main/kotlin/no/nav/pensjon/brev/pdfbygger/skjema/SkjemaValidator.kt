package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode

data class Valideringsfeil(val path: String, val melding: String)

object SkjemaVerdier {
    private val segment = Regex("""([^.\[\]]+)(?:\[(\d+)])?""")

    fun hent(modell: JsonNode, path: String): JsonNode? =
        path.split('.').fold(modell as JsonNode?) { node, del ->
            val match = segment.matchEntire(del) ?: return null
            val neste = node?.get(match.groupValues[1])
            val indeks = match.groupValues[2]
            if (indeks.isEmpty()) neste else neste?.get(indeks.toInt())
        }?.takeUnless { it.isNull || it.isMissingNode }

    fun tekst(modell: JsonNode, path: String): String? = hent(modell, path)?.asText()?.takeIf { it.isNotEmpty() }

    fun antall(modell: JsonNode, path: String): Int = hent(modell, path)?.size() ?: 0
}

object SkjemaValidator {

    fun valider(spec: SkjemaModellSpec, modell: JsonNode): List<Valideringsfeil> =
        konkretePaths(spec, modell).flatMap { (path, felt) -> validerFelt(felt, path, modell) }

    private fun konkretePaths(spec: SkjemaModellSpec, modell: JsonNode): List<Pair<String, FeltSpec>> =
        spec.bladfelter().flatMap { felt -> utvid(felt.path, modell).map { it to felt } }

    private fun utvid(mal: String, modell: JsonNode): List<String> {
        val i = mal.indexOf("[]")
        if (i < 0) return listOf(mal)
        val liste = mal.substring(0, i)
        return (0 until SkjemaVerdier.antall(modell, liste)).flatMap { n ->
            utvid(mal.replaceFirst("[]", "[$n]"), modell)
        }
    }

    private fun validerFelt(felt: FeltSpec, path: String, modell: JsonNode): List<Valideringsfeil> {
        val verdi = SkjemaVerdier.hent(modell, path)
        val tekst = verdi?.asText()?.takeIf { it.isNotEmpty() }
        val feil = mutableListOf<String>()

        if (felt.readonly) {
            if (tekst != null && !(felt.type == FeltType.BOOLEAN && verdi.asBoolean().not())) {
                feil += "Feltet skal ikke fylles ut av Nav"
            }
            return feil.map { Valideringsfeil(path, it) }
        }
        if (felt.required && (tekst == null || (felt.type == FeltType.BOOLEAN && !verdi.asBoolean()))) {
            feil += "Feltet er påkrevd"
        }
        if (tekst != null) {
            felt.maxLength?.takeIf { tekst.length > it }?.let { feil += "Maks $it tegn" }
            felt.maxLines?.takeIf { tekst.lines().size > it }?.let { feil += "Maks $it linjer" }
            felt.maxLineLength?.takeIf { maks -> tekst.lines().any { it.length > maks } }?.let { feil += "Maks $it tegn per linje" }
            felt.pattern?.takeIf { !Regex(it.regex).matches(tekst) }?.let { feil += it.message }
            if (felt.type == FeltType.ENUM && felt.options.none { it.value == tekst }) {
                feil += "Ugyldig valg"
            }
        }
        return feil.map { Valideringsfeil(path, it) }
    }
}
