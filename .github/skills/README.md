# Skills

Task-specific recipes for AI coding assistants working in this repo.

Each skill is a single Markdown file describing a focused task, with:

- **When to use it** — the triggering situation.
- **Prerequisites** — files/context the agent must read first.
- **Steps** — ordered, copy-pasteable.
- **Verification** — the exact command that proves the task is done.
- **Common mistakes** — what breaks in practice.

## Available skills

### Recipes (full task workflows)

| File | Task |
|---|---|
| [`write-template/SKILL.md`](write-template/SKILL.md) | Author a letter template (Dto design, brevkode rules, template skeleton, fixture wiring, registration). Shared between autobrev and redigerbar. Cross-references the DSL sub-skills below for the DSL body itself. |
| [`write-template/write-redigerbar-template.md`](write-template/write-redigerbar-template.md) | Deltas on top of `SKILL.md` for `RedigerbarTemplate`: `Saksbehandlervalg`/fagsystem split, Skribenten-visible metadata (`kategori`, `brevkontekst`, `sakstyper`), feature toggle, and the `fritekst(...)` editable placeholder. |
| [`write-template/convert-exstream-letter.md`](write-template/convert-exstream-letter.md) | Turn the output of the Exstream-to-brevbaker converter into a compilable, idiomatic legacy template. Covers data-minimised Dto design with PESYS traceability comments, `SYS_TableRow`→`forEach`, `<FRITEKST>` conversion, table restoration, and simplification. |
| [`letter-editor-actions/SKILL.md`](letter-editor-actions/SKILL.md) | Write or refactor LetterEditor actions in `skribenten-web/frontend/src/Brevredigering/LetterEditor/actions` — `withPatches` pattern, focus/index safety, `deleted*` bookkeeping, table/list invariants, utility-first edits, and prioritized DRY refactor targets. |
| [`page-layout-height/SKILL.md`](page-layout-height/SKILL.md) | Size a route component or layout correctly against `.page-margins`' bounded, non-scrolling height — `height`/`flexGrow`/`minHeight`/`overflowY` conventions and the `ThreeSectionLayout` reference implementation. |
| [`write-schema/SKILL.md`](write-schema/SKILL.md) | Add or change a skjema (blankett) in pdf-bygger: typed prefill model in `skjema-model` (versioning, ABI), fixed-layout A4 HTML with `skjema-*` components, registration, visual/parity tests, converting from a reference PDF. |

### DSL sub-skills (focused references for one DSL topic each)

Distilled from [`docs/modules/ROOT/pages/dsl/`](../../docs/modules/ROOT/pages/dsl/) and the practical experience of writing letter templates. Each is self-contained and cross-references its neighbours.

| File | Topic |
|---|---|
| [`write-template/dsl-scopes.md`](write-template/dsl-scopes.md) | Scope hierarchy (`TemplateRootScope` → `OutlineScope` → `ParagraphScope` → `TextScope` / `PlainTextScope`); reading scope-related compile errors. |
| [`write-template/dsl-text-and-formatting.md`](write-template/dsl-text-and-formatting.md) | `bokmal { +"…" }` text composition, formatter catalogue (Int, Kroner, Double, dates, Telefonnummer, Foedselsnummer, …), order of preference for `Kroner`. |
| [`write-template/dsl-control-structures.md`](write-template/dsl-control-structures.md) | `showIf` / `orShow` / `orShowIf`, `ifNotNull` / `orIfNotNull`, `ifElse`, `forEach`, predicate operators (`and` / `or` / `not` / `equalTo` / `isOneOf` / …). |
| [`write-template/dsl-tables-and-lists.md`](write-template/dsl-tables-and-lists.md) | `paragraph { table { … } }` and `paragraph { list { … } }`; column alignment, `columnSpan`, dynamic rows/items, `KronerText` for money cells. |
| [`write-template/dsl-phrases.md`](write-template/dsl-phrases.md) | `OutlinePhrase` / `ParagraphPhrase` / `TextOnlyPhrase` / `PlainTextOnlyPhrase`; search-before-you-write rule; standard end-of-letter phrases. |
| [`write-template/dsl-attachments.md`](write-template/dsl-attachments.md) | `createAttachment` / `includeAttachment` / `includeAttachmentIfNotNull`; `EmptyVedleggData`. |

## Using the skills from an AI assistant

The skills are plain Markdown and tool-agnostic. How they reach the assistant depends on the tool:

- **GitHub Copilot (JetBrains / VS Code)** — the repo ships prompt files under [`../prompts/`](../prompts/). Invoke `/write-letter` or `/review-letter-template` in Copilot Chat to run the skills with guided inputs. For ad-hoc use, attach a skill with `#file:.github/skills/write-template/SKILL.md` in the chat input.
- **Claude Code, Junie** — read `AGENTS.md` at the repo root automatically and follow relative links, so the skills are picked up without extra setup.
- **JetBrains AI Assistant** — does not auto-load `AGENTS.md`; attach the skill file manually via the chat panel's file-attach button.


