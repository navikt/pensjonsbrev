package no.nav.pensjon.brev.maler.fraser

import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.LangBokmal
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope
import no.nav.pensjon.brev.template.dsl.PlainTextOnlyScope
import no.nav.pensjon.brev.template.PlainTextOnlyPhrase
import no.nav.pensjon.brev.template.dsl.expression.format
import no.nav.pensjon.brev.template.dsl.text
import java.time.LocalDate
import java.util.Locale

object PaaminnelseLeveattestTittel : PlainTextOnlyPhrase<LangBokmal>() {
    override fun PlainTextOnlyScope<LangBokmal, Unit>.template() {
        text(bokmal { +"Påminnelse - leveattest" })
    }
}

data class PaaminnelseLeveattestTekst(val frist: Expression<LocalDate>) : OutlinePhrase<LangBokmal>() {
    override fun OutlineOnlyScope<LangBokmal, Unit>.template() {
        paragraph {
            text(bokmal { +"Reminder - Life certificate" }, FontType.BOLD)
            newline()
            text(bokmal { +"Mahnbrief - Lebensbescheinigung" }, FontType.BOLD)
            newline()
            text(bokmal { +"Rappel - Certificat de vie" }, FontType.BOLD)
            newline()
            text(bokmal { +"Recordatorio - Certificado de fe de vida" }, FontType.BOLD)
        }

        title1 { text(bokmal { +"Norsk" }) }
        paragraph {
            text(bokmal { +"Vi viser til tidligere tilsendt leveattest. Fristen for innsendelse av denne er utløpt, og vi sender nå en påminnelse til de vi ikke har mottatt attest fra." })
        }
        paragraph {
            text(bokmal { +"Vedlagt følger en ny leveattest. Vennligst les veiledningen på baksiden før du fyller ut attesten. " })
            text(bokmal { +"Attesten må sendes innen " + frist.format() + "." }, FontType.BOLD)
        }
        paragraph {
            text(bokmal { +"Dersom vi ikke mottar attesten innen denne datoen vil utbetalingen bli stanset. Du vil i så fall motta vedtak om stans av ytelse." })
        }
        paragraph {
            text(bokmal { +"Skulle du ha sendt inn leveattesten i løpet av dagene etter den opprinnelige fristen, kan du se bort fra denne henvendelsen." })
        }

        title1 { text(bokmal { +"English" }) }
        paragraph {
            text(bokmal { +"We have previously sent you a life certificate. The return deadline has expired, and we are now sending a reminder to those we have not received the certificate from." })
        }
        paragraph {
            text(bokmal { +"You will find a new life certificate enclosed. Please read the guidelines on the reverse side before filling out the certificate. " })
            text(bokmal { +"The certificate must be returned within " + frist.format(Locale.UK) + "." }, FontType.BOLD)
        }
        paragraph {
            text(bokmal { +"If we have not received your certificate within this date, your pension payments will cease and you will receive an administrative decision stopping your pension payments." })
        }
        paragraph {
            text(bokmal { +"If you mailed your certificate during the first few days following deadline, please disregard this reminder." })
        }

        title1 { text(bokmal { +"Deutsch" }) }
        paragraph {
            text(bokmal { +"Wir verweisen auf die Lebensbescheinigung, die Sie früher erhalten haben. Die Einsendefrist dieser Bescheinigung ist abgelaufen. Wir schicken jetzt ein Mahnschreiben an alle Personen, von denen wir keine Bescheinigung erhalten haben." })
        }
        paragraph {
            text(bokmal { +"Beigelegt finden Sie ein neues Lebensbescheinigungsformular. Bitte beachten Sie die Hinweise auf der Rückseite, bevor Sie die Bescheinigung ausfüllen. " })
            text(bokmal { +"Die Bescheinigung muß bis spätestens " + frist.format(Locale.GERMAN) + " zurückgeschickt werden." }, FontType.BOLD)
        }
        paragraph {
            text(bokmal { +"Sollten wir die Bescheinigung nicht innerhalb des besagten Datums erhalten, wird die Auszahlung Ihrer Rente eingestellt. In diesem Fall werden Sie einen Bescheid über den Beschluß der eingestellten Rentenzahlung erhalten." })
        }
        paragraph {
            text(bokmal { +"Falls Sie die Lebensbescheinigung im Laufe der ersten Tage nach der ursprünglichen Frist abgeschickt haben, sehen Sie bitte von diesem Mahnschreiben ab." })
        }

        title1 { text(bokmal { +"Français" }) }
        paragraph {
            text(bokmal { +"Veuillez noter que la date de limite de renvoi du certificat de vie a expiré. Nous envoyons maintenant un rappel à ceux dont nous n'avons pas reçu de certificat." })
        }
        paragraph {
            text(bokmal { +"Nous vous joignons un nouveau formulaire. Veuillez lire les instructions portées au verso avant de remplir ce formulaire." })
        }
        paragraph {
            text(bokmal { +"Le certificat de vie devra être adressé avant " + frist.format(Locale.FRENCH) + "." }, FontType.BOLD)
        }
        paragraph {
            text(bokmal { +"Si nous ne recevons pas votre certificat avant cette date, nous cesserons les versements de votre pension. Dans ce cas vous recevrez une décision de cessation de versement de pension." })
        }
        paragraph {
            text(bokmal { +"Au cas où vous auriez envoyé votre certificat de vie dans les jours suivant la date limite fixée à l'origine, nous vous prions de ne pas tenir compte du présent rappel." })
        }

        title1 { text(bokmal { +"Español" }) }
        paragraph {
            text(bokmal { +"Hacemos referencia al certificado de fe de vida que se le ha enviado previamente. El plazo para entregar el certificado ha vencido, y así mandamos un recordatorio a los que no han remitido el certificado." })
        }
        paragraph {
            text(bokmal { +"Le mandamos adjunto un nuevo certificado de fe de vida. Le rogamos que lea atentamente las instrucciones al dorso del certificado antes de rellenarlo." })
        }
        paragraph {
            text(bokmal { +"Debe remitir el certificado antes del " + frist.format(Locale.forLanguageTag("es")) + "." }, FontType.BOLD)
        }
        paragraph {
            text(bokmal { +"Si no recibimos el certificado dentro del mencionado plazo, se suspenderá el pago de la pensión. En este caso, recibirá una resolución de suspensión de pago de la pensión." })
        }
        paragraph {
            text(bokmal { +"Si Vd. hubiera remitido el certificado de fe de vida pocos días después del plazo original, puede descartar este recordatorio." })
        }

        paragraph {
            text(bokmal { +"Sincerely" })
            newline()
            text(bokmal { +"Mit freundlichen Grüßen" })
            newline()
            text(bokmal { +"Salutations distinguées" })
            newline()
            text(bokmal { +"Atentamente" })
        }
    }
}
