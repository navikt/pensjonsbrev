package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.brev.InternKonstruktoer
import no.nav.pensjon.brev.api.model.maler.Brevkode
import no.nav.pensjon.brev.skribenten.fagsystem.BrevdataService
import no.nav.pensjon.brev.skribenten.fagsystem.BrevmalService
import no.nav.pensjon.brev.skribenten.services.FakeBrevbakerService
import no.nav.pensjon.brev.skribenten.services.FakeBrevmetadataService
import no.nav.pensjon.brev.skribenten.services.FakeEnhetsregisterClient
import no.nav.pensjon.brev.skribenten.services.FakeSamhandlerService
import no.nav.pensjon.brev.skribenten.services.PenClientStub
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification

@OptIn(InternKonstruktoer::class)
internal fun testFerdigRedigertPolicy(): FerdigRedigertPolicy {
    val pen = PenClientStub()
    val brevbaker = object : FakeBrevbakerService() {
        override suspend fun getModelSpecification(brevkode: Brevkode.Redigerbart) =
            TemplateModelSpecification(types = emptyMap(), letterModelTypeName = null)
    }
    return FerdigRedigertPolicy(
        TekstvalgPolicy(
            BrevmalService(brevbaker, pen, FakeBrevmetadataService()),
            BrevdataService(pen, FakeSamhandlerService(), FakeEnhetsregisterClient()),
        ),
    )
}
