---
name: write-schema
description: Add or change a skjema (blankett) in pdf-bygger — typed data class in skjema-model, one kotlinx.html page that renders as editor, display and PDF, registration, contract JSON, visual tests against approved images.
---

# Write a skjema

A skjema is two files:

| What | Where |
|---|---|
| Data class with the fields Nav fills in | `brevbaker/pdf-bygger/skjema-model/src/main/kotlin/no/nav/brev/skjema/<Navn>.kt` |
| A4 page (kotlinx.html) and its CSS | `brevbaker/pdf-bygger/src/main/kotlin/no/nav/pensjon/brev/pdfbygger/skjema/<navn>/` |

The same page renders as an editor (inputs in the boxes), a display version and the PDF. Reference implementation: `Leveattest.kt`, `leveattest/LeveattestSide.kt` and `leveattest/leveattest.css`.

## When to use it

Adding a new skjema, or changing the fields, text or layout of an existing one.

## Prerequisites

Read `Leveattest.kt`, `LeveattestSide.kt`, `Skjemaside.kt` and `skjema.css` first. For a new skjema, get the reference PDF. Do not commit it.

## Steps

### 1. Data class

```kotlin
data class Eksempelskjema(
    val navn: String,
    val foedselsnummer: Foedselsnummer,
    val telefon: String?,
    val verge: Verge?,
) : Skjema

data class Verge(val navn: String, val adresse: String)
```

- Non-null means required. Nullable means optional.
- An optional group with only blank fields becomes `null`. If any field is filled, its required fields are required.
- Only include fields Nav fills in. Boxes for handwriting (signatures, dates, witnesses) are plain layout.
- Format checks belong in value types in `Verdier.kt`. A new value type must also be added to the field types in `Skjemamodell.kt`.
- Checks across fields go in `init { require(...) { "melding" } }`. The message must never contain the value.
- `skjema-model` must stay free of dependencies.

### 2. Page

```kotlin
internal object EksempelskjemaSide : Skjemaside<Eksempelskjema>("EKSEMPELSKJEMA", Eksempelskjema::class) {
    override val titler = mapOf(
        Markup.Spraak.BOKMAL to "Eksempelskjema",
        Markup.Spraak.NYNORSK to "Eksempelskjema",
        Markup.Spraak.ENGLISH to "Example form",
    )
    override val css = ressurs("eksempelskjema.css")

    override fun Skjemabygger<Eksempelskjema>.innhold() {
        side {
            felt(Eksempelskjema::navn, "Navn", linjer = 2)
            felt(Eksempelskjema::foedselsnummer, "Fødselsnummer")
            gruppe(Eksempelskjema::verge) {
                felt(Verge::navn, "Navn på verge")
            }
        }
    }
}
```

- `side { }` is one A4 sheet.
- `felt(property, ledetekst, linjer)` writes the label and the field.
- `verdi(property)` gives the typed value, or `null` when it is missing or invalid. Use it with Kotlin `if` for conditional content, and for barcodes.
- `strekkode(...)` writes a Code 128 barcode. Pass `null` as data when the values are incomplete.
- Model fields that are not on the page become hidden inputs in the editor, so they survive editing.
- Write static text directly on the page. Use `spraak` when the text varies by language.
- Use heights in mm in the CSS. Avoid flexbox around fields: WeasyPrint sizes flex items to their content, so overflow is not detected.
- Prefix CSS classes with a short code for the skjema (`la-` for Leveattest).

### 3. Register

1. `skjematyper` in `brevbaker/serialization/.../SkjemaJacksonModule.kt`, with the same type name as the page.
2. `skjemasider` and `sideFor` in `Skjemasider.kt`.
3. An example in `SkjemaJacksonModuleTest` and the contract file `brevbaker/serialization/src/test/resources/skjema/<TYPE>.json`.
4. Examples in `Skjemaeksempler.kt`: one normal, and one that fills the fields to their limits. Use fake data only.

The compiler or a unit test fails if any of the first three is missing, or if the skjema has no example.

### 4. Version and ABI

Bump `gradle/published/skjema-model.properties`, then:

```bash
./gradlew :brevbaker:skjema-model:updateKotlinAbi :brevbaker:skjema-model:publishToMavenLocal
```

Changing an existing skjema must be backwards compatible. pdf-bygger ignores unknown fields and logs their names, so remove a field from pdf-bygger first. Add new fields as nullable until every consumer sends them. A change in an existing contract JSON file is a change in the wire format.

## Overflow

Text shrinks to a minimum size (`--skjema-min-font-scale` in `skjema.css`). If it still does not fit, `/pdf` and letter orders answer 422 with the field name. In the editor the field is marked invalid.

## API

| Endpoint | Result |
|---|---|
| `POST /skjema/<TYPE>/editor` | HTML with inputs |
| `POST /skjema/<TYPE>/visning` | HTML without inputs |
| `POST /skjema/<TYPE>/valider` | `{"feil": []}`, or 422 with the errors |
| `POST /skjema/<TYPE>/pdf` | PDF, or 422 with the errors |

The body is an `Utkast<T>`: a flat JSON object with raw values and dotted names for groups (`verge.navn`). Language is `?spraak=BOKMAL|NYNORSK|ENGLISH`. Errors are `{felt, melding}` and never contain values.

In a letter order, skjemaer are sent as `skjemaer` on `LetterPDFRequest`.

## Verification

```bash
./gradlew :brevbaker:skjema-model:check :brevbaker:serialization:check :brevbaker:pdf-bygger:check
```

Open the files in `brevbaker/pdf-bygger/build/test_html/skjema/` in a browser to check the editor and display versions.

Then the PDF, which needs Docker:

```bash
./gradlew :brevbaker:pdf-bygger:installDist
docker compose build pdf-bygger
BRUK_LOKAL_PDF_BYGGER=true OPPDATER_GODKJENTE_SKJEMA=true ./gradlew :brevbaker:pdf-bygger:integrationTest --tests '*SkjemaVisualITest*'
```

This writes approved images to `brevbaker/pdf-bygger/src/test/resources/skjema/godkjent/`. Compare them with the reference PDF before committing, and run again without `OPPDATER_GODKJENTE_SKJEMA`. Add a test that decodes the barcode if the skjema has one.

## Common mistakes

- Approving new images without looking at them. The test then protects the wrong layout.
- Forgetting to rebuild the image after a code or CSS change. The integration test then runs against the old version.
- Putting width or line limits in the model. They belong on the page.
- Real personal data in examples.
- Hand-editing `containerFiles/weasyprint/requirements.txt`. It is generated from `requirements.in`; the command is in its header.
- Upgrading WeasyPrint without running the visual tests. The wrapper uses its private layout API to find overflow.
