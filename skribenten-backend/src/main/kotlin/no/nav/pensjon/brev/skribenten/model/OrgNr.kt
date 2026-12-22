package no.nav.pensjon.brev.skribenten.model

@JvmInline
value class OrgNr(val value: String) {
    init {
        require(NI_SIFFER.matches(value)) { "Organisasjonsnummer må være ni siffer" }
    }

    override fun toString() = value

    companion object {
        private val NI_SIFFER = Regex("\\d{9}")
        private val TSS_ORGNR = Regex("00(\\d{9})")
        private val vekter = listOf(3, 2, 7, 6, 5, 4, 3, 2)

        fun validert(verdi: String): OrgNr? {
            if (verdi.length != 9 || verdi.any { it !in '0'..'9' } || verdi == "000000000") return null
            val vektetSum = vekter.indices.sumOf { vekter[it] * verdi[it].digitToInt() }
            val kontrollsiffer = (11 - vektetSum % 11) % 11
            return if (kontrollsiffer == verdi.last().digitToInt()) OrgNr(verdi) else null
        }

        fun normaliser(orgNr: String): OrgNr? =
            when {
                NI_SIFFER.matches(orgNr) -> OrgNr(orgNr)
                else -> TSS_ORGNR.matchEntire(orgNr)?.groupValues?.get(1)?.let(::OrgNr)
            }
    }
}
