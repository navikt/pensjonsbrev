package no.nav.pensjon.brev.pdfbygger.skjema.e001

import no.nav.pensjon.brev.pdfbygger.skjema.DisplayName
import no.nav.pensjon.brev.pdfbygger.skjema.MaxLength
import no.nav.pensjon.brev.pdfbygger.skjema.MaxLineLength
import no.nav.pensjon.brev.pdfbygger.skjema.MaxLines
import no.nav.pensjon.brev.pdfbygger.skjema.Pattern
import no.nav.pensjon.brev.pdfbygger.skjema.Readonly
import no.nav.pensjon.brev.pdfbygger.skjema.Required
import java.math.BigDecimal
import java.time.LocalDate

data class E001Skjema(
    @MaxLength(2) val landkode: String? = "N",
    @Required val formaal: Formaal? = null,
    @Required val angaaende: Personkategori? = null,
    val mottakerInstitusjon: Institusjon = Institusjon(),
    val trygdede: Trygdede = Trygdede(),
    @MaxLength(60) val statsborgerskap: String? = null,
    val foedsel: Foedsel = Foedsel(),
    val personnummer: Personnummer = Personnummer(),
    val adresse: Adresse = Adresse(),
    val journal: Journal = Journal(),
    val forsoergede: Forsoerget = Forsoerget(),
    val anmodning: Anmodning = Anmodning(),
    val endredeForutsetninger: EndredeForutsetninger = EndredeForutsetninger(),
    @MaxLength(300) @MaxLines(3) @MaxLineLength(100) val diverse: String? = null,
    val utfyllendeInstitusjon: UtfyllendeInstitusjon = UtfyllendeInstitusjon(),
    @Readonly val delB: DelB = DelB(),
) {
    enum class Formaal(override val displayName: String) : DisplayName {
        ANMODNING_OM_OPPLYSNINGER("Anmodning om opplysninger"),
        MEDDELELSE_AV_OPPLYSNINGER("Meddelelse av opplysninger"),
        ANMODNING_OM_BLANKETTER("Anmodning om blanketter"),
        PAAMINNELSE("Påminnelse"),
    }

    enum class Personkategori(override val displayName: String) : DisplayName {
        ARBEIDSTAKER("en arbeidstaker"),
        SELVSTENDIG_NAERINGSDRIVENDE("en selvstendig næringsdrivende"),
        GRENSEARBEIDER("en grensearbeider"),
        PENSJONIST("en pensjonist"),
        PENSJONSSOEKER("en pensjonssøker"),
        ARBEIDSLOES("en arbeidsløs person"),
        FORSOERGET("en forsørget person"),
    }

    enum class Kjoenn(override val displayName: String) : DisplayName {
        M("M"),
        F("F"),
    }

    enum class Anmodningstype(override val displayName: String) : DisplayName {
        ANMODNING("Anmodning"),
        PAAMINNELSE("Påminnelse om anmodning"),
    }

    data class Institusjon(
        @MaxLength(70) val navn: String? = null,
        @MaxLength(30) val nummer: String? = null,
        @MaxLength(140) @MaxLines(2) @MaxLineLength(70) val adresse: String? = null,
    )

    data class Trygdede(
        @Required @MaxLength(60) val etternavn: String? = null,
        @Required @MaxLength(60) val fornavn: String? = null,
        @MaxLength(60) val tidligereNavn: String? = null,
        val kjoenn: Kjoenn? = null,
    )

    data class Foedsel(
        @Required val foedselsdato: LocalDate? = null,
        @MaxLength(50) val foedested: String? = null,
        @MaxLength(50) val provins: String? = null,
        @MaxLength(3) val land: String? = null,
    )

    data class Personnummer(
        @Pattern("[0-9]{11}", "Fødselsnummer må være 11 siffer") val senderInstitusjon: String? = null,
        @MaxLength(30) val mottakerInstitusjon: String? = null,
    )

    data class Adresse(
        @MaxLength(80) val adresse: String? = null,
        @MaxLength(20) val telefon: String? = null,
    )

    data class Journal(
        @MaxLength(40) val stoenadstype: String? = null,
        @MaxLength(30) val journalnummerSender: String? = null,
        @MaxLength(30) val journalnummerMottaker: String? = null,
    )

    data class Forsoerget(
        @MaxLength(60) val etternavn: String? = null,
        @MaxLength(60) val fornavn: String? = null,
        @MaxLength(60) val tidligereNavn: String? = null,
        @MaxLength(40) val foedested: String? = null,
        val foedselsdato: LocalDate? = null,
        val kjoenn: Kjoenn? = null,
        @MaxLength(30) val statsborgerskap: String? = null,
        @Pattern("[0-9]{11}", "Fødselsnummer må være 11 siffer") val personnummerSender: String? = null,
        @MaxLength(30) val personnummerMottaker: String? = null,
        @MaxLength(160) @MaxLines(2) @MaxLineLength(80) val adresse: String? = null,
    )

    data class Anmodning(
        val type: Anmodningstype? = null,
        val gjelderFelt2: Boolean = false,
        val gjelderFelt8: Boolean = false,
        val blanketter: Boolean = false,
        @MaxLength(80) val blankettListe: String? = null,
        val dokumenter: Boolean = false,
        @MaxLength(80) val dokumentListe: String? = null,
        val opplysninger: Boolean = false,
        @MaxLength(80) val opplysningListe: String? = null,
        @MaxLength(80) val aarsak: String? = null,
    )

    data class EndredeForutsetninger(
        val totalBeloepFoerSkatt: BigDecimal? = null,
        val endringFraDato: LocalDate? = null,
        @MaxLength(80) val beskrivelse: String? = null,
    )

    data class UtfyllendeInstitusjon(
        @MaxLength(60) val betegnelse: String? = null,
        @MaxLength(30) val nummer: String? = null,
        @MaxLength(120) @MaxLines(2) @MaxLineLength(60) val adresse: String? = null,
        val dato: LocalDate? = null,
    )

    data class DelB(
        val svar: Svar = Svar(),
        val avslag: Svar = Svar(),
        @MaxLines(3) @MaxLineLength(100) val diverse: String? = null,
        val mottattDato: LocalDate? = null,
        val bekreftelseDato: LocalDate? = null,
        val institusjon: UtfyllendeInstitusjon = UtfyllendeInstitusjon(),
    )

    data class Svar(
        val henvendelseAv: String? = null,
        val dato: LocalDate? = null,
        val blanketter: Boolean = false,
        val blankettListe: String? = null,
        val dokumenter: Boolean = false,
        val dokumentListe: String? = null,
        val opplysninger: Boolean = false,
        val opplysningListe: String? = null,
    )
}
