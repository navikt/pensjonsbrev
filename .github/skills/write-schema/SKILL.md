---
name: write-schema
description: Add or change a skjema (blankett) in pdf-bygger — typed data class in skjema-model, one kotlinx.html mal that renders as editor, display and PDF, registration, contract JSON, visual tests via reg-suit.
---

# Write a skjema

A skjema is two files:

| What | Where |
|---|---|
| Data class with the fields Nav fills in | `brevbaker/pdf-bygger/skjema-model/src/main/kotlin/no/nav/brev/skjema/<Navn>.kt` |
| Mal (kotlinx.html, one or more A4 pages) and its CSS | `brevbaker/pdf-bygger/src/main/kotlin/no/nav/pensjon/brev/pdfbygger/skjema/<navn>/` |

The same mal renders as an editor (inputs in the boxes), a display version and the PDF. Reference implementation: `Leveattest.kt`, `leveattest/LeveattestMal.kt` and `leveattest/leveattest.css`.

## When to use it

Adding a new skjema, or changing the fields, text or layout of an existing one.

## Prerequisites

Read `Leveattest.kt`, `LeveattestMal.kt`, `Skjemamal.kt` and `skjema.css` first. For a new skjema, get the reference PDF. Do not commit it.

## Steps

### 1. Data class

```kotlin
data class Eksempelskjema(
    val navn: String,
    val foedselsnummer: Foedselsnummer,
    val telefon: String?,
    val verge: Verge?,
) : Skjema {
    override val type get() = Skjematype.EKSEMPELSKJEMA
}

data class Verge(val navn: String, val adresse: String)
```

- Non-null means required. Nullable means optional.
- An optional group with only blank fields becomes `null`. If any field is filled, its required fields are required.
- Only include fields Nav fills in. Boxes for handwriting (signatures, dates, witnesses) are plain layout.
- Format checks belong in value types (`@JvmInline value class`) in `Verdier.kt`. A new value type must also be added to the field types in `Skjemamodell.kt`.
- Checks across fields go in `init { require(...) { "melding" } }`. The message must never contain the value.
- `skjema-model` must stay free of dependencies, including Jackson annotations. Consumers serialize the model with plain Jackson + `KotlinModule`: value classes become bare values and `Skjema.type` writes the type name. Only pdf-bygger reads skjemaer (`withSkjemaValidation()` in `SkjemaJson.kt`).

### 2. Mal

```kotlin
internal object EksempelskjemaMal : Skjemamal<Eksempelskjema>(Skjematype.EKSEMPELSKJEMA, Eksempelskjema::class) {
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
- Model fields that are not in the mal become hidden inputs in the editor, so they survive editing.
- Write static text directly in the mal. Use `spraak` when the text varies by language.
- Use heights in mm in the CSS. Avoid flexbox around fields: WeasyPrint sizes flex items to their content, so overflow is not detected.
- Prefix CSS classes with a short code for the skjema (`la-` for Leveattest).

### 3. Register

The JSON type name is `Skjema.type`, a `Skjematype` entry in `Skjema.kt`. Every skjema overrides it (`override val type get() = Skjematype.LEVEATTEST`). pdf-bygger finds the mal by this name when reading. Renaming the entry changes the contract; renaming the class does not.

1. A `Skjematype` entry, and `skjemamaler` and `malFor` in `Skjemamaler.kt` with the same `type` in the mal.
2. An example in `SkjemaJsonKontraktTest` and the contract file `brevbaker/pdf-bygger/src/test/resources/skjema/<TYPE>.json`.
3. Examples in `Skjemaeksempler.kt`: one normal, and one that fills the fields to their limits. Use fake data only.

The compiler or a unit test fails if any of these is missing.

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
BRUK_LOKAL_PDF_BYGGER=true ./gradlew :brevbaker:pdf-bygger:integrationTest --tests '*SkjemaVisualITest*'
```

This writes the PDFs to `brevbaker/pdf-bygger/build/test_visual/pdf/`. Compare them with the reference PDF. In CI, reg-suit compares them with `main` and reports visual changes on the PR. Add a test that decodes the barcode if the skjema has one.

## Common mistakes

- Approving reg-suit changes without looking at them.
- Forgetting to rebuild the image after a code or CSS change. The integration test then runs against the old version.
- Putting width or line limits in the model. They belong in the mal.
- Real personal data in examples.
- Hand-editing `containerFiles/weasyprint/requirements.txt`. It is generated from `requirements.in`; the command is in its header.
- Upgrading WeasyPrint without running the visual tests. The wrapper uses its private layout API to find overflow.
