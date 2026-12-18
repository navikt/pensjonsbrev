package no.nav.pensjon.brev.api.model.maler.ufoerApi.felles

import java.time.LocalDate

data class Kravhode(
    val virkFom: LocalDate,
    val mottattDato: LocalDate,
    val kravFremsattDato: LocalDate?,
    val arsak: Arsak,
    val konvertertFraUforepensjon: Boolean,
    val kravGjelder: KravGjelder,
    val harBtKravlinje: Boolean,
    )
{
    enum class Arsak {
        OMGJ_ETTER_KLAGE,
        OMGJ_ETTER_ANKE,
        SOKNAD_BT,
        ENDRING_IFU,
        ENDRET_INNTEKT,
        BARN_ENDRET_INNTEKT,
        EPS_ENDRET_INNTEKT,
        BEGGE_FOR_END_IN,
        ANNEN_FOR_END_IN,
        INSTOPPHOLD,
        SIVILSTANDSENDRING,
        ANNEN,
    }

    enum class KravGjelder {
        SOK_UU,
        SOK_YS,
        ANNEN,
    }
}