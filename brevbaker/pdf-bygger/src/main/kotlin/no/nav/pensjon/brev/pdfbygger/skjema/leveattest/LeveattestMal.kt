package no.nav.pensjon.brev.pdfbygger.skjema.leveattest

import kotlinx.html.DIV
import kotlinx.html.FlowContent
import kotlinx.html.FlowOrPhrasingContent
import kotlinx.html.br
import kotlinx.html.div
import kotlinx.html.footer
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.header
import kotlinx.html.lang
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.strong
import kotlinx.html.style
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjematype
import no.nav.pensjon.brev.pdfbygger.skjema.Regelbygger
import no.nav.pensjon.brev.pdfbygger.skjema.Skjemabygger
import no.nav.pensjon.brev.pdfbygger.skjema.Skjemamal
import no.nav.pensjon.brev.pdfbygger.skjema.Tekstspraak
import no.nav.pensjon.brev.pdfbygger.skjema.ressurs

internal object LeveattestMal : Skjemamal<Leveattest>(Skjematype.LEVEATTEST, Leveattest::class) {
    override val stoettedeSpraak = setOf(Markup.Spraak.BOKMAL, Markup.Spraak.NYNORSK, Markup.Spraak.ENGLISH)
    override val titler = mapOf(
        Markup.Spraak.BOKMAL to "Leveattest",
        Markup.Spraak.NYNORSK to "Leveattest",
        Markup.Spraak.ENGLISH to "Life certificate",
    )
    override val css = ressurs("leveattest.css")

    override fun Regelbygger<Leveattest>.regler() {
        paakrevd(Leveattest::navn, Leveattest::foedselsnummer, Leveattest::adresse, Leveattest::enhet)
    }

    override fun Skjemabygger<Leveattest>.innhold() {
        side {
            tittel()
            strekkoder()

            seksjon(
                "1 Informasjon om pensjonisten",
                "Information about the pensioner / Informationen über den Rentner/die Rentnerin / Information sur le bénéficiaire de la pension / Información del pensionista",
            )
            div("la-boks") {
                rad(17.0) {
                    celle(93.8) { felt(Leveattest::navn, "1.1 Navn / Name / Name / Nom / Nombre", linjer = 2) }
                    celle {
                        felt(
                            Leveattest::foedselsnummer,
                            "1.2 Fødselsnummer / Norwegian birth number / Norwegische Geburtsnummer / Numéro d’identité en Norvége / Número de identidad en Noruega",
                        )
                    }
                }
                rad(43.7) {
                    celle(93.8) { felt(Leveattest::adresse, "1.3 Adresse / Address / Adresse / Adresse / Dirección", linjer = 7) }
                    celle {
                        etikett("1.4 Hvis adressen er feil, oppgi riktig adresse her / If the address is wrong, please state the correct address here / Sollte die Adresse falsch sein, schreiben sie bitte die korrekte Adresse hier / Si l’adresse n’est pas correcte, notez l’adresse exacte ici / Si la dirección no es correcta, anote la dirección exacta aquí")
                    }
                }
            }

            seksjon(
                "2 Dato og pensjonistens underskrift",
                "Date and pensioner’s signature / Datum und Unterschrift des Rentner/der Rentnerin / Date et signature du bénéficiaire la pension / Fecha y firma del pensionista",
            )
            div("la-boks la-underskrift") {}

            h2("la-seksjon") { +"3 Bekreftelse fra myndigheter eller to vitner" }
            p("la-under la-tolinjer") {
                +"Confirmation from a public authority or two witnesses / Bestätigung einer öffentlichen Behörde / Dienststelle oder von zwei Zeugen /"
                br
                +"Confirmation d’une autorité administrative ou de deux témoins / Confirmación por una autoridad pública o por dos testigos"
            }
            div("la-boks") {
                rad(23.0) {
                    celle {
                        div("la-bekreftelse") {
                            avsnitt(Tekstspraak.BOKMAL, "Vi bekrefter at ovennevnte person er i live pr. dags dato:")
                            avsnitt(Tekstspraak.ENGELSK, "This is to certify that the person mentioned above is alive as of today:")
                            avsnitt(Tekstspraak.TYSK, "Hiermit wird bestätigt, dass die oben genannte Person am heutigen Datum am Leben ist:")
                            avsnitt(Tekstspraak.FRANSK, "Nous certifions que la personne susnommée est en vie à la date présente:")
                            avsnitt(Tekstspraak.SPANSK, "Certificamos que la mencionada persona está viva en la fecha de hoy:")
                        }
                    }
                }
                rad(38.4) {
                    celle {
                        etikett("3.1 Dato, stempel og underskrift fra offentlig myndighet / Date, stamp and signature from a public authority / Datum, Stempel und Unterschrift der öffentlichen Behörde/Dienststelle / Date, signature et cachet de l’autorité administrative / Fecha, sello y firma de la autoridad pública")
                    }
                }
                rad(8.8) {
                    celle(90.8) { etikett("3.2 Vitneunderskrift 1 / Signature of witness 1 / Unterschrift des Zeugen/ der Zeugin 1 / Signature de témoin 1 / Firma de testigo 1") }
                    celle { etikett("3.3 Vitneunderskrift 2 / Signature of witness 2 / Unterschrift des Zeugen/der Zeugin 2 / Signature de témoin 2 / Firma de testigo 2") }
                }
                forBeggeVitner(8.8, "Navn / Name / Name / Nom / Nombre")
                forBeggeVitner(17.5, "Adresse / Address / Adresse / Adresse / Dirección")
                forBeggeVitner(17.4, "Dato og underskrift / Date and signature / Datum und Unterschrift / Date et signature / Fecha y firma")
            }

            h2("la-seksjon") { +"Send blanketten til:" }
            p("la-under") {
                +"Please forward the form to: / Bitte senden Sie die Bescheinigung zu: / Veuillez retourner le formulaire à: / Por favor enviar el formulario a:"
            }
            p("la-adresse") { +"NAV Familie- og pensjonsytelser, Postboks 6600 Etterstad, 0607 Oslo, Norway." }
            footer("la-fot") { +"NAV 21-03.05 Fastsatt 08.2008 Endret 05.2017 PDF-versjon" }
        }

        side {
            tittel()
            div("la-tekst la-innledning") {
                avsnitt(
                    Tekstspraak.BOKMAL,
                    overskrift = "NORSK",
                    tekst = "Innhenting av leveattester er et kontrolltiltak som sikrer at pensjonen utbetales til rett mottaker. Slik reduseres risikoen for feilutbetalinger i forbindelse med dødsfall. Leveattesten skal underskrives av pensjonisten selv. I tillegg skal en offentlig myndighet på pensjonistens hjemsted eller to vitner (to myndige personer) bekrefte at pensjonisten er i live.\nEksempler på myndigheter som kan benyttes til bekreftelse: Norske utenriksstasjoner, lokale trygdemyndigheter, Den norske sjømannskirken, Notarius Publicus, folkeregisteret, politiet eller postkontor. Eventuelle gebyrer forbundet med slik bekreftelse må dekkes av pensjonisten selv.",
                )
                avsnitt(
                    Tekstspraak.ENGELSK,
                    overskrift = "ENGLISH",
                    tekst = "Obtaining Life Certificates is a control measure to ensure that pensions are paid to the right recipient thereby reducing the risk of faulty payments in connection with deaths. The life certificate should be signed by the pensioner himself/herself. In addition, a public authority where the pensioner is living, or two witnesses (two legally capable persons) should confirm that the pensioner is alive.\nExamples of public authorities are: Norwegian foreign stations, local social security authorities, the Norwegian Seamen’s Church, Notary Public, Population Register, the police, or the post office. The pensioner must cover the cost of any fees in connection with the certification.",
                )
                avsnitt(
                    Tekstspraak.TYSK,
                    overskrift = "DEUTSCH",
                    tekst = "Das Einholen von Lebensbescheinigungen ist eine Kontrollmassnahme, die gewährleistet, dass die Rentenzahlung an den richtigen Empfänger erfolgt. Auf diese Weise lässt sich das Risiko für Fehlauszahlungen im Zusammenhang mit Todesfällen reduzieren. Die Lebensbescheinigung ist von dem Rentner/ der Rentnerin eigenhändig zu unterzeichnen. Außerdem ist von einer öffentlichen Behörde am Wohnsitz des Rentners oder von zwei geschäftsfähigen Zeugen zu beglaubigen, dass der Rentner am Leben ist.\nBeispiele von Behörden/Ämtern/Dienststellen, die benutzt werden können: Norwegens Auslandsvertretungen, örtliche Krankenkassen/Versicherungsanstalten, Die norwegische Seemannskirche, Notare, Einwohnermeldeämter, Polizeibehörden und Postämter. Etwaige, mit einer derartigen Bestätigung verbundenen Gebühren, sind vom Rentenempfänger selbst zu erlegen.",
                )
                avsnitt(
                    Tekstspraak.FRANSK,
                    overskrift = "FRANCAIS",
                    tekst = "La délivrance du certificat de vie est une mesure de contrôle pour s’assurer que la pension est versée à la personne qui en est vraiment le bénéficiaire. Le risque de versement indû en cas de décès se trouve ainsi limité. Le certificat de vie doit être revêtu de la propre signature du retraité. En outre, une autorité administrative du lieu de domicile du retraité ou bien deux témoins (deux personnes majeures) doivent certifier que le retraité est vivant. Ambassades et consulats de Norvège, Caisse de sécurité sociale locale, Eglise norvégienne des marins, officiers d’état civil ou de police, fonctionnaires de la poste. Les frais éventuels sont à la charge du bénéficiaire de la pension.",
                )
                avsnitt(
                    Tekstspraak.SPANSK,
                    overskrift = "ESPAÑOL",
                    tekst = "La recogida de certificados de fe de vida es una medida de control que asegura que la pensión sea pagada al beneficiario correspondiente. De este modo, se reduce el riesgo de pagos erróneos en torno a fallecimiento. El pensionista mismo debe firmar el certificado de fe de vida. Además, una autoridad pública en el lugar de residencia del pensionista o dos testigos (dos personas mayores de edad), deben confirmar que el pensionista está vivo.\nEjemplo de autoridades que se pueden utilizar: Las delegaciones diplomáticas noruegas, autoridades locales de seguridad social, La Iglesia Noruega para Marineros, las notarías públicas, los registros civiles, la policía o las oficinas de correos. El pensionista mismo tiene que pagar las posibles tasas relacionadas con esta certificación.",
                )
            }

            h2("la-viktig") {
                +"Viktig / "
                spraak(Tekstspraak.ENGELSK, "Important")
                +" / "
                spraak(Tekstspraak.TYSK, "Wichtig")
                +" / "
                spraak(Tekstspraak.FRANSK, "Important")
                +" / "
                spraak(Tekstspraak.SPANSK, "Importante")
            }
            div("la-tekst la-viktigboks") {
                avsnitt(
                    Tekstspraak.BOKMAL,
                    tekst = "Leveattesten må underskrives av pensjonisten selv og bekreftes av en offentlig myndighet eller av to myndige personer (vitner). Dersom leveattesten ikke sendes inn, eller den mangler nødvendig bekreftelse, vil utbetalingen av pensjonen bli stanset.",
                )
                avsnitt(
                    Tekstspraak.ENGELSK,
                    tekst = "The life certificate should be signed by the pensioner her/himself and confirmed by a public authority or by two legally capable persons (witnesses). If the life certificate has not been forwarded, or if the necessary confirmation has not been provided, the payment of the pension will be stopped.",
                )
                avsnitt(
                    Tekstspraak.TYSK,
                    tekst = "Die Lebensbescheinigung ist von dem Rentner/der Retnerin zu unterzeichnen und einer öffentlichen Behörde oder von zwei geschäftsfähigen Personen (Zeugen) zu beglaubigen. Falls die Lebensbescheinigung nicht eingesandt wird oder die erforderliche Beglaubigung fehlt, wird die Auszahlung der Rente gestoppt.",
                )
                avsnitt(
                    Tekstspraak.FRANSK,
                    tekst = "Le certificat de vie doit être signé par le bénéficiaire de la pension et confirmé par une autorité administrative ou bien par deux personnes majeures (témoins). En l’absence de certificat de vie, ou bien si le certificat de vie n’est pas revêtu de l’attestation requise, le versement de la pension cessera.",
                )
                avsnitt(
                    Tekstspraak.SPANSK,
                    tekst = "El certificado de fe de vida debe ser firmado por el pensionista y confirmado por una autoridad pública o por dos personas mayores de edad (testigos). Si no se envía el certificado de fe de vida o si falta la confirmación, los pagos de la pensión serán parados.",
                )
            }
            footer("la-fot") { +"NAV 21-03.05 Fastsatt 08.2008 Endret 01.2017 PDF-versjon" }
        }
    }

    context(skjema: Skjemabygger<Leveattest>)
    private fun FlowContent.strekkoder() = with(skjema) {
        val foedselsnummer = verdi(Leveattest::foedselsnummer)?.verdi
        val enhet = verdi(Leveattest::enhet)?.verdi
        val id = if (foedselsnummer != null && enhet != null) foedselsnummer + enhet else null

        strekkode("la-strekkode-topp", data = id, modulMm = 0.2152, hoeydeMm = 6.7)
        strekkode("la-strekkode-side", data = id?.let { "IY_05_410$it" }, modulMm = 0.2693, hoeydeMm = 8.38, etikett = enhet)
    }

    private fun FlowContent.tittel() = header("la-hode") {
        h1("la-tittel") {
            lang = Tekstspraak.BOKMAL.kode
            +"Leveattest"
        }
        p("la-undertittel") {
            spraak(Tekstspraak.ENGELSK, "Life Certificate")
            +" / "
            spraak(Tekstspraak.TYSK, "Lebensbescheinigung")
            +" /"
            br
            spraak(Tekstspraak.FRANSK, "Certificat de vie")
            +" / "
            spraak(Tekstspraak.SPANSK, "Certificado de fe de vida")
        }
    }

    private fun FlowContent.seksjon(tittel: String, undertittel: String) {
        h2("la-seksjon") { +tittel }
        p("la-under la-smal") { +undertittel }
    }

    private fun FlowContent.rad(hoeydeMm: Double, innhold: DIV.() -> Unit) = div("la-rad") {
        style = "height: ${hoeydeMm}mm"
        innhold()
    }

    private fun FlowContent.celle(breddeMm: Double? = null, innhold: DIV.() -> Unit) = div("la-celle") {
        if (breddeMm != null) style = "flex: 0 0 ${breddeMm}mm"
        innhold()
    }

    private fun FlowContent.etikett(tekst: String) = div("skjema-label") { +tekst }

    private fun FlowContent.forBeggeVitner(hoeydeMm: Double, tekst: String) = rad(hoeydeMm) {
        celle(90.8) { etikett(tekst) }
        celle { etikett(tekst) }
    }

    private fun FlowContent.avsnitt(spraak: Tekstspraak, tekst: String, overskrift: String? = null) = p {
        lang = spraak.kode
        if (overskrift != null) {
            strong { +"$overskrift:" }
            +" "
        }
        tekst.split("\n").forEachIndexed { indeks, linje ->
            if (indeks > 0) br
            +linje
        }
    }

    private fun FlowOrPhrasingContent.spraak(spraak: Tekstspraak, tekst: String) = span {
        lang = spraak.kode
        +tekst
    }
}
