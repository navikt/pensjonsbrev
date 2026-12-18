package no.nav.pensjon.brev.maler.redigerbar

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.redigerbar.BrukerTestBrevDto
import no.nav.pensjon.brev.api.model.maler.redigerbar.BrukerTestBrevDto.DenBesteKaken.*
import no.nav.pensjon.brev.api.model.maler.redigerbar.BrukerTestBrevDto.UtsiktenFraKontoret.*
import no.nav.pensjon.brev.api.model.maler.EmptyVedleggData
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.model.Brevkategori
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.LangBokmal
import no.nav.pensjon.brev.template.Language.*
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brev.template.createAttachment
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.TemplateRootScope.RedigerbartVedlegg
import no.nav.pensjon.brev.template.dsl.expression.equalTo
import no.nav.pensjon.brev.template.dsl.expression.expr
import no.nav.pensjon.brev.template.dsl.expression.format
import no.nav.pensjon.brev.template.dsl.expression.isOneOf
import no.nav.pensjon.brev.template.dsl.expression.not
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.brev.template.saksbehandlervalg
import no.nav.pensjon.brevbaker.api.model.BrevbakerType
import java.time.LocalDate

@TemplateModelHelpers
object BrukerTestBrev : RedigerbarTemplate<BrukerTestBrevDto> {

    override val featureToggle = FeatureToggles.brukertestbrev2025.toggle

    override val kode = Pesysbrevkoder.Redigerbar.BRUKERTEST_BREV_PENSJON_2025
    override val kategori = Brevkategori.INFORMASJONSBREV
    override val brevkontekst = TemplateDescription.Brevkontekst.SAK
    override val sakstyper = Sakstype.all

    override val template = createTemplate(
        languages = languages(Bokmal),
        letterMetadata = LetterMetadata(
            displayTitle = "TEST brev skribenten 2025",
            distribusjonstype = LetterMetadata.Distribusjonstype.ANNET,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        )
    ) {

        val fiksDatoFormattering = saksbehandlervalg("fiksDatoFormattering", "Malendring: dato formattering").bool()
        val fiksSkriveleif = saksbehandlervalg("fiksSkriveleif", "Malendring: skriveleif, ike -> ikke").bool()
        val utsiktenFraKontoret = saksbehandlervalg("utsiktenFraKontoret", "Utsikten fra kontoret").enum<BrukerTestBrevDto.UtsiktenFraKontoret>()
        val denBesteKaken = saksbehandlervalg("denBesteKaken", "Den beste kaken").enum<BrukerTestBrevDto.DenBesteKaken>()
        val kaffemaskinensTilgjengelighet = saksbehandlervalg("kaffemaskinensTilgjengelighet", "Kaffemaskinens tilgjengelighet").bool()
        val kontorplantenTorlill = saksbehandlervalg("kontorplantenTorlill", "Kontorplanten TorLill").bool()

        val simulertPesysData = LocalDate.of(2021, 1, 1).expr()

        title {
            text(
                bokmal { + "Alt i dette brevet er tull" },
            )
        }
        outline {
            title1 {
                text(bokmal { + "Vedtak" })
            }
            paragraph {
                text(
                    bokmal { + "Vi har " + fritekst("dato") + " mottatt søknaden din om " + fritekst("ytelse") + ". Eller kanskje ikke. Dette er nemlig bare et testbrev." },
                )
            }
            title1 {
                text(
                    bokmal { + "Jevnlig inspeksjon kreves" },
                )
            }

            // Simulerer en malendring fra short til long format av en pesysData variabel
            showIf(fiksDatoFormattering.not()) {
                paragraph {
                    numberedList {
                        item {
                            text(
                                bokmal { +"Første gang " + simulertPesysData.format(short = true) + "."}
                            )
                        }
                        item {
                            text(
                                bokmal { +"Og innen " + simulertPesysData.format(short = true) + "." }, FontType.BOLD
                            )
                        }
                    }
                }
            } orShow {
                paragraph {
                    numberedList {
                        item {
                            text(
                                bokmal { +"Første gang " + simulertPesysData.format(short = false) + "."}
                            )
                        }
                        item {
                            text(
                                bokmal { +"Og innen " + simulertPesysData.format(short = false) + "." }, FontType.BOLD
                            )
                        }
                    }
                }
            }

            paragraph {
                list {
                    item {
                        text(
                            bokmal { +"kulepunkt1" }
                        )
                    }
                    item {
                        text(
                            bokmal { +"kulepunkt2" }, FontType.ITALIC
                        )
                    }
                }
            }

            // Simulerer en malendring for fiks av skrivefeil ike -> ikke
            showIf(fiksSkriveleif.not()) {
                paragraph {
                    text(bokmal { + "Sokkelesten på " })
                    text(bokmal { + "kontorbyggets tak" }, FontType.BOLD)
                    text(bokmal { + " krever " })
                    text(bokmal { + "jevnlig inspeksjon" }, FontType.ITALIC)
                    text(
                        bokmal { + " for å unngå opphopning av løv og smuss som kan tette avløpene. Men det er ikke din jobb å verken tenke på eller utføre, så det er ike relevant informasjon for deg." },
                    )
                }
            } orShow {
                paragraph {
                    text(bokmal { + "Sokkelesten på " })
                    text(bokmal { + "kontorbyggets tak" }, FontType.BOLD)
                    text(bokmal { + " krever " })
                    text(bokmal { + "jevnlig inspeksjon" }, FontType.ITALIC)
                    text(
                        bokmal { + " for å unngå opphopning av løv og smuss som kan tette avløpene. Men det er ikke din jobb å verken tenke på eller utføre, så det er ikke relevant informasjon for deg." },
                    )
                }
            }

            showIf(utsiktenFraKontoret.equalTo(MOT_TRAER_OG_NATUR)) {
                title1 {
                    text(
                        bokmal { + "Trær og natur" },
                    )
                }
                paragraph {
                    text(
                        bokmal { + "Fin balanse mellom distraksjon og dagslys." },
                    )
                }
            }.orShowIf(utsiktenFraKontoret.equalTo(MOT_PARKERINGSPLASSEN)) {
                title1 {
                    text(
                        bokmal { + "Parkeringsplassen" },
                    )
                }
                paragraph {
                    text(
                        bokmal { + "Full oversikt over hvem som kommer og går." },
                    )
                }
            }

            ifNotNull(denBesteKaken) { denBesteKaken ->
                showIf(denBesteKaken.isOneOf(GULROTKAKE, RULLEKAKE, OSTEKAKE)) {
                    title1 {
                        showIf(denBesteKaken.equalTo(GULROTKAKE)) {
                            text(
                                bokmal { +"Den beste kaken er gulrotkake" },
                            )
                        }.orShowIf(denBesteKaken.equalTo(RULLEKAKE)) {
                            text(
                                bokmal { +"Den beste kaken er rullekake" },
                            )
                        }.orShowIf(denBesteKaken.equalTo(OSTEKAKE)) {
                            text(
                                bokmal { +"Den beste kaken er ostekake" },
                            )
                        }
                    }
                    paragraph {
                        showIf(denBesteKaken.equalTo(GULROTKAKE)) {
                            text(
                                bokmal { +"Gulrotkake er den beste kaken av alle kaker. Krydret, ærlig, og nesten sunn med 1 av 5 for dagen." },
                            )
                        }.orShowIf(denBesteKaken.equalTo(RULLEKAKE)) {
                            text(
                                bokmal { +"Rullekake er den beste kaken av alle kaker. Praktisk form, upåklagelig konsistens, lavt konfliktnivå." },
                            )
                        }.orShowIf(denBesteKaken.equalTo(OSTEKAKE)) {
                            text(
                                bokmal { +"Ostekake er den beste kaken av alle kaker. En kake som ikke prøver å imponere – den er bare perfekt." },
                            )
                        }
                    }
                }
            }
            showIf(kaffemaskinensTilgjengelighet) {
                title1 {
                    text(
                        bokmal { + "Kaffemaskinens tilgjengelighet" },
                    )
                }
                paragraph {
                    text(
                        bokmal { + "Kaffemaskinen i tredje etasje har gått av med pensjon. Den er erstattet av et bilde av en banan med solbriller. Vi håper det gir deg den samme energien." },
                    )
                }
            }
            showIf(kontorplantenTorlill) {
                title1 {
                    text(
                        bokmal { + "Kontorplanten TorLill" },
                    )
                }
                paragraph {
                    text(
                        bokmal { + "Vi minner om at den store fredsliljen i resepsjonen har fått navn etter en intern navnekonkurranse. Den heter nå TorLill. Du trenger ikke gjøre noe med dette." },
                    )
                }
            }

            title1 {
                text(
                    bokmal { + "Knirkende stoler i rom 4A" },
                )
            }

            // Simulerer en malendring fra short til long format av en pesysData variabel
            showIf(fiksDatoFormattering.not()) {
                paragraph {
                    text(
                        bokmal { + "Noen stoler i 4A har begynt å kommunisere via knirk. Dette er en kjent, men ikke prioritert feil. Første observerte tilfelle var " + simulertPesysData.format(short = true) + "." },
                    )
                }
            } orShow {
                paragraph {
                    text(
                        bokmal { + "Noen stoler i 4A har begynt å kommunisere via knirk. Dette er en kjent, men ikke prioritert feil. Første observerte tilfelle var " + simulertPesysData.format(short = false) + "." },
                    )
                }
            }
            title1 {
                text(
                    bokmal { + "Lurer du på noe?" },
                )
            }
            paragraph {
                text(
                    bokmal { + "Du kan nå oss på 815 493 00 på tirsdager mellom kl 11:03-11:15 hvis det var fullmåne søndag forrige uke." },
                )
            }
        }
        @OptIn(RedigerbartVedlegg::class)
        includeAttachmentRedigerbar(VedleggId("vedlegg1"), testvedleggRedigerbart)
    }
}

private val testvedleggRedigerbart = createAttachment<LangBokmal, EmptyVedleggData>(
    title = {
        text(bokmal { +"Testvedlegg (redigerbart)" })
    },
    includeSakspart = false,
) {
    paragraph { text(bokmal { +"Dette er innholdet i testvedlegget slik det produseres fra malen." }) }
    paragraph {
        val bla = BrevbakerType.Kroner(1000).expr().format()
        table(
            header = {
                column(columnSpan = 1) {
                    text(
                        bokmal {
                            +"Beregning"
                        }
                    )
                }
                column(columnSpan = 1) {
                    text(
                        bokmal {
                            +"Beregning"
                        }
                    )
                }
            }) {
            row {
                cell {
                    text(
                        bokmal { +"Bla" + bla },
                    )
                }
                cell {
                    text(
                        bokmal { +"Bla" + bla },
                    )
                }
            }
            row {
                cell {
                    text(
                        bokmal { +"Bla" + redigerbarData(bla) },
                    )
                }
                cell {
                    text(
                        bokmal { +"Bla" + redigerbarData(bla) },
                    )
                }
            }

        }
    }
}
