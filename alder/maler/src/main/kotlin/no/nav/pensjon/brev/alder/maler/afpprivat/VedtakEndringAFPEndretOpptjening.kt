package no.nav.pensjon.brev.alder.maler.afpprivat

import no.nav.pensjon.brev.alder.maler.Brevkategori
import no.nav.pensjon.brev.alder.maler.brev.FeatureToggles
import no.nav.pensjon.brev.alder.maler.felles.HarDuSpoersmaal
import no.nav.pensjon.brev.alder.maler.felles.RettigheterPersonopplysninger
import no.nav.pensjon.brev.alder.maler.vedlegg.vedleggMaanedligPensjonFoerSkattAFP
import no.nav.pensjon.brev.alder.model.Aldersbrevkoder
import no.nav.pensjon.brev.alder.model.BeloepEndring
import no.nav.pensjon.brev.alder.model.Sakstype
import no.nav.pensjon.brev.alder.model.afpprivat.OpptjeningType
import no.nav.pensjon.brev.alder.model.afpprivat.VedtakEndringAFPEndretOpptjeningDto
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.aFPPrivatBeregning.kompensasjonstillegg
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.aFPPrivatBeregning.totalPensjon
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.opptjeningInfo.antallAarEndretOpptjening
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.opptjeningInfo.endretOpptjeningsAar
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.opptjeningInfo.sisteGyldigeOpptjeningsAar
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.afpPrivatBeregningGjeldende
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.afpPrivatBeregningVedVirk
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.belopEndring
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.borINorge
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.endretOpptjening
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.forsteEtterbetalingsDato
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.harEtterbetaling
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.maanedligPensjonFoerSkattAFP
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.opptjeningType
import no.nav.pensjon.brev.alder.model.afpprivat.selectors.vedtakEndringAFPEndretOpptjeningDto.pesysData.virkFom
import no.nav.pensjon.brev.api.model.ISakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.template.Language
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.equalTo
import no.nav.pensjon.brev.template.dsl.expression.greaterThan
import no.nav.pensjon.brev.template.dsl.expression.isOneOf
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

/**
 * Redigerbar variant av [VedtakEndringAFPEndretOpptjeningAuto]. Innholdet ligger i [EndringAfpPrivatInnhold].
 */
@TemplateModelHelpers
object VedtakEndringAFPEndretOpptjening : RedigerbarTemplate<VedtakEndringAFPEndretOpptjeningDto> {
    override val kode = Aldersbrevkoder.Redigerbar.VEDTAK_ENDRING_AV_AFP_ENDRET_OPPTJENING

    override val featureToggle = FeatureToggles.endringAfpPrivatNyttInnhold.toggle

    override val kategori = Brevkategori.VEDTAK_ENDRING_OG_REVURDERING

    override val brevkontekst: TemplateDescription.Brevkontekst = TemplateDescription.Brevkontekst.VEDTAK

    override val sakstyper: Set<ISakstype> = setOf(Sakstype.AFP_PRIVAT)

    override val template =
        createTemplate(
            languages = languages(Language.Bokmal, Language.Nynorsk, Language.English),
            letterMetadata =
                LetterMetadata(
                    displayTitle = "Vedtak - endring av AFP fordi opptjening er endret",
                    distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
                    brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
                ),
        ) {
            title {
                text(
                    bokmal { +"Vi har beregnet din AFP i privatsektor på nytt" },
                    nynorsk { +"Vi har berekna din AFP i privat sektor på nytt" },
                    english { +"We have recalculated your contractual pension (AFP) in the private sector" },
                )
            }

            outline {
                includePhrase(EndringAfpPrivatInnhold.VedtakOverskrift)

                showIf(pesysData.opptjeningType.equalTo(OpptjeningType.TILVEKST)) {
                    ifNotNull(pesysData.endretOpptjening.sisteGyldigeOpptjeningsAar) {
                        includePhrase(EndringAfpPrivatInnhold.SkatteoppgjoerKlart(it))
                    }
                    includePhrase(EndringAfpPrivatInnhold.BeloepFraVirkningstidspunkt(pesysData.virkFom, pesysData.afpPrivatBeregningVedVirk.totalPensjon))
                }.orShowIf(pesysData.opptjeningType.equalTo(OpptjeningType.KORRIGERING)) {
                    showIf(pesysData.endretOpptjening.antallAarEndretOpptjening.greaterThan(0)) {
                        includePhrase(EndringAfpPrivatInnhold.EndretOpptjening(pesysData.endretOpptjening.endretOpptjeningsAar))
                    }

                    showIf(pesysData.belopEndring.equalTo(BeloepEndring.ENDR_OKT)) {
                        includePhrase(EndringAfpPrivatInnhold.OektPensjon(pesysData.virkFom))
                    }.orShowIf(pesysData.belopEndring.equalTo(BeloepEndring.ENDR_RED)) {
                        includePhrase(EndringAfpPrivatInnhold.RedusertPensjon)
                    }

                    showIf(pesysData.belopEndring.isOneOf(BeloepEndring.ENDR_OKT, BeloepEndring.ENDR_RED)) {
                        includePhrase(EndringAfpPrivatInnhold.BeloepFraNesteMaaned(pesysData.afpPrivatBeregningGjeldende.totalPensjon))
                    }
                }

                includePhrase(EndringAfpPrivatInnhold.Utbetalingstidspunkt)
                includePhrase(EndringAfpPrivatInnhold.HjemmelAfpTilskottsloven6)

                showIf(pesysData.harEtterbetaling) {
                    ifNotNull(pesysData.forsteEtterbetalingsDato) {
                        includePhrase(EndringAfpPrivatInnhold.Etterbetaling(it))
                    }
                }
                includePhrase(EndringAfpPrivatInnhold.Arbeidsinntekt)
                includePhrase(EndringAfpPrivatInnhold.Skatt(pesysData.borINorge, pesysData.afpPrivatBeregningGjeldende.kompensasjonstillegg))
                includePhrase(EndringAfpPrivatInnhold.Klage)
                includePhrase(RettigheterPersonopplysninger)
                includePhrase(HarDuSpoersmaal.alder)
            }

            includeAttachmentIfNotNull(
                vedleggMaanedligPensjonFoerSkattAFP,
                pesysData.maanedligPensjonFoerSkattAFP,
            )
        }
}
