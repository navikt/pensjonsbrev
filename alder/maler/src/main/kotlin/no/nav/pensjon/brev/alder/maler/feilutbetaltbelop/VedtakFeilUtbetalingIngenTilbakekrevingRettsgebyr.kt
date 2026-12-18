package no.nav.pensjon.brev.alder.maler.feilutbetaltbelop

import no.nav.pensjon.brev.alder.maler.Brevkategori
import no.nav.pensjon.brev.alder.maler.brev.FeatureToggles
import no.nav.pensjon.brev.alder.maler.felles.HarDuSpoersmaal
import no.nav.pensjon.brev.alder.maler.felles.RettTilAAKlage
import no.nav.pensjon.brev.alder.maler.felles.RettTilInnsyn
import no.nav.pensjon.brev.alder.maler.felles.dineRettigheterOgMulighetTilAaKlagePensjonStatisk
import no.nav.pensjon.brev.alder.model.Aldersbrevkoder
import no.nav.pensjon.brev.alder.model.Sakstype
import no.nav.pensjon.brev.alder.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.SaksbehandlerValgEnum
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.equalTo
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.brev.template.saksbehandlervalg

private enum class VarselKommentarMottattVia(override val displayText: String) : SaksbehandlerValgEnum {
    brev("Brev som vi mottok"),
    telefon("Telefonsamtale med oss"),
    web("Via Din Pensjon"),
}

@TemplateModelHelpers
object VedtakFeilUtbetalingIngenTilbakekrevingRettsgebyr : RedigerbarTemplate<EmptyRedigerbarBrevdata> {
    override val kode = Aldersbrevkoder.Redigerbar.VEDTAK_FEILUTBET_INGEN_TILBAKEKREVING_RETTSGEBYR
    override val kategori = Brevkategori.FEILUTBETALING
    override val brevkontekst = TemplateDescription.Brevkontekst.VEDTAK
    override val sakstyper = setOf(Sakstype.ALDER)

    override val featureToggle = FeatureToggles.ingenTilbakekrevingAvFeilutbetaltBeloep.toggle

    override val template = createTemplate(
        languages = languages(Bokmal),
        letterMetadata = LetterMetadata(
            displayTitle = "Vedtak - ingen tilbakekreving - beløpet er under fire ganger rettsgebyr",
            distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
            brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
        )
    ) {
        val brukerHarHattVarsel = saksbehandlervalg("brukerHarHattVarsel", "Bruker er varslet om mulig tilbakekreving").bool()
        val mottattVia = this@createTemplate.saksbehandlervalg("mottattVia", "Kommenter mottatt via").enum<VarselKommentarMottattVia>()

        title {
            text(
                bokmal { +"Nav krever ikke tilbake det feilutbetalte beløpet" }
            )
        }

        outline {
            showIf(brukerHarHattVarsel) {

                paragraph {
                    text(
                        bokmal {
                            +"Vi viser til varsel om mulig tilbakekreving av feilutbetalt " + fritekst("ytelse") + " datert " + fritekst("dato") + ", og dine kommentarer til dette "
                        }
                    )


                    showIf(mottattVia.equalTo(VarselKommentarMottattVia.brev)) {
                        text(bokmal { +"i brev som vi mottok" })
                    }.orShowIf(mottattVia.equalTo(VarselKommentarMottattVia.telefon)) {
                        text(bokmal { +"i telefonsamtale med oss" })
                    }.orShowIf(mottattVia.equalTo(VarselKommentarMottattVia.web)) {
                        text(bokmal { +"som du skrev nettløsningen Din Pensjon" })
                    }

                    text(bokmal { +" " + fritekst("dato") + "." })
                }

                paragraph {
                    text(
                        bokmal {
                            +"Det framgår av varselet vårt at vi har satt ned " + fritekst("ytelse") + " din fra " + fritekst("dato") + ", og at det er feilutbetalt " + fritekst("beløp") + " kroner til deg."
                        }
                    )
                }
            }.orShow {
                paragraph {
                    text(
                        bokmal {
                            +"Vi viser til vedtaket vårt av " + fritekst("dato") + ", der vi satte ned " + fritekst("ytelse") + " din fra " + fritekst("dato") + "."
                        }
                    )
                }

                paragraph {
                    text(
                        bokmal {
                            +"Som en følge av dette har du fått " + fritekst("beløp") + " kroner for mye utbetalt."
                        }
                    )
                }
            }

            paragraph {
                text(
                    bokmal {
                        +"Når feilutbetalt beløp er lavere enn fire ganger rettsgebyret, kan vi la være å kreve det tilbake selv om vilkårene for tilbakekreving er oppfylt. Dette framgår av folketrygdloven § 22-15 sjette ledd."
                    }
                )
            }

            paragraph {
                text(
                    bokmal {
                        +"Det feilutbetalte beløpet er lavere enn fire ganger rettsgebyret. Vi krever derfor ikke at du betaler det tilbake."
                    }
                )
            }

            includePhrase(RettTilAAKlage)
            includePhrase(RettTilInnsyn(vedlegg = dineRettigheterOgMulighetTilAaKlagePensjonStatisk))
            includePhrase(HarDuSpoersmaal.alder)
        }
        includeAttachment(dineRettigheterOgMulighetTilAaKlagePensjonStatisk)
    }
}

