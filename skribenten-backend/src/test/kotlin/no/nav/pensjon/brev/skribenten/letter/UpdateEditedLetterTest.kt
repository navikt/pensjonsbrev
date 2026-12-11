package no.nav.pensjon.brev.skribenten.letter

import no.nav.brev.Listetype
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Foedselsnummer
import no.nav.pensjon.brevbaker.api.model.ElementTags
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.Title1Impl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.Title2Impl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.Title3Impl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.ItemListImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.ItemListImpl.ItemImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TableImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TableImpl.CellImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TableImpl.ColumnSpecImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TableImpl.HeaderImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TableImpl.RowImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.VariableImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.SakspartImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.SignaturImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkup.ParagraphContent.Table.ColumnAlignment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class UpdateRenderedLetterTest {

    @Test
    fun `updates fields of editedLetter from renderedLetter`() {
        val firstRender = letter(Title1Impl(1, true, listOf(LiteralImpl(1, "Noe tekst"))))
        val originalEditedLetter = firstRender.toEdit().withSignaturAttestant("original attestant")
        val nextRender = firstRender.copy(
            title = listOf(LiteralImpl(1, "ny tittel11")),
            sakspart = SakspartImpl(
                gjelderNavn = "ny gjelder",
                gjelderFoedselsnummer = Foedselsnummer("nytt fødselsnummer"),
                annenMottakerNavn = null,
                saksnummer = "nytt saksnummer",
                dokumentDato = LocalDate.now(),
            ),
            signatur = SignaturImpl(
                hilsenTekst = "ny hilsenTekst",
                saksbehandlerNavn = "ny saksbehandlernavn",
                attesterendeSaksbehandlerNavn = "ny attesterendenavn",
                navAvsenderEnhet = "ny avsenderenhet"
            ),
        )

        // Signature names are preserved from edited letter, but template fields (hilsenTekst, navAvsenderEnhet) are synced from rendered
        val expected = nextRender.toEdit().copy(
            signatur = SignaturImpl(
                hilsenTekst = nextRender.signatur.hilsenTekst,
                saksbehandlerNavn = originalEditedLetter.signatur.saksbehandlerNavn,
                attesterendeSaksbehandlerNavn = originalEditedLetter.signatur.attesterendeSaksbehandlerNavn,
                navAvsenderEnhet = nextRender.signatur.navAvsenderEnhet,
            )
        )

        assertEquals(expected, originalEditedLetter.updateEditedLetter(nextRender))
    }

    @Test
    fun `no changes in editedLetter and no changes in nextLetter returns same letter`() {
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            )
        )
        val edited = rendered.toEdit()
        assertEquals(edited, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `literals in editedLetter are not replaced`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `variables in editedLetter are replaced `() {
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for de andre "),
                    LiteralImpl(3, "og meg!")
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
        }

        assertEquals(rendered.toEdit(), edited.updateEditedLetter(rendered))
    }

    @Test
    fun `unedited literals no longer present in next render are removed but other edits are kept`() {
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "for deg "),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
        }

        val expected = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert")
                variable(id = 2, text = "for deg ")
            }
        }

        assertEquals(expected, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `new edited content is kept`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(text = "", editedText = "Her har jeg lagt til ")
                literal(id = 1, text = "Var med i forrige rendring, men skal ikke være med i neste")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
                literal(text = "", editedText = " Også lagt til")
            }
        }

        val expected = editedLetter {
            title1(id = 1) {
                literal(text = "", editedText = "Her har jeg lagt til ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
                literal(text = "", editedText = " Også lagt til")
            }
        }

        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `new content from next is added`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!"),
                    LiteralImpl(4, " pluss noe mer tekst")
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!", editedText = "og dine")
            }
        }

        val expected = editedLetter {
            title1(id = 1) {
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!", editedText = "og dine")
                literal(id = 4, text = " pluss noe mer tekst")
            }
        }

        assertEquals(expected, edited.updateEditedLetter(next))
    }


    @Test
    fun `new edited literal added before a variable should be kept before that variable`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(text = "", editedText = "ny literal")
                variable(id = 1, text = "En tittel ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `new edited literal added after a rendered content should keep relative position`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!"),
                    LiteralImpl(4, "ny rendered literal"),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                variable(id = 1, text = "En tittel ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
                literal(text = "", editedText = "ny literal")
            }
        }
        val expected = editedLetter {
            title1(id = 1) {
                variable(id = 1, text = "En tittel ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
                literal(text = "", editedText = "ny literal")
                literal(id = 4, text = "ny rendered literal")
            }
        }

        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `can change type of unedited block`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    LiteralImpl(1, "Noe tekst"),
                    VariableImpl(2, "en variabel"),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1, originalType = Edit.Block.Type.PARAGRAPH) {
                literal(id = 1, text = "Noe tekst")
                variable(id = 2, text = "en variabel")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `an edited block where type is changed from paragraph to title1 then any fresh nontext content is ignored`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    LiteralImpl(1, "Noe tekst "),
                    VariableImpl(2, "med en oppdatert variabel"),
                    LiteralImpl(3, " og noe mer tekst"),
                    ItemListImpl(4, listOf(ItemImpl(41, listOf(LiteralImpl(411, "en punktliste")))), Listetype.PUNKTLISTE),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "Noe tekst", editedText = "Noe redigert tekst ")
                variable(id = 2, text = "med en variabel")
                literal(id = 3, text = " og noe mer tekst")
            }
        }
        val expected = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "Noe tekst ", editedText = "Noe redigert tekst ")
                variable(id = 2, text = "med en oppdatert variabel")
                literal(id = 3, text = " og noe mer tekst")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `an edited block where type is changed from paragraph to title1 can merge`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    LiteralImpl(1, "Noe tekst "),
                    VariableImpl(2, "med en oppdatert variabel"),
                    LiteralImpl(3, " og noe mer tekst"),
                    LiteralImpl(4, " pluss noe ny tekst"),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "Noe tekst ", editedText = "Noe redigert tekst ")
                variable(id = 2, text = "med en variabel")
                literal(id = 3, text = " og noe mer tekst")
            }
        }
        val expected = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "Noe tekst ", editedText = "Noe redigert tekst ")
                variable(id = 2, text = "med en oppdatert variabel")
                literal(id = 3, text = " og noe mer tekst")
                literal(id = 4, text = " pluss noe ny tekst")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `a new edited block should be kept`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            )
        )
        val edited = editedLetter {
            paragraph {
                literal(text = "", editedText = "Noe ny tekst")
            }
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
            paragraph {
                literal(text = "", editedText = "Noe mer ny tekst")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }


    @Test
    fun `new block from rendered should be added`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            ),
            Title1Impl(
                3, true, listOf(
                    LiteralImpl(1, "En ny tittel "),
                )
            ),
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
            paragraph {
                literal(text = "Noe mer ny tekst")
            }
        }
        val expected = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
            paragraph {
                literal(text = "Noe mer ny tekst")
            }
            title1(id = 3) {
                literal(id = 1, text = "En ny tittel ")
            }
        }

        assertEquals(expected, edited.updateEditedLetter(next))
    }


    private val newInRendered = Edit.Block.DecisionRequest(Edit.Block.DecisionRequest.Type.NEW_IN_RENDERED, Edit.Block.DecisionRequest.Decision.PENDING)
    private val pendingMissingFromRendered =
        Edit.Block.DecisionRequest(Edit.Block.DecisionRequest.Type.MISSING_FROM_RENDERED, Edit.Block.DecisionRequest.Decision.PENDING)
    private val pendingRemovedInRendered =
        Edit.Block.DecisionRequest(Edit.Block.DecisionRequest.Type.REMOVED_IN_RENDERED, Edit.Block.DecisionRequest.Decision.PENDING)

    @Test
    fun `block not present in previous render is NEW_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første")))).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        )
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første") }
            paragraph(id = 2, decision = newInRendered) { literal(id = 21, text = "Andre") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `block that was NEW_IN_RENDERED has no decision when also present in previous render`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første")))).toEdit()
        val edited = editedLetter {
            paragraph(id = 1, decision = newInRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
        }
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første", editedText = "Redigert") }
        }

        assertEquals(expected, edited.updateEditedLetter(letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første")))), previousRender = previous))
    }

    @Test
    fun `block present in edited letter but not in previous render is NEW_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første")))).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        )
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første") }
            paragraph(id = 2, decision = newInRendered) { literal(id = 21, text = "Andre") }
        }

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `additional occurrence of an id from previous render is NEW_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "Gjentatt")))).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Gjentatt"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Gjentatt"))),
        )
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Gjentatt") }
            paragraph(id = 1, decision = newInRendered) { literal(id = 11, text = "Gjentatt") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `duplicate inserted before an existing occurrence is NEW_IN_RENDERED`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Gjentatt"))),
        ).toEdit()
        val next = letter(
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Gjentatt"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Gjentatt"))),
        )
        val expected = editedLetter {
            paragraph(id = 2, decision = newInRendered) { literal(id = 21, text = "Gjentatt") }
            paragraph(id = 1) { literal(id = 11, text = "Første") }
            paragraph(id = 2) { literal(id = 21, text = "Gjentatt") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `reordered block from previous render is not NEW_IN_RENDERED`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        ).toEdit()
        val next = letter(
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
        )

        assertEquals(next.toEdit(), previous.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `blocks added by saksbehandler and blocks removed from template are not NEW_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første")))).toEdit()
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph { literal(text = "Ny tekst") }
        }
        val expected = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph { literal(text = "Ny tekst") }
            paragraph(id = 2, decision = newInRendered) { literal(id = 21, text = "Andre") }
        }

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `edited block missing from template that reappears keeps pending MISSING_FROM_RENDERED`() {
        val previous = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre")))).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        )
        val edited = editedLetter {
            paragraph(id = 1, decision = pendingMissingFromRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(edited, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `edited block present in previous render but not in fresh render is REMOVED_IN_RENDERED`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        ).toEdit()
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }
        val expected = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `unedited block present in previous render but not in fresh render is REMOVED_IN_RENDERED at its original position`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
            ParagraphImpl(3, true, listOf(LiteralImpl(31, "Tredje"))),
        ).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(3, true, listOf(LiteralImpl(31, "Tredje"))),
        )
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første") }
            paragraph(id = 2, decision = pendingRemovedInRendered) { literal(id = 21, text = "Andre") }
            paragraph(id = 3) { literal(id = 31, text = "Tredje") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `blocks removed from template are not marked REMOVED_IN_RENDERED unless requested`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
            ParagraphImpl(3, true, listOf(LiteralImpl(31, "Tredje"))),
        ).toEdit()
        val next = letter(ParagraphImpl(3, true, listOf(LiteralImpl(31, "Tredje"))))
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
            paragraph(id = 3) { literal(id = 31, text = "Tredje") }
        }
        val expected = editedLetter {
            paragraph(id = 1, decision = pendingMissingFromRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 3) { literal(id = 31, text = "Tredje") }
        }

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `block removed from template after a duplicated block keeps its position`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Y"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(3, true, listOf(LiteralImpl(31, "A"))),
        ).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Y"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
        )
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 2) { literal(id = 21, text = "Y") }
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 3, decision = pendingRemovedInRendered) { literal(id = 31, text = "A") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `one occurrence of a duplicated block removed from template is REMOVED_IN_RENDERED`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "A"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
        ).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "A"))),
        )
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 2) { literal(id = 21, text = "A") }
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "X") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `all occurrences of a duplicated block removed from template are REMOVED_IN_RENDERED`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "A"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "B"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "A"))),
        ).toEdit()
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "B"))))
        val expected = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "A") }
            paragraph(id = 2) { literal(id = 21, text = "B") }
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "A") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `kept duplicate removed from template is REMOVED_IN_RENDERED when the other occurrence was deleted by saksbehandler`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "A"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
        ).toEdit()
        val edited = previous.copy(blocks = previous.blocks.drop(1), deletedBlocks = listOf(1))
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "A"))),
        )
        val expected = editedLetter {
            paragraph(id = 2) { literal(id = 21, text = "A") }
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "X") }
        }.copy(deletedBlocks = listOf(1))

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `block added by the previous merge and removed from template is REMOVED_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))), ParagraphImpl(2, true, listOf(LiteralImpl(21, "Ny")))).toEdit()
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 2, decision = newInRendered) { literal(id = 21, text = "Ny") }
        }
        val expected = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 2, decision = pendingRemovedInRendered) { literal(id = 21, text = "Ny") }
        }

        assertEquals(expected, edited.updateEditedLetter(letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "X")))), previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `pending MISSING_FROM_RENDERED duplicate is not changed to REMOVED_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "X")))).toEdit()
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 1, decision = pendingMissingFromRendered) { literal(id = 11, text = "X", editedText = "Redigert") }
        }

        assertEquals(edited, edited.updateEditedLetter(letter(ParagraphImpl(1, true, listOf(LiteralImpl(11, "X")))), previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `block skipped by matching a later duplicate is not REMOVED_IN_RENDERED`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "A"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
        ).toEdit()
        val next = letter(
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "A"))),
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "X"))),
        )
        val expected = editedLetter {
            paragraph(id = 2) { literal(id = 21, text = "A") }
            paragraph(id = 1) { literal(id = 11, text = "X") }
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "X") }
        }

        assertEquals(expected, previous.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `unedited block still missing from fresh render keeps pending REMOVED_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre")))).toEdit()
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(edited, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `unedited block removed from template that reappears follows the template`() {
        val previous = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre")))).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        )
        val edited = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }
        val expected = editedLetter {
            paragraph(id = 1, decision = newInRendered) { literal(id = 11, text = "Første") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `unedited block not in fresh render is removed without a previous render`() {
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(next.toEdit(), edited.updateEditedLetter(next, previousRender = null))
    }

    @Test
    fun `block deleted by saksbehandler and removed from template is not resurrected`() {
        val previous = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        ).toEdit()
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = previous.copy(blocks = previous.blocks.drop(1), deletedBlocks = listOf(1))

        assertEquals(next.toEdit(), edited.updateEditedLetter(next, previousRender = previous, markerFjernetFraMal = true))
    }

    @Test
    fun `edited block not in fresh render is MISSING_FROM_RENDERED without a previous render`() {
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = editedLetter {
            paragraph(id = 1) { literal(id = 11, text = "Første", editedText = "Redigert") }
        }
        val expected = editedLetter {
            paragraph(id = 1, decision = pendingMissingFromRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(expected, edited.updateEditedLetter(next, previousRender = null))
    }

    @Test
    fun `edited block still missing from fresh render keeps pending REMOVED_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre")))).toEdit()
        val next = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))))
        val edited = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(edited, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `edited block removed from template that reappears keeps pending REMOVED_IN_RENDERED`() {
        val previous = letter(ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre")))).toEdit()
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        )
        val edited = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første", editedText = "Redigert") }
            paragraph(id = 2) { literal(id = 21, text = "Andre") }
        }

        assertEquals(edited, edited.updateEditedLetter(next, previousRender = previous))
    }

    @Test
    fun `pending REMOVED_IN_RENDERED blocks are not included in markup`() {
        val edited = editedLetter {
            paragraph(id = 1, decision = pendingRemovedInRendered) { literal(id = 11, text = "Første") }
            paragraph(id = 2, decision = pendingMissingFromRendered) { literal(id = 21, text = "Andre") }
            paragraph(id = 3) { literal(id = 31, text = "Tredje") }
        }

        assertEquals(listOf(2, 3), edited.toMarkup().blocks.map { it.id })
    }

    @Test
    fun `no block is NEW_IN_RENDERED without a previous render`() {
        val next = letter(
            ParagraphImpl(1, true, listOf(LiteralImpl(11, "Første"))),
            ParagraphImpl(2, true, listOf(LiteralImpl(21, "Andre"))),
        )
        val edited = editedLetter {
            paragraph(id = 1, decision = newInRendered) { literal(id = 11, text = "Første") }
        }

        assertEquals(next.toEdit(), edited.updateEditedLetter(next, previousRender = null))
    }

    @Test
    fun `keeps new edited blocks in positions relative to original blocks`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            ),
            Title1Impl(
                3, true, listOf(
                    LiteralImpl(1, "En ny tittel "),
                )
            ),
        )
        val edited = editedLetter {
            paragraph {
                literal(text = "", editedText = "første teksten")
            }
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
            paragraph {
                literal(text = "Noe mer ny tekst")
            }
            paragraph {
                literal(text = "enda mer tekst")
            }
            title1(id = 3) {
                literal(id = 1, text = "En ny tittel ")
            }
            paragraph {
                literal(text = "siste teksten")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `new edited blocks belongs to the previous rendered block`() {
        val next = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(1, "En tittel "),
                    VariableImpl(2, "for deg "),
                    LiteralImpl(3, "og meg!")
                )
            ),
            Title1Impl(
                3, true, listOf(
                    LiteralImpl(1, "Dette er en ny block før id:4 "),
                )
            ),
            Title1Impl(
                4, true, listOf(
                    LiteralImpl(1, "En tittel "),
                )
            ),
        )
        val edited = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
            paragraph {
                literal(text = "Noe ny redigert tekst")
            }
            title1(id = 4) {
                literal(id = 1, text = "En tittel ")
            }
        }
        val expected = editedLetter {
            title1(id = 1) {
                literal(id = 1, text = "En tittel ", editedText = "Her har jeg redigert ")
                variable(id = 2, text = "for deg ")
                literal(id = 3, text = "og meg!")
            }
            paragraph {
                literal(text = "Noe ny redigert tekst")
            }
            title1(id = 3) {
                literal(id = 1, text = "Dette er en ny block før id:4 ")
            }
            title1(id = 4) {
                literal(id = 1, text = "En tittel ")
            }
        }

        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `unedited content not present in next render are removed`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    LiteralImpl(11, "Første"),
                    VariableImpl(12, "en variabel"),
                    LiteralImpl(13, "Andre"),
                    VariableImpl(14, "andre variabel"),
                    LiteralImpl(15, "Tredje"),
                    ItemListImpl(
                        16, listOf(
                            ItemImpl(160, listOf(LiteralImpl(161, "punkt 1"), LiteralImpl(162, "punkt 2"), LiteralImpl(163, "punkt 3"))),
                        ),
                        Listetype.PUNKTLISTE,
                    ),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "Første")
                variable(id = 12, text = "en variabel")
                literal(id = 13, text = "Andre")
                variable(id = 14, text = "andre variabel")
                literal(id = 25, text = "Tredje")
                variable(id = 27, text = "burde ikke bli med etter rendring")
                literal(id = 28, text = "burde heller ikke bli med etter rendring")
                itemList(id = 16) {
                    item(id = 160) {
                        literal(id = 161, text = "punkt 1")
                        literal(id = 162, text = "punkt 2")
                        literal(id = 163, text = "punkt 3")
                    }
                }
            }
        }

        assertEquals(next.toEdit(), edited.updateEditedLetter(next))
    }

    @Test
    fun `content edited to empty string is kept after render`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "lit1"),
                    VariableImpl(12, "var1"),
                    LiteralImpl(13, "rediger til tom streng"),
                ),
            ),
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "lit1")
                variable(id = 12, text = "var1")
                literal(id = 13, text = "rediger til tom streng", editedText = "")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `deleted blocks are not included in updated letter`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "lit1"),
                ),
            ),
            ParagraphImpl(
                2, true,
                listOf(
                    LiteralImpl(21, "lit2"),
                ),
            ),
        )
        val edited = editedLetter(deleted = setOf(2)) {
            paragraph(id = 1) {
                literal(id = 11, text = "lit1")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `deleted content are not included in updated letter`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "1lit1"),
                    LiteralImpl(12, "1lit2"),
                ),
            ),
            Title1Impl(
                2, true, listOf(
                    LiteralImpl(21, "2lit1"),
                    LiteralImpl(22, "2lit2"),
                )
            ),
            Title2Impl(
                3, true, listOf(
                    LiteralImpl(31, "3lit1"),
                    LiteralImpl(32, "3lit2"),
                )
            ),
            Title3Impl(
                4, true, listOf(
                    LiteralImpl(41, "4lit1"),
                    LiteralImpl(42, "4lit2"),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1, deletedContent = setOf(12)) {
                literal(id = 11, text = "1lit1")
            }
            title1(id = 2, deletedContent = setOf(22)) {
                literal(id = 21, text = "2lit1")
            }
            title2(id = 3, deletedContent = setOf(32)) {
                literal(id = 31, text = "3lit1")
            }
            title3(id = 4, deletedContent = setOf(42)) {
                literal(id = 41, text = "4lit1")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `deleted items are not included in updated letter`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    ItemListImpl(
                        11, listOf(
                            ItemImpl(111, listOf(LiteralImpl(1111, "item 1"))),
                            ItemImpl(112, listOf(LiteralImpl(1121, "item 2"))),
                        ),
                        Listetype.PUNKTLISTE,
                    ),
                ),
            ),
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                itemList(id = 11, deletedItems = setOf(111)) {
                    item(id = 112) {
                        literal(id = 1121, text = "item 2")
                    }
                }
            }
        }
        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `multiple new rendered items are included`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "første"),
                    LiteralImpl(12, "andre"),
                    LiteralImpl(13, "tredje"),
                    LiteralImpl(14, "fjerde"),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                literal(id = 14, text = "fjerde", editedText = "fjerdeEdited")
            }
        }
        val expected = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "første")
                literal(id = 12, text = "andre")
                literal(id = 13, text = "tredje")
                literal(id = 14, text = "fjerde", editedText = "fjerdeEdited")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `variables moved to a new block will be updated to new value from rendered`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "en literal"),
                    VariableImpl(12, "oppdatert variabel"),
                    VariableImpl(1311, "oppdatert variabel 2"),
                    VariableImpl(141111, "oppdatert variabel 3"),
                    VariableImpl(14211, "oppdatert variabel 4"),
                )
            )
        )
        val edited = editedLetter(deleted = setOf(1)) {
            paragraph {
                literal(id = 11, text = "en literal")
                variable(id = 12, text = "en variabel")
                itemList(id = 13) {
                    item(id = 131) {
                        variable(id = 1311, text = "variabel 2")
                    }
                }
                table(id = 14) {
                    header(id = 141) {
                        colSpec(id = 1411, cellId = 14111) {
                            variable(id = 141111, text = "variabel 3")
                        }
                    }
                    row(id = 142) {
                        cell(id = 1421) {
                            variable(id = 14211, text = "variabel 4")
                        }
                    }
                }
            }
            title1 {
                variable(id = 1311, text = "variabel 2")
            }
            title2 {
                variable(id = 14211, text = "variabel 4")
            }
        }
        val expected = editedLetter(deleted = setOf(1)) {
            paragraph {
                literal(id = 11, text = "en literal")
                variable(id = 12, text = "oppdatert variabel")
                itemList(id = 13) {
                    item(id = 131) {
                        variable(id = 1311, text = "oppdatert variabel 2")
                    }
                }
                table(id = 14) {
                    header(id = 141) {
                        colSpec(id = 1411, cellId = 14111) {
                            variable(id = 141111, text = "oppdatert variabel 3")
                        }
                    }
                    row(id = 142) {
                        cell(id = 1421) {
                            variable(id = 14211, text = "oppdatert variabel 4")
                        }
                    }
                }
            }
            title1 {
                variable(id = 1311, text = "oppdatert variabel 2")
            }
            title2 {
                variable(id = 14211, text = "oppdatert variabel 4")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `variables moved to a new block no longer present in rendered cannot be updated and is converted to literal`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "en literal"),
                )
            )
        )
        val edited = editedLetter(deleted = setOf(1)) {
            paragraph {
                literal(id = 11, text = "en literal")
                variable(id = 12, text = "en variabel")
            }
        }
        val expected = editedLetter(deleted = setOf(1)) {
            paragraph {
                literal(id = 11, text = "en literal")
                literal(id = 12, text = "en variabel")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `variables moved to another parent block will be updated`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "en literal"),
                    ItemListImpl(12, listOf(ItemImpl(121, listOf(VariableImpl(1211, "oppdatert v1")))), Listetype.PUNKTLISTE),
                )
            ),
            ParagraphImpl(
                2, true,
                listOf(LiteralImpl(21, "to literal")),
            )
        )
        val edited = editedLetter {
            paragraph(id = 1, deletedContent = setOf(12)) {
                literal(id = 11, text = "en literal")
            }
            paragraph(id = 2) {
                variable(id = 1211, text = "variable 1", parentId = 121)
                literal(id = 21, text = "to literal")
            }
        }
        val expected = editedLetter {
            paragraph(id = 1, deletedContent = setOf(12)) {
                literal(id = 11, text = "en literal")
            }
            paragraph(id = 2) {
                variable(id = 1211, text = "oppdatert v1", parentId = 121)
                literal(id = 21, text = "to literal")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `variables moved from itemList to parent block will be updated`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "en literal"),
                    ItemListImpl(12, listOf(ItemImpl(121, listOf(VariableImpl(1211, "oppdatert v1")))), Listetype.PUNKTLISTE),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1, deletedContent = setOf(12)) {
                literal(id = 11, text = "en literal")
                variable(id = 1211, text = "variable 1", parentId = 121)
            }
        }
        val expected = editedLetter {
            paragraph(id = 1, deletedContent = setOf(12)) {
                literal(id = 11, text = "en literal")
                variable(id = 1211, text = "oppdatert v1", parentId = 121)
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `variables moved to another parent block no longer present will be updated if variable is present in rendered`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(LiteralImpl(11, "en literal"), VariableImpl(12, "oppdatert v1")),
            ),
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "en literal")
                variable(id = 12, text = "variable 1")
            }
            paragraph(id = 2) {
                variable(id = 12, text = "variable 1")
                literal(id = 21, text = "hei", editedText = "heisann")
            }
        }
        val expected = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "en literal")
                variable(id = 12, text = "oppdatert v1")
            }
            paragraph(
                id = 2,
                decision = Edit.Block.DecisionRequest(
                    Edit.Block.DecisionRequest.Type.MISSING_FROM_RENDERED,
                    Edit.Block.DecisionRequest.Decision.PENDING,
                ),
            ) {
                variable(id = 12, text = "oppdatert v1")
                literal(id = 21, text = "hei", editedText = "heisann")
            }
        }
        assertEquals(expected, edited.updateEditedLetter(next))
    }

    @Test
    fun `content moved into an item list is kept`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    LiteralImpl(11, "lit1"),
                    VariableImpl(12, "var2"),
                    ItemListImpl(13, listOf(ItemImpl(131, listOf(LiteralImpl(1311, "punkt1")))), Listetype.PUNKTLISTE),
                    LiteralImpl(14, "lit2"),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1, deletedContent = setOf(11, 12, 14)) {
                itemList(id = 13) {
                    item {
                        literal(id = 11, text = "lit1", parentId = 1)
                        variable(id = 12, text = "var2", parentId = 1)
                    }
                    item(id = 131) {
                        literal(id = 1311, text = "punkt1")
                        literal(id = 14, text = "lit2", parentId = 1)
                    }
                }
            }
        }
        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `content moved to another block is kept`() {
        val next = letter(
            ParagraphImpl(
                1, true,
                listOf(LiteralImpl(11, "lit1"), VariableImpl(12, "var2"), ItemListImpl(13, listOf(ItemImpl(131, listOf(LiteralImpl(1311, "punkt1")))), Listetype.PUNKTLISTE), LiteralImpl(14, "lit2"))
            )
        )
        val edited = editedLetter {
            paragraph {
                literal(id = 11, text = "lit1", parentId = 1)
                variable(id = 12, text = "var2", parentId = 1)
            }
            paragraph(id = 1, deletedContent = setOf(11, 12)) {
                itemList(id = 13) {
                    item(id = 131) {
                        literal(id = 1311, text = "punkt1")
                    }
                }
                literal(id = 14, text = "lit2")
            }
        }
        assertEquals(edited, edited.updateEditedLetter(next))
    }

    @Test
    fun `BrevdataEllerFritekst som begynner som fritekst og endres til variabel senere fordi saken oppdateres`() {
        // Om et BrevdataEllerFritekst-expression i et brev ikke får brevdata ved første render, men får en verdi etter at saksbehandler har fylt inn fritekst så skal det ikke feile i Skribenten.
        val editedLetter1 = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "fast tekst")
                literal(id = 12, text = "fritekst", editedText = "fylt inn fritekst", tags = setOf(ElementTags.FRITEKST))
            }
        }

        val brevdataVariabelHarEnVerdi = letter(
            ParagraphImpl(1, true, listOf(
                LiteralImpl(11, "fast tekst oppdatert"),
                VariableImpl(12, "verdi fra brevdata"),
            ))
        )

        // Saksbehandlers redigering beholdes
        val expected = editedLetter {
            paragraph(id = 1) {
                literal(id = 11, text = "fast tekst oppdatert")
                literal(id = 12, text = "fritekst", editedText = "fylt inn fritekst", tags = setOf(ElementTags.FRITEKST))
            }
        }

        assertEquals(expected, editedLetter1.updateEditedLetter(brevdataVariabelHarEnVerdi))
    }

    @Test
    fun `editedListType is preserved when list content is not otherwise edited`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    ItemListImpl(
                        10, listOf(
                            ItemImpl(100, listOf(LiteralImpl(101, "punkt 1"))),
                            ItemImpl(200, listOf(LiteralImpl(201, "punkt 2"))),
                        ),
                        Listetype.PUNKTLISTE,
                    ),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                itemList(id = 10, listType = Listetype.PUNKTLISTE, editedListType = Listetype.NUMMERERT_LISTE) {
                    item(id = 100) {
                        literal(id = 101, text = "punkt 1")
                    }
                    item(id = 200) {
                        literal(id = 201, text = "punkt 2")
                    }
                }
            }
        }

        val result = edited.updateEditedLetter(next)

        val resultList = (result.blocks[0] as Edit.Block.Paragraph).content[0] as Edit.ParagraphContent.ItemList
        assertEquals(Listetype.NUMMERERT_LISTE, resultList.editedListType)
        assertEquals(Listetype.PUNKTLISTE, resultList.listType)
    }

    @Test
    fun `editedListType null means list type follows rendered version`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    ItemListImpl(
                        10, listOf(
                            ItemImpl(100, listOf(LiteralImpl(101, "punkt 1"))),
                        ),
                        Listetype.NUMMERERT_LISTE,
                    ),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                itemList(id = 10, listType = Listetype.PUNKTLISTE) {
                    item(id = 100) {
                        literal(id = 101, text = "punkt 1")
                    }
                }
            }
        }

        val result = edited.updateEditedLetter(next)

        val resultList = (result.blocks[0] as Edit.Block.Paragraph).content[0] as Edit.ParagraphContent.ItemList
        assertEquals(null, resultList.editedListType)
        assertEquals(Listetype.NUMMERERT_LISTE, resultList.listType)
    }

    @Test
    fun `editedListType is preserved when the list content is also edited`() {
        val next = letter(
            ParagraphImpl(
                1, true, listOf(
                    ItemListImpl(
                        10, listOf(
                            ItemImpl(100, listOf(LiteralImpl(101, "punkt 1 fra mal"))),
                        ),
                        Listetype.PUNKTLISTE,
                    ),
                )
            )
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                itemList(id = 10, listType = Listetype.PUNKTLISTE, editedListType = Listetype.NUMMERERT_LISTE) {
                    item(id = 100) {
                        literal(id = 101, text = "punkt 1 fra mal", editedText = "punkt 1 redigert")
                    }
                }
            }
        }

        val result = edited.updateEditedLetter(next)

        val resultList = (result.blocks[0] as Edit.Block.Paragraph).content[0] as Edit.ParagraphContent.ItemList
        assertEquals(Listetype.NUMMERERT_LISTE, resultList.editedListType)
        assertEquals(Listetype.PUNKTLISTE, resultList.listType)
        val resultLiteral = resultList.items[0].content[0] as Edit.ParagraphContent.Text.Literal
        assertEquals("punkt 1 redigert", resultLiteral.editedText)
    }

    @Test
    fun `deleted cell text does not reappear after updateEditedLetter`() {
        val rendered = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    TableImpl(
                        11,
                        listOf(RowImpl(111, listOf(CellImpl(1111, listOf(LiteralImpl(11111, "tekst1"), LiteralImpl(11112, "tekst2")))))),
                        HeaderImpl(112, listOf(ColumnSpecImpl(1121, CellImpl(11211, listOf(LiteralImpl(112111, "kolonne 1"))), ColumnAlignment.LEFT, 1))),
                    ),
                ),
            ),
        )
        val edited = editedLetter {
            paragraph(id = 1) {
                table(id = 11) {
                    header(id = 112) {
                        colSpec(id = 1121, cellId = 11211) { literal(id = 112111, text = "kolonne 1") }
                    }
                    row(id = 111) {
                        cell(id = 1111, deletedContent = setOf(11111)) {
                            literal(id = 11112, text = "tekst2")
                        }
                    }
                }
            }
        }
        assertEquals(edited, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `deleted column does not reappear after updateEditedLetter`() {
        val rendered = letter(
            ParagraphImpl(
                1, true,
                listOf(
                    TableImpl(
                        11,
                        listOf(
                            RowImpl(111, listOf(
                                CellImpl(1111, listOf(LiteralImpl(11111, "rad1kol1"))),
                                CellImpl(1112, listOf(LiteralImpl(11121, "rad1kol2"))),
                            )),
                        ),
                        HeaderImpl(112, listOf(
                            ColumnSpecImpl(1121, CellImpl(11211, listOf(LiteralImpl(112111, "Kolonne 1"))), ColumnAlignment.LEFT, 1),
                            ColumnSpecImpl(1122, CellImpl(11221, listOf(LiteralImpl(112221, "Kolonne 2"))), ColumnAlignment.LEFT, 1),
                        )),
                    ),
                ),
            ),
        )
        // Saksbehandler has deleted column 2 (colSpec 1122, cell 1112)
        val edited = editedLetter {
            paragraph(id = 1) {
                table(id = 11) {
                    header(id = 112, deletedColSpecs = setOf(1122)) {
                        colSpec(id = 1121, cellId = 11211) { literal(id = 112111, text = "Kolonne 1") }
                    }
                    row(id = 111, deletedCells = setOf(1112)) {
                        cell(id = 1111) { literal(id = 11111, text = "rad1kol1") }
                    }
                }
            }
        }
        assertEquals(edited, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `deleting one occurrence of a duplicated variable is not resurrected by a later merge`() {
        // brevbaker can assign the same (structural) id to two occurrences of the same expression
        // within one block, e.g. `text(beloep) + " ... " + text(beloep)`. Deleting one occurrence is
        // recorded as one entry in deletedContent (a multiset: one entry per deleted occurrence, not
        // a "this id is deleted" flag), keeping the other occurrence's entry out of deletedContent.
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "1000 kroner"),
                    LiteralImpl(3, " og "),
                    VariableImpl(2, "1000 kroner"),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1, deletedContent = listOf(2)) {
                variable(id = 2, text = "1000 kroner")
                literal(id = 3, text = " og ")
            }
        }

        // The remaining (kept) occurrence must not be affected by re-merging against a fresh render
        // that still contains both occurrences, and the deleted occurrence must not be resurrected.
        assertEquals(edited, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `deleting the first occurrence of a duplicated variable preserves the remaining content order`() {
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "1000 kroner"),
                    LiteralImpl(3, " og "),
                    VariableImpl(2, "1000 kroner"),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1, deletedContent = listOf(2)) {
                literal(id = 3, text = " og ")
                variable(id = 2, text = "1000 kroner")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `deletion marker survives when the kept duplicate disappears from the template`() {
        // Original render was [X, A, X]; the caseworker deleted the first X.
        val edited = editedLetter {
            title1(id = 1, deletedContent = listOf(2)) {
                literal(id = 3, text = " og ")
                variable(id = 2, text = "1000 kroner")
            }
        }
        // Template change: [X, A] - the kept X is gone, while the deleted X is still rendered.
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "1000 kroner"),
                    LiteralImpl(3, " og "),
                )
            )
        )
        val expected = editedLetter {
            title1(id = 1, deletedContent = listOf(2)) {
                literal(id = 3, text = " og ")
            }
        }

        val firstUpdate = edited.updateEditedLetter(rendered)
        assertEquals(expected, firstUpdate)
        assertEquals(expected, firstUpdate.updateEditedLetter(rendered))
    }

    @Test
    fun `deleting both occurrences of a duplicated variable removes it entirely`() {
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    VariableImpl(2, "1000 kroner"),
                    LiteralImpl(3, " og "),
                    VariableImpl(2, "1000 kroner"),
                )
            )
        )
        val edited = editedLetter {
            title1(id = 1, deletedContent = listOf(2, 2)) {
                literal(id = 3, text = " og ")
            }
        }

        assertEquals(edited, edited.updateEditedLetter(rendered))
    }

    @Test
    fun `a duplicated variable removed entirely from the template is forgotten instead of piling up deletions`() {
        // Saksbehandler previously deleted one of two occurrences of variable id=2.
        val edited = editedLetter {
            title1(id = 1, deletedContent = listOf(2)) {
                literal(id = 3, text = " og ")
            }
        }
        // Template change: the variable is now only rendered once, and the caseworker's remaining
        // (kept) occurrence was already removed by them too - so there is nothing left to delete.
        val rendered = letter(
            Title1Impl(
                1, true, listOf(
                    LiteralImpl(3, " og "),
                )
            )
        )

        val result = edited.updateEditedLetter(rendered)
        assertEquals(emptyList<Int>(), (result.blocks.single() as Edit.Block.Title1).deletedContent)
    }
}