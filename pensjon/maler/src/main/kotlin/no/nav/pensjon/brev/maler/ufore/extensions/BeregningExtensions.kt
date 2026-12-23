package no.nav.pensjon.brev.maler.ufore.extensions

import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Beregning
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.belopErRedusert
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.belopHarOkt
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.forventetInntekt
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.nettoUTAkk
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.nettoUTRestAr
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.oieu
import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.dsl.expression.greaterThan
import no.nav.pensjon.brev.template.dsl.expression.ifElse
import no.nav.pensjon.brev.template.dsl.expression.or
import no.nav.pensjon.brev.template.dsl.expression.plus


fun Expression<Beregning>.belopErEndret() = this.belopHarOkt or this.belopErRedusert
fun Expression<Beregning>.nettoUTForHeleAret() = this.nettoUTAkk + this.nettoUTRestAr
fun Expression<Beregning>.storstAvOieuOgForventetInntekt() = ifElse(this.oieu.greaterThan(this.forventetInntekt), this.oieu, this.forventetInntekt)
