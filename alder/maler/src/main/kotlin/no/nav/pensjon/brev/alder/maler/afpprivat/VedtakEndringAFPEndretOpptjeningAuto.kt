package no.nav.pensjon.brev.alder.maler.afpprivat

import no.nav.pensjon.brev.alder.maler.brev.FeatureToggles
import no.nav.pensjon.brev.alder.maler.felles.HarDuSpoersmaal
import no.nav.pensjon.brev.alder.maler.felles.RettigheterPersonopplysninger
import no.nav.pensjon.brev.alder.maler.vedlegg.vedleggMaanedligPensjonFoerSkattAFP
import no.nav.pensjon.brev.alder.model.Aldersbrevkoder
import no.nav.pensjon.brev.alder.model.BeloepEndring
import no.nav.pensjon.brev.alder.model.afpprivat.OpptjeningType
import no.nav.pensjon.brev.alder.model.afpprivat.VedtakEndringAFPEndretOpptjeningAutoDto
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.aFPPrivatBeregning.kompensasjonstillegg
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.aFPPrivatBeregning.totalPensjon
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.opptjeningInfo.antallAarEndretOpptjening
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.opptjeningInfo.endretOpptjeningsAar
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.opptjeningInfo.sisteGyldigeOpptjeningsAar
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.afpPrivatBeregningGjeldende
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.afpPrivatBeregningVedVirk
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.belopEndring
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.borINorge
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.endretOpptjening
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.forsteEtterbetalingsDato
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.harEtterbetaling
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.maanedligPensjonFoerSkattAFP
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.opptjeningType
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningAutoDto.virkFom
import no.nav.pensjon.brev.template.AutobrevTemplate
import no.nav.pensjon.brev.template.Language
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.enabled
import no.nav.pensjon.brev.template.dsl.expression.equalTo
import no.nav.pensjon.brev.template.dsl.expression.expr
import no.nav.pensjon.brev.template.dsl.expression.greaterThan
import no.nav.pensjon.brev.template.dsl.expression.isOneOf
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

// MF_000240
@TemplateModelHelpers
object VedtakEndringAFPEndretOpptjeningAuto :
    AutobrevTemplate<VedtakEndringAFPEndretOpptjeningAutoDto> {
    override val kode = Aldersbrevkoder.AutoBrev.VEDTAK_ENDRING_AV_AFP_ENDRET_OPPTJENING_AUTO

    override val template =
        createTemplate(
            languages = languages(Language.Bokmal, Language.Nynorsk, Language.English),
            letterMetadata =
                LetterMetadata(
                    displayTitle = "Vedtak - endring av AFP privat fordi opptjening er endret",
                    distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
                    brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
                ),
        ) {
            title {
                text(
                    bokmal { +"Vi har beregnet din AFP i privat sektor på nytt" },
                    nynorsk { +"Vi har berekna din AFP i privat sektor på nytt" },
                    english { +"We have recalculated your contractual pension (AFP) in the private sector" },
                )
            }

            outline {
                includePhrase(EndringAfpPrivatInnhold.VedtakOverskrift)

                showIf(opptjeningType.equalTo(OpptjeningType.TILVEKST)) {
                    ifNotNull(endretOpptjening.sisteGyldigeOpptjeningsAar) {
                        includePhrase(EndringAfpPrivatInnhold.SkatteoppgjoerKlart(it))
                    }
                    includePhrase(EndringAfpPrivatInnhold.BeloepFraVirkningstidspunkt(virkFom, afpPrivatBeregningVedVirk.totalPensjon))
                }.orShowIf(opptjeningType.equalTo(OpptjeningType.KORRIGERING)) {
                    showIf(endretOpptjening.antallAarEndretOpptjening.greaterThan(0)) {
                        includePhrase(EndringAfpPrivatInnhold.EndretOpptjening(endretOpptjening.endretOpptjeningsAar))
                    }

                    showIf(belopEndring.equalTo(BeloepEndring.ENDR_OKT)) {
                        includePhrase(EndringAfpPrivatInnhold.OektPensjon(virkFom))
                    }.orShowIf(belopEndring.equalTo(BeloepEndring.ENDR_RED)) {
                        includePhrase(EndringAfpPrivatInnhold.RedusertPensjon)
                    }

                    showIf(belopEndring.isOneOf(BeloepEndring.ENDR_OKT, BeloepEndring.ENDR_RED)) {
                        includePhrase(EndringAfpPrivatInnhold.BeloepFraNesteMaaned(afpPrivatBeregningGjeldende.totalPensjon))
                    }
                }

                includePhrase(EndringAfpPrivatInnhold.Utbetalingstidspunkt)
                includePhrase(EndringAfpPrivatInnhold.HjemmelAfpTilskottsloven6)

                showIf(FeatureToggles.endringAfpPrivatNyttInnhold.toggle.expr().enabled()) {
                    showIf(harEtterbetaling) {
                        ifNotNull(forsteEtterbetalingsDato) {
                            includePhrase(EndringAfpPrivatInnhold.Etterbetaling(it))
                        }
                    }
                    includePhrase(EndringAfpPrivatInnhold.Arbeidsinntekt)
                    includePhrase(EndringAfpPrivatInnhold.Skatt(borINorge, afpPrivatBeregningGjeldende.kompensasjonstillegg))
                }
                includePhrase(EndringAfpPrivatInnhold.Klage)
                includePhrase(RettigheterPersonopplysninger)
                includePhrase(HarDuSpoersmaal.afpPrivat)
            }

            includeAttachmentIfNotNull(
                vedleggMaanedligPensjonFoerSkattAFP,
                maanedligPensjonFoerSkattAFP,
            )
        }
}