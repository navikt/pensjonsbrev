import assert from "node:assert/strict";
import { test } from "node:test";

import lintStagedConfig from "../lint-staged.config.ts";
import { checkSource } from "./klikksporing-lint.mjs";

const imports = `
  import { Button as Knapp, Accordion, ActionMenu } from "@navikt/ds-react";
  import { Link as RouterLink } from "@tanstack/react-router";
  import { klikksporing, sporKlikk, sporÅpning } from "~/utils/klikksporing";
  import { trackEvent } from "~/utils/innblikk";
`;
const check = (jsx, extra = "") => checkSource(`${imports}\n${extra}\nconst view = () => (${jsx});`);

test("requires tracking or a non-empty exclusion for interactive controls", () => {
  for (const jsx of [
    "<Knapp>Lagre</Knapp>",
    "<button>Ja</button>",
    '<a href="/">Hjem</a>',
    '<input type="submit" />',
    '<div role="button" />',
    "<RouterLink to='/' />",
    "<Accordion.Item />",
    "<ActionMenu.Item />",
    '<Knapp data-klikksporing-unntatt="" />',
  ]) {
    assert.equal(check(jsx).length, 1, jsx);
  }
  assert.equal(check('<Knapp data-klikksporing-unntatt="Kun eksempel" />').length, 0);
  assert.equal(check('<input type="text" />').length, 0);
});

test("accepts attribute and explicit event tracking", () => {
  assert.equal(check('<Knapp {...klikksporing({ lenketekst: "Lagre", komponent: "brev" })} />').length, 0);
  assert.equal(check('<button data-sporing-event="navigere" data-sporing-event-lenketekst="Ja" />').length, 0);
  assert.equal(check("<RouterLink onClick={() => sporKlikk({ lenketekst: 'Hjem', komponent: 'meny' })} />").length, 0);
  assert.equal(
    check('<Accordion.Item onOpenChange={sporÅpning({ lenketekst: "Brev", komponent: "meny" })} />').length,
    0,
  );
  assert.equal(
    check("<ActionMenu.Item onSelect={handleSelect} />", 'const handleSelect = () => trackEvent("navigere", {});')
      .length,
    0,
  );
});

test("does not mistake unrelated props or non-click tracking for click tracking", () => {
  assert.equal(check("<Knapp {...props} onClick={save} />").length, 1);
  assert.equal(check('<Knapp onClick={() => trackEvent("brev sendt")} />').length, 1);
  assert.equal(check('<Knapp onClick={() => klikksporing({ lenketekst: "x", komponent: "x" })} />').length, 1);
  assert.equal(check('<Accordion.Item onOpenChange={() => trackEvent("navigere")} />').length, 1);
  assert.equal(check('<ActionMenu.Item {...klikksporing({ lenketekst: "x", komponent: "x" })} />').length, 1);
  assert.equal(check('<RouterLink {...klikksporing({ lenketekst: "x", komponent: "x" })} />').length, 1);
});

test("supports namespace imports and reports locations", () => {
  const result = checkSource('import * as Aksel from "@navikt/ds-react";\nconst x = <Aksel.Button />;');
  assert.deepEqual(
    result.map(({ line, column }) => ({ line, column })),
    [{ line: 2, column: 11 }],
  );
});

test("lint-staged runs the click check for staged TSX files", () => {
  const task = lintStagedConfig["*.{ts,tsx,cts,mts}"].at(-1);
  assert.deepEqual(task(["/src/component.tsx", "/src/helper.ts"]), [
    'npm run lint:klikksporing -- "/src/component.tsx"',
  ]);
  assert.deepEqual(task(["/src/helper.ts"]), []);
});
