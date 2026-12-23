package no.nav.pensjon.brev.maler.ufore.extensions

import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Barnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggFellesbarn.antallBarn
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggFellesbarn.innvilget
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggFellesbarn.netto
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggSerkullsbarn.antallBarn
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggSerkullsbarn.innvilget
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggSerkullsbarn.netto
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.btFellesbarn
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.btSerkullsbarn
import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.dsl.expression.and
import no.nav.pensjon.brev.template.dsl.expression.equalTo
import no.nav.pensjon.brev.template.dsl.expression.expr
import no.nav.pensjon.brev.template.dsl.expression.greaterThan
import no.nav.pensjon.brev.template.dsl.expression.ifElse
import no.nav.pensjon.brev.template.dsl.expression.ifNull
import no.nav.pensjon.brev.template.dsl.expression.notNull
import no.nav.pensjon.brev.template.dsl.expression.or
import no.nav.pensjon.brev.template.dsl.expression.safe


fun Expression<Barnetillegg>.btFellesInnvilgetMenIkkeUtbetalt(): Expression<Boolean> = this.btFellesbarn.safe { innvilget and netto.equalTo(0) }.ifNull(false)
fun Expression<Barnetillegg>.btSerkullInnvilgetMenIkkeUtbetalt(): Expression<Boolean> = this.btSerkullsbarn.safe { innvilget and netto.equalTo(0) }.ifNull(false)
fun Expression<Barnetillegg>.btFellesInnvilgetOgUtbetalt(): Expression<Boolean> = this.btFellesbarn.safe { innvilget and netto.greaterThan(0) }.ifNull(false)
fun Expression<Barnetillegg>.btSerkullInnvilgetOgUtbetalt(): Expression<Boolean> = this.btSerkullsbarn.safe { innvilget and netto.greaterThan(0) }.ifNull(false)
fun Expression<Barnetillegg>.erInnvilget() = this.fellesbarnInnvilget() or this.serkullsbarnInnvilget()
fun Expression<Barnetillegg>.fellesbarnInnvilget() = this.btFellesbarn.notNull()
fun Expression<Barnetillegg>.serkullsbarnInnvilget() = this.btSerkullsbarn.notNull()
fun Expression<Barnetillegg>.barnetBarnaFellesbarn() = barnetBarna(this.btFellesbarn.safe { antallBarn }.ifNull(0))
fun Expression<Barnetillegg>.barnetBarnaSerkullsbarn() = barnetBarna(this.btSerkullsbarn.safe { antallBarn }.ifNull(0))

private fun barnetBarna(antallBarn: Expression<Int>): Expression<String> =
    ifElse(antallBarn.equalTo(1), "barnet".expr(), ifElse(antallBarn.greaterThan(1), "barna".expr(), "".expr()))
