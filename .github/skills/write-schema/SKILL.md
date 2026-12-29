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
| Model | `brevbaker/pdf-bygger/skjema-model/src/main/kotlin/no/nav/brev/skjema/` | **Published, dependency-free** contract (`no.nav.brev.brevbaker:skjema-model`). Callers such as Pesys build `Skjemabestilling(skjemaer = [Skjemabestilling.Skjema.av(Skjemakatalog.LEVEATTEST, data)])` with it. |
| Catalog | `skjema-model/.../Skjemakatalog.kt` | One typed `SkjemaType(id, tittel, empty)` per skjema, plus `alle`. The **single source of truth** for metadata and the only registration. Consumers list schemas with `Skjemakatalog.alle.map { it.id to it.tittel }` (no reflection), and pdf-bygger builds `SkjemaRegistry.standard` from it. |
| Definition | `pdfbygger/skjema/SkjemaDefinition.kt` | Generic. It is created from the model class by convention, so you write no per-skjema code in pdf-bygger. |
| Pages + CSS | `src/main/resources/skjema/<ID>/side1.html`, `side2.html`, …, optional `<id lowercase>.css` | One `<skjema-page>` per file = one A4 page. Shared components are in `skjema/common/components.css`. |
| Tests | `src/test/kotlin/.../pdfbygger/skjema/` | `SkjemaVisualTestCases` (examples), `SkjemaRendererTest` (model↔HTML parity, automatic for every catalog entry), `SkjemaValidationTest`, `SkjemaPathTest`, `SkjemaModelJsonTest`, `SkjemakatalogTest`. |

Flow:
1. The caller puts a `Skjemabestilling` object in the `skjemabestilling` field of the brevbaker request. The field is typed `Any?`, so brevbaker-api does not depend on skjema-model, and a new skjema needs no brevbaker-api release.
2. Brevbaker passes the value through unchanged.
3. pdf-bygger's `SkjemabestillingHandler` parses the envelope and every model **strictly**: unknown fields are rejected. It validates **all** schemas before rendering anything, then renders HTML, runs WeasyPrint, and appends the result after the letter.

Brevbaker knows nothing about skjema models. pdf-bygger never accepts caller HTML or PDF; it only renders its own templates from typed data.

pdf-bygger also exposes `GET /skjema` (lists skjemaer) and `POST /skjema/{validate,pdf,html/fill,html/display}`. All POST routes take a JSON `SkjemaRequest`: `{"skjemaId": "LEVEATTEST", "spraak": "BOKMAL", "modell": {...}}`. `spraak` is optional and defaults to the skjema's first language. Responses are JSON:

| Route | 200 | 400 |
|---|---|---|
| `validate` | `{"errors": [...]}` (empty list when valid), without running WeasyPrint | invalid request or model |
| `pdf` | `{"pdf": "<base64>"}` | `{"errors": [...]}` for validation or overflow errors |
| `html/fill`, `html/display` | `{"html": "..."}` | invalid request or model |

An unknown skjema or language gives 404. Bodies are limited to `MAX_SKJEMA_BODY_BYTES` (5 MB). The HTML contains a Content-Security-Policy `<meta>` tag, so it also applies when embedded via `srcdoc`: no network, no forms, and only `fill.js` may run (allowed by its SHA-256 hash). Show fill-mode HTML in a sandboxed iframe.

## Naming

- **Technical identifiers in English:** `Definition`, `Handler`, `prepare`, `RenderMode`, …
- **Domain words stay Norwegian:** skjema, sak, vedtak, bruker, tema, enhet, førsteside, vedlegg.
- **Model field names are domain names.** Write them in Norwegian, in the form's own language, e.g. `pensjonist.foedselsnummer`, `perioder[].fra`. They are JSON keys and HTML `path`s, so **never rename them in a bulk refactor**. A rename silently breaks the callers' JSON contract.
- **Skjema id:** SCREAMING_SNAKE_CASE, e.g. `LEVEATTEST`. Once the id is in production it is immutable, like a brevkode. The resource folder is named after the id.

## Steps

### 1. Decide scope with the user first

Ask **one question at a time**. You must know:

- **Which fields Nav prefills or fills in, and which the recipient writes by hand.** Only the Nav fields belong in the model. Fields that are written by hand, plus signatures, stamps and dates, are blank boxes in the HTML with **no** `path`. For example, in Leveattest only section 1 is in the model; the signature and witness sections are plain boxes.
- Which fields are required, and their max lengths and line counts. Take these from the reference layout. Every field has a **fixed size**: no dynamic growth and no page reflow.
- Which lists repeat. A list repeats the **whole page** (`repeat-for`), never as flowing content.
- Which barcodes or other machine-readable marks the original has. Keep them, because they are used for routing when the form is returned.

### 2. Model in `skjema-model`

```kotlin
class MittSkjema(person: Person = Person(), perioder: List<Periode> = emptyList()) : SkjemaModell() {
    val person by group(person)
    val perioder by list(perioder, capacity = 8, empty = ::Periode)

    class Person(navn: String? = null, foedselsnummer: String? = null, adresse: String? = null) : SkjemaFields() {
        val navn by text(navn, required = true, maxLength = 115)
        val foedselsnummer by text(foedselsnummer, required = true, pattern = SkjemaField.Pattern("[0-9]{11}", "Fødselsnummer må være 11 siffer"))
        val adresse by multiline(adresse, lines = 7, lineLength = 115)
    }

    class Periode(fra: LocalDate? = null, beloep: BigDecimal? = null, land: Land? = null) : SkjemaFields() {
        val fra by date(fra, required = true)
        val beloep by number(beloep)
        val land by choice(land)
    }

    enum class Land(override val displayName: String) : SkjemaDisplayName { NO("Norge"), SE("Sverige") }
}
```

Rules:
- **Each field is declared once**, as a property delegate in a plain class extending `SkjemaFields`. The constructor parameter carries the value; the delegate (`text`, `multiline`, `number`, `date`, `bool`, `choice`, `group`, `list`) carries the type and constraints. Callers construct the model with normal named arguments. Jackson serializes the properties and deserializes through the constructor, so parameter and property names must match.
- **Every constructor parameter has a default** (`null`, `false`, `emptyList()` or an empty group). A model can then be partially prefilled, and `SkjemaType.empty` and `list(empty = …)` can build empty instances. Required fields are enforced by `required = true` at validation time, not by Kotlin nullability.
- Field kinds: `text` (single line, `<skjema-text>`), `multiline` (`<skjema-textarea>`, `lines` and `lineLength` are required), `number` (`BigDecimal`), `date` (`LocalDate`), `bool` (checkbox), `choice` (an enum implementing `DisplayName`), `group` (a nested `Fields` class) and `list` (repeated rows; `capacity` is rows per page). Constraints only exist where they make sense, so a misplaced constraint is a compile error.
- **Validation lives in the model.** `model.validate()` returns `SkjemaValidationError(path, message)` with concrete paths (`perioder[1].fra`). Callers can validate before ordering; pdf-bygger runs the same validation.
- **Limits.** Fields with a known format (fnr, phone numbers, codes, case numbers) get their real limit from the format, often with a `SkjemaField.Pattern`. Free text (names, addresses, places, descriptions) gets a worst-case limit: the number of `i` characters that fit at the minimum font size. Nothing longer can ever fit. Whether a real value fits is decided when the PDF is rendered (see *Shrink to fit and overflow* below). For `multiline` the max length is derived as `lines × lineLength + (lines − 1)`.
- Parts the recipient fills in on paper are not in the model. Draw them as plain HTML (empty boxes, lines, `skjema-check` squares) in the page.
- `SkjemaField.Pattern(regex, message)`. The message is shown to users and returned in the 422 error. Keep it static and **never include the value**.
- The top-level model class extends `SkjemaModell` (nested classes extend `SkjemaFields`). It carries no metadata; id and title live in `Skjemakatalog` (step 4).
- Unknown JSON fields are rejected. Callers on an older skjema-model version can therefore keep working only while you add fields, not when you remove them.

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

### 4. Registration

Add a typed entry to `Skjemakatalog` in skjema-model and include it in `alle`. That is all.

```kotlin
val MITT_SKJEMA = SkjemaType("MITT_SKJEMA", mapOf(SkjemaSpraak.BOKMAL to "Mitt skjema"), ::MittSkjema)
```

`tittel` becomes the title in the letter's attachment list. The entry holds only what the ordering system needs; rendering details such as page count live in pdf-bygger's resources. `SkjemakatalogTest` checks that each model class is used by only one entry.

pdf-bygger then:
- reads pages `skjema/<ID>/side1.html`, `side2.html`, … until the next number is missing (so never leave a gap),
- includes `skjema/<ID>/<id lowercase>.css` if it exists,
- fails at startup (and in `SkjemakatalogTest`) if `side1.html` is missing or two schemas share an id. A page lost to a numbering gap is caught by the parity test, since its fields are no longer bound.

### 5. HTML pages

Each file contains exactly one root `<skjema-page>`. Any other root element throws `SkjemaRenderException`. The renderer turns the custom elements into plain HTML. It renders form controls in `RenderMode.FILL` (`POST /skjema/html/fill`) and static values in `RenderMode.DISPLAY`, which is what goes to the PDF.

| Element | Binds to | Notes |
|---|---|---|
| `<skjema-text path="a.b"/>` | `text` | Single line |
| `<skjema-textarea path="a.b"/>` | `multiline` | `lines` sets the height |
| `<skjema-number path="x" unit="kr"/>` | `number` | `unit` is optional and shown after the value in DISPLAY mode |
| `<skjema-date path="x"/>` | `date` | Rendered as `dd.MM.yyyy` |
| `<skjema-select path="x"/>` | `choice` | Options come from `SkjemaDisplayName` |
| `<skjema-radio path="x"/>` | `choice` | All options |
| `<skjema-checkbox path="x">label</skjema-checkbox>` | `bool` | |
| `<skjema-static path="x"/>` | any | Shows the value as read-only text, also in FILL mode |
| `<skjema-barcode data="{a.b}1234" module="0.2152" height="6.7" label="{c}"/>` | — | Code 128 (set B), drawn as an inline `<svg>`. `{path}` placeholders are filled from the model. Shown only in DISPLAY mode, and only when every placeholder has a value. In FILL mode each placeholder path that no visible field binds becomes a hidden input, so the value is kept but not editable. Placeholders count as bindings for the parity test. `module` and `height` are in mm. |
| `<skjema-page repeat-for="perioder">` + `<tr data-repeat="perioder">` | `list` | The row template is cloned `capacity` times per page, and the page is repeated until every element fits. Paths in the row are **relative** (`path="fra"`). |

Rules:
- **Layout is plain HTML/CSS.** The renderer only handles what differs between FILL and DISPLAY (fields, barcodes, repeated rows). Sections, rows, labels and boxes are written as ordinary elements in the page HTML and styled in `<id>.css`. `common/components.css` has optional `skjema-section`/`skjema-row` classes (see `TEST/side1.html`).
- **Fixed geometry.** Give rows and cells explicit heights in mm, and use `flex: 0 0 <mm>` for widths. Pages are 210×297 mm with `overflow: hidden`, so content that overflows is cut off rather than moved to the next page.
- A path that doesn't exist in the model, or a tag that doesn't match the field type, throws `SkjemaRenderException`.
- Every leaf field in the model must be bound **exactly once** in the HTML (the parity test, step 7).
- Use semantic headings (`h1`/`h2`), `lang` on paragraphs in other languages, and `aria-label` on boxes with no data. This keeps PDF/UA-1 valid: heading order matters.
- Put skjema-specific styles in `<id>.css` with a short class prefix (`la-`, `e001-`). Change `common/components.css` only for genuinely shared components.
- **Self-contained.** No inline scripts or event handlers (`onclick` …); the CSP blocks them. Skjemaer are fully self-contained, so WeasyPrint's URL fetcher rejects **every** URL. Any `url(...)`, `<img src>` or `<link href>` stops rendering with `PdfResult.Failure`, whether it is `file`, `http`, relative or `data:`, and so does a reference inside an SVG. Graphics are generated by the renderer, as inline `<svg>` with `<skjema-barcode>`; model data never becomes an image. `SkjemaRessurserTest` fails if a template contains `src=`, `href=`, `url(`, `data:`, `<img>`, `<svg>` or the like.
- Fonts: WeasyPrint only sees Source Sans 3, the same files Typst uses (`containerFiles/fonts/truetype/sourcesans3`, configured in `containerFiles/weasyprint/fonts.conf`). There are no other fonts and no fallback, so use `var(--skjema-font)` and never add `@font-face` or other families. In fill mode, browsers fall back to Arial because the CSP blocks web fonts. Arial is wider, so the browser fit check is stricter than the PDF.

### 6. Converting from a reference PDF

Do this when the input is an existing blankett PDF. The goal is visual parity, not pixel equality.

1. **Never commit the reference PDF.** It often has real personal data. Keep it in `build/` or `/tmp`, and write **obviously fake** test data, such as `TESTESEN, FIKTIV TESTPERSON`, `00000000000` and `0000 TESTBY`.
2. Extract the text verbatim with `pdftotext -layout`. Copy wording exactly, including typos in the original, and don't translate or "improve" it.
3. Get geometry with `pdftotext -bbox-layout`, or with pdfplumber to read words, rects and lines with mm coordinates. Read fonts with `pdffonts`. Get font size, box sizes and line pitch from these.
4. Render ours (step 8), then rasterise both PDFs (`pdftoppm -r 100 -png`). Compare them side by side or as an overlay, and also run a coordinate diff of matched words that flags offsets over 1 mm. Iterate on the CSS one page at a time.
5. Recreate barcodes with `<skjema-barcode>`. Measure module width, height and position from the reference, and decode both PDFs with `zbarimg` to check the payload. Drop OCR marks and the original's dynamic data. Keep footers such as `NAV 21-03.05 Fastsatt …`.

### 7. Tests

- **`SkjemaVisualTestCases.examples`:** add one `<ID>_eksempel` case that fills **every** field with fake data. `SkjemaVisualTestCasesTest` fails if an example leaves a leaf field empty or fails validation. `<ID>_maks` (`MaxFilledModel`, every field at its max length) is generated automatically for every registered definition.
- **Model↔HTML parity:** `SkjemaRendererTest` asserts `scalar paths == data-path set` and validation-attribute parity for every catalog entry automatically.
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
- Python dependencies are pinned with hashes in `containerFiles/weasyprint/requirements.txt`, which is generated from `requirements.in`. Dependabot updates it. To regenerate it by hand, run the `uv pip compile` command shown in the header of `requirements.txt` from `containerFiles/weasyprint`, e.g. `docker run --rm -u "$(id -u):$(id -g)" -e UV_CACHE_DIR=/tmp/uv -v "$PWD":/w -w /w ghcr.io/astral-sh/uv:python3.13-bookworm-slim uv pip compile …`. Never hand-edit it.
- Avoid flexbox around fields. WeasyPrint sizes flex items to their content, so the field neither clips nor shrinks. Use explicit heights in mm instead.

### 8. Render locally

WeasyPrint is not a JVM dependency. It is installed self-contained under `/opt/weasyprint` in the pdf-bygger image (Wolfi build stage in the `Dockerfile`), and every test that needs it runs against that image through Testcontainers. `SkjemaVisualITest` calls `/skjema/pdf` and the development-only `/utvikling/weasyprint` endpoint:

```bash
./gradlew :brevbaker:pdf-bygger:build
docker compose build pdf-bygger
BRUK_LOKAL_PDF_BYGGER=true ./gradlew :brevbaker:pdf-bygger:integrationTest --tests '*SkjemaVisualITest*'
```

Output:
- `brevbaker/pdf-bygger/build/test_visual/pdf/skjema_<case>.pdf`, which CI picks up for visual regression.
- `brevbaker/pdf-bygger/build/test_html/skjema_<case>-{fill,display}.html` (CSS inlined), which you can open in a browser. These are written by the unit test `SkjemaVisualTestCasesTest` on every `:brevbaker:pdf-bygger:test` run, without WeasyPrint.

The `TEST` skjema and `/utvikling/weasyprint` exist only when pdf-bygger runs with `-Dio.ktor.development=true` (Testcontainers and docker-compose set it).

Optional conformance check: `verapdf -f 3a file.pdf` and `-f ua1`. A merged letter + skjema PDF is not PDF/A/UA conformant. Only the standalone skjema part is.

## Verify

```bash
./gradlew :brevbaker:skjema-model:checkKotlinAbi :brevbaker:pdf-bygger:test
# plus the visual render in step 8
```

End to end: POST `/skjema/pdf` with a `SkjemaRequest`, or `/v2/produserBrev` with a `skjemabestilling` object. Use `POST /skjema/validate` for a quick check without WeasyPrint.

## Common mistakes

- Putting handwritten fields (signatures, witnesses, dates, anything only the recipient can write) in the model. Only fields Nav fills belong there.
- Non-null model fields, or fields without defaults. Partial prefill then breaks.
- Bulk renames that touch model field names, which are domain names and JSON keys. Revert any such hits.
- Forgetting to add the entry to `Skjemakatalog.alle`, `updateKotlinAbi`, or the example test case.
- Adding per-skjema Kotlin code in pdf-bygger. Everything is derived from the catalog entry and the resource folder.
- Free-text limits that are lower than the worst case. Real text is checked at render time, so a tight limit only rejects text that would have fit after shrinking.
- Error messages that echo submitted values. They end up in brevbaker's logs through the 422 body.
- Committing the reference PDF or realistic personal data.
- Adding skjema knowledge to brevbaker or to letter templates. The caller decides which schemas to include, and pdf-bygger owns the contract.
