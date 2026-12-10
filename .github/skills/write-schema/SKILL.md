---
name: write-schema
description: Add or change a skjema (blankett) in pdf-bygger — typed prefill model in skjema-model, fixed-layout A4 HTML pages rendered with WeasyPrint, registration, versioning, tests and visual parity against a reference PDF.
applies_to:
  - brevbaker/pdf-bygger/skjema-model/**
  - brevbaker/pdf-bygger/src/main/kotlin/no/nav/pensjon/brev/pdfbygger/skjema/**
  - brevbaker/pdf-bygger/src/main/resources/skjema/**
  - brevbaker/pdf-bygger/src/test/kotlin/no/nav/pensjon/brev/pdfbygger/skjema/**
---

# Skill: Write a skjema (blankett)

**Scope:** adding a new skjema, or changing an existing one, in `brevbaker/pdf-bygger`. A skjema is a bundle of fixed A4 pages written in HTML. It is backed by a typed model that is used both for prefill and for output. WeasyPrint renders it to PDF/A-3a + UA-1.

## How it fits together

| Piece | Location | Role |
|---|---|---|
| Model + annotations | `brevbaker/pdf-bygger/skjema-model/src/main/kotlin/no/nav/brev/skjema/` | **Published, dependency-free** contract (`no.nav.brev.brevbaker:skjema-model`). Callers such as Pesys build `Skjemabestilling(foersteside?, skjemaer = [Skjema(id, data)])` with it. |
| Definition | `src/main/kotlin/.../pdfbygger/skjema/<navn>/<Navn>Definition.kt` | Binds id, title, model class, page files, CSS and `navSkjemaId`. |
| Registry | `.../skjema/StandardSkjema.kt` (`standardSkjemaRegistry`) | Lists every production skjema. **Not auto-discovered.** |
| Pages + CSS | `src/main/resources/skjema/<ID>/side1.html …`, `<id>.css`, optional `header.html` | One `<skjema-page>` per file = one A4 page. Shared components are in `skjema/common/components.css`. |
| Tests | `src/test/kotlin/.../pdfbygger/skjema/` | `SkjemaVisualTestCases` (examples), `SkjemaRendererTest` (model↔HTML parity), `SkjemaValidatorTest`. |

Flow: the caller sends `skjemabestillingJson` to brevbaker. Brevbaker passes the string through unchanged. pdf-bygger's `SkjemabestillingHandler` then deserializes it, validates the model against the annotations, renders HTML, runs WeasyPrint, and appends the result after the letter (and after the førsteside, if one is ordered). Brevbaker knows nothing about skjema models.

## Naming

- **Technical identifiers in English:** `Definition`, `Handler`, `prepare`, `RenderMode`, …
- **Domain words stay Norwegian:** skjema, sak, vedtak, bruker, tema, enhet, førsteside, vedlegg.
- **Model field names are domain names.** Write them in Norwegian, in the form's own language, e.g. `pensjonist.foedselsnummer`, `perioder[].fra`. They are JSON keys and HTML `path`s, so **never rename them in a bulk refactor**. A rename silently breaks the callers' JSON contract.
- **Skjema id:** SCREAMING_SNAKE_CASE, e.g. `LEVEATTEST` or `E001`. Once the id is in production it is immutable, like a brevkode. The resource folder is named after the id.

## Steps

### 1. Decide scope with the user first

Ask **one question at a time**. You must know:

- **Which fields Nav prefills or fills in, and which the recipient writes by hand.** Only the Nav fields belong in the model. Fields that are written by hand, plus signatures, stamps and dates, are blank boxes in the HTML with **no** `path`. For example, in Leveattest only section 1 is in the model; the signature and witness sections are plain boxes.
- Which fields are required, and their max lengths and line counts. Take these from the reference layout. Every field has a **fixed size**: no dynamic growth and no page reflow.
- Which lists repeat. A list repeats the **whole page** (`repeat-for`), never as flowing content.
- Whether to drop the original's barcodes or other machine-readable marks. They have usually been dropped, because the førsteside covers routing.
- Whether the `navSkjemaId` (e.g. `NAV 21-03.05`) is used on the førsteside.

### 2. Model in `skjema-model`

```kotlin
@Skjema(MittSkjema.ID)
data class MittSkjema(
    val person: Person = Person(),
    @Capacity(8) val perioder: List<Periode> = emptyList(),
) {
    companion object {
        const val ID = "MITT_SKJEMA"
        const val TITTEL = "Mitt skjema"
    }

    data class Person(
        @Required @MaxLength(115) val navn: String? = null,
        @Required @Pattern("[0-9]{11}", "Fødselsnummer må være 11 siffer") val foedselsnummer: String? = null,
        @MaxLength(811) @MaxLines(7) @MaxLineLength(115) val adresse: String? = null,
    )

    data class Periode(@Required val fra: LocalDate? = null, val beloep: BigDecimal? = null, val land: Land? = null)

    enum class Land(override val displayName: String) : DisplayName { NO("Norge"), SE("Sverige") }
}
```

Rules:
- **All leaf fields are nullable with a `null` default, and every class has a no-arg constructor.** A model can then be partially prefilled, and the visual test can build an empty instance. Required fields are enforced by `@Required` at validation time, not by Kotlin nullability.
- Supported leaf types: `String` (text/textarea), `LocalDate` (date), `BigDecimal`/`Int`/`Long` (number), `Boolean` (checkbox), an enum implementing `DisplayName` (select/radio/option), nested data classes (objects) and `List<data class>` (repeated rows, which need `@Capacity`).
- **Limits.** Fields with a known format (fnr, phone numbers, codes, case numbers) get their real limit from the format, often with `@Pattern`. Free text (names, addresses, places, descriptions) gets a worst-case limit: the number of `i` characters that fit at the minimum font size. Nothing longer can ever fit. Whether a real value fits is decided when the PDF is rendered (see *Shrink to fit and overflow* below). `@MaxLines` is the number of lines in the box. For multi-line fields, set `@MaxLength = maxLines × maxLineLength + (maxLines − 1)`.
- `@Readonly` means "Nav must not fill this in" (e.g. E001 Del B). It renders read-only and fails validation if a value is sent. It is inherited by nested fields.
- `@Pattern(regex, message)`. The message is shown to users and returned in the 422 error. Keep it static and **never include the value**.
- Keep `ID` and `TITTEL` as constants. `TITTEL` becomes the title in the letter's attachment list and on the førsteside.

### 3. Version, ABI and publish

`skjema-model` is a published artifact whose version is in `gradle/published/skjema-model.properties`. pdf-bygger uses it as a **project dependency**, so pdf-bygger itself needs no publishing. External callers use the published artifact.

| Situation | Action |
|---|---|
| The model is new or changed, and the current version is **not yet released** (only on your branch) | Keep the version |
| Changing a **released** version | Bump `version=` in `gradle/published/skjema-model.properties`: minor for additive changes, major for a removal or rename |
| Removing or renaming a field that callers send | Use the add-then-remove sequence from the README section "Endring av obligatoriske felter i API-model" |

Always:

```bash
./gradlew :brevbaker:skjema-model:updateKotlinAbi        # regenerates skjema-model/api/skjema-model.api — never hand-edit
./gradlew :brevbaker:skjema-model:publishToMavenLocal    # only if a consumer outside this build must see it
```

`checkKotlinAbi` runs as part of `check`. A stale `.api` file fails the build.

### 4. Definition + registration

```kotlin
object MittSkjemaDefinition : SkjemaDefinition<MittSkjema>(
    id = MittSkjema.ID,
    title = MittSkjema.TITTEL,
    modelClass = MittSkjema::class.java,
    pages = listOf("side1.html", "side2.html"),
    css = listOf("mitt-skjema.css"),
    navSkjemaId = "NAV xx-xx.xx",
)
```

Add it to `standardSkjemaRegistry` in `StandardSkjema.kt`. The `init` block checks that `@Skjema(id)` on the model matches `id`.

### 5. HTML pages

Each file contains exactly one root `<skjema-page>`. Any other root element throws `SkjemaRenderException`. The renderer turns the custom elements into plain HTML. It renders form controls in `RenderMode.FILL` (`POST /skjema/<ID>/html?mode=fill`) and static values in `RenderMode.DISPLAY`, which is what goes to the PDF.

| Element | Binds to | Notes |
|---|---|---|
| `<skjema-text path="a.b"/>` | `String` | Single line |
| `<skjema-textarea path="a.b"/>` | `String` | Height comes from `@MaxLines` |
| `<skjema-number path="x" unit="kr"/>` | number | `unit` is optional |
| `<skjema-date path="x"/>` | `LocalDate` | Rendered as `dd.MM.yyyy` |
| `<skjema-select path="x"/>` | enum | Options come from `DisplayName` |
| `<skjema-radio path="x"/>` | enum | All options |
| `<skjema-option path="x" value="NO">label</skjema-option>` | enum | One option placed freely |
| `<skjema-checkbox path="x">label</skjema-checkbox>` | `Boolean` | |
| `<skjema-static path="x"/>` / `<skjema-static text="…"/>` | any / — | Shows the value as read-only text, or fixed text |
| `<skjema-section nr="1" title="…" note="…">` | — | Numbered section with a header; `<skjema-head>` children are moved into the header |
| `<skjema-row nr="1.1" label="…" note="…">` | — | Labelled row |
| `<skjema-box>` | — | Bordered box with no data (signatures, stamps) |
| `<skjema-include src="header.html"/>` | — | Shared fragment from the same resource folder |
| `<skjema-page repeat-for="perioder">` + `<tr data-repeat="perioder">` | `List` | The row template is cloned `@Capacity` times per page, and the page is repeated until every element fits. Paths in the row are **relative** (`path="fra"`). |

Rules:
- **Fixed geometry.** Give rows and cells explicit heights in mm, and use `flex: 0 0 <mm>` for widths. Pages are 210×297 mm with `overflow: hidden`, so content that overflows is cut off rather than moved to the next page.
- A path that doesn't exist in the model, or a tag that doesn't match the field type, throws `SkjemaRenderException`.
- Every leaf field in the model must be bound **exactly once** in the HTML (the parity test, step 7).
- Use semantic headings (`h1`/`h2`), `lang` on paragraphs in other languages, and `aria-label` on boxes with no data. This keeps PDF/UA-1 valid: heading order matters.
- Put skjema-specific styles in `<id>.css` with a short class prefix (`la-`, `e001-`). Change `common/components.css` only for genuinely shared components.
- Fonts: use what the container has (Liberation Sans/Serif). The originals are usually LibreOffice exports using the same fonts.

### 6. Converting from a reference PDF

Do this when the input is an existing blankett PDF. The goal is visual parity, not pixel equality.

1. **Never commit the reference PDF.** It often has real personal data. Keep it in `build/` or `/tmp`, and write **obviously fake** test data, such as `TESTESEN, FIKTIV TESTPERSON`, `00000000000` and `0000 TESTBY`.
2. Extract the text verbatim with `pdftotext -layout`. Copy wording exactly, including typos in the original, and don't translate or "improve" it.
3. Get geometry with `pdftotext -bbox-layout`, or with pdfplumber to read words, rects and lines with mm coordinates. Read fonts with `pdffonts`. Get font size, box sizes and line pitch from these.
4. Render ours (step 8), then rasterise both PDFs (`pdftoppm -r 100 -png`). Compare them side by side or as an overlay, and also run a coordinate diff of matched words that flags offsets over 1 mm. Iterate on the CSS one page at a time.
5. Drop barcodes, OCR marks and the original's dynamic data. Keep footers such as `NAV 21-03.05 Fastsatt …`.

### 7. Tests

- **`SkjemaVisualTestCases.examples`:** add one `<ID>_eksempel` case that fills **every** field with fake data. `SkjemaVisualTestCasesTest` fails if an example leaves a leaf field empty or fails validation. `<ID>_tom` (empty) and `<ID>_maks` (`MaxFilledModel`, every field at its max length) are generated automatically for every registered definition.
- **Model↔HTML parity:** `SkjemaRendererTest` asserts `leafFields == data-path set` for E001, plus validation-attribute parity. **Add your definition to these tests.**
- Add page-count assertions if the skjema uses `repeat-for`.
- Validation messages must stay value-free. Jackson errors go through `toSafeError()` (`SafeJacksonError.kt`).

### Shrink to fit and overflow

The font size of text fields shrinks automatically, down to `--skjema-min-font-scale` (0.75 by default, in `components.css`) times the base size:

- **PDF:** `containerFiles/weasyprint/weasyprint-pdfaua` lays out the display HTML and measures each `[data-path] > .skjema-value`. It adds per-field `font-size` rules and lays out again (at most 3 passes). If a field still sticks out at the minimum size, rendering fails: the script exits with code 3 and a JSON list of paths. That becomes `PdfResult.Overflow`, then a validation error `"Teksten får ikke plass i feltet"` on the path (400 from `/skjema`, 422 from `produserBrev`).
- **Fill mode:** `common/fill.js` uses the same algorithm on every text input and textarea, and calls `setCustomValidity` when the text doesn't fit.

Display textareas use `white-space: pre`, and fill textareas use `wrap="off"`. Lines never wrap, so overflow is only horizontal. A fixed line height means shrinking never fixes vertical overflow; too many lines fail at once.

To derive a free-text limit, find the largest number of `i` that renders without `PdfResult.Overflow`. The `<ID>_maks` visual case fills free text with `i` (and patterned fields with `8`) at the limits, so `SkjemaVisualITest` fails if a limit is too high. `SkjemaVisualITest."tekst som ikke faar plass ..."` checks that a W-filled value fails with its path.

- Every field needs `data-path` and a `.skjema-value` child, or it is not measured.
- The script uses WeasyPrint's private `_page_box` API. Re-run the visual tests after any WeasyPrint upgrade.
- Avoid flexbox around fields. WeasyPrint sizes flex items to their content, so the field neither clips nor shrinks. Use explicit heights in mm instead.

### 8. Render locally

WeasyPrint is not a JVM dependency. The tests use `WEASYPRINT_CMD`:

```bash
python3 -m venv /tmp/wp && /tmp/wp/bin/pip install -r brevbaker/pdf-bygger/containerFiles/weasyprint/requirements.txt
WEASYPRINT_CMD=$PWD/brevbaker/pdf-bygger/containerFiles/weasyprint/weasyprint-pdfaua \
PATH=/tmp/wp/bin:$PATH \
./gradlew :brevbaker:pdf-bygger:integrationTest --tests '*SkjemaVisualITest*'
```

Output:
- `brevbaker/pdf-bygger/build/test_visual/pdf/skjema_<case>.pdf`, which CI picks up for visual regression.
- `brevbaker/pdf-bygger/build/test_html/skjema_<case>-{fill,display}.html` (CSS inlined), which you can open in a browser. These are written by the unit test `SkjemaVisualTestCasesTest` on every `:brevbaker:pdf-bygger:test` run, without WeasyPrint.

`SkjemaVisualITest` is skipped without `WEASYPRINT_CMD` unless `CI=true`. A skipped run leaves **stale** PDFs in `build/test_visual`, so don't read them as current.

If system fonts aren't readable (sandbox), point `FONTCONFIG_FILE` at a config that lists `/usr/share/fonts`.

Optional conformance check: `verapdf -f 3a file.pdf` and `-f ua1`. A merged letter + skjema PDF is not PDF/A/UA conformant. Only the standalone skjema part is.

## Verify

```bash
./gradlew :brevbaker:skjema-model:checkKotlinAbi :brevbaker:pdf-bygger:test
# plus the visual render in step 8
```

End to end: POST `/skjema/<ID>/pdf` with a model, or `/v2/produserBrev` with `skjemabestillingJson`. In `developmentMode` the førsteside is a stub.

## Common mistakes

- Putting handwritten fields (signatures, witnesses, dates, anything only the recipient can write) in the model. Only fields Nav fills belong there.
- Non-null model fields, or fields without defaults. Partial prefill and the `_tom` visual case then break.
- Bulk renames that touch model field names, which are domain names and JSON keys. Revert any such hits.
- Forgetting `standardSkjemaRegistry`, `updateKotlinAbi`, or the example test case.
- Free-text limits that are lower than the worst case. Real text is checked at render time, so a tight limit only rejects text that would have fit after shrinking.
- Error messages that echo submitted values. They end up in brevbaker's logs through the 422 body.
- Committing the reference PDF or realistic personal data.
- Adding skjema knowledge to brevbaker or to letter templates. The caller decides which schemas to include, and pdf-bygger owns the contract.
