import { readdirSync, readFileSync } from "node:fs";
import { isAbsolute, relative, resolve } from "node:path";
import { pathToFileURL } from "node:url";

import ts from "typescript";

const akselControls = new Set([
  "Button",
  "CopyButton",
  "Link",
  "InternalHeader.Button",
  "InternalHeader.UserButton",
  "Tabs.Tab",
  "Chips.Toggle",
  "ActionMenu.Item",
  "Search.Button",
  "Accordion.Item",
  "ExpansionCard",
  "ReadMore",
]);
const openingControls = new Set(["Accordion.Item", "ExpansionCard", "ReadMore"]);

export function checkSource(text, filename = "file.tsx") {
  const source = ts.createSourceFile(filename, text, ts.ScriptTarget.Latest, true, ts.ScriptKind.TSX);
  const imports = new Map();
  const functions = new Map();
  const diagnostics = [];

  function collect(node) {
    if (ts.isImportDeclaration(node) && ts.isStringLiteral(node.moduleSpecifier)) {
      const module = node.moduleSpecifier.text;
      const bindings = node.importClause?.namedBindings;
      if (bindings && ts.isNamedImports(bindings)) {
        for (const specifier of bindings.elements) {
          imports.set(specifier.name.text, { module, name: (specifier.propertyName ?? specifier.name).text });
        }
      } else if (bindings && ts.isNamespaceImport(bindings)) {
        imports.set(bindings.name.text, { module, name: "" });
      }
    }
    if (ts.isFunctionDeclaration(node) && node.name) functions.set(node.name.text, node);
    if (ts.isVariableDeclaration(node) && ts.isIdentifier(node.name) && node.initializer) {
      functions.set(node.name.text, node.initializer);
    }
    ts.forEachChild(node, collect);
  }
  collect(source);

  function containsTracking(node, allowed, seen = new Set()) {
    if (ts.isCallExpression(node)) {
      const callee = node.expression;
      if (ts.isIdentifier(callee)) {
        const imported = imports.get(callee.text);
        if (imported?.module.endsWith("/clickTracking") && allowed.has(imported.name)) return true;
        if (
          imported?.module.endsWith("/innblikk") &&
          imported.name === "trackEvent" &&
          (allowed.has("trackClick") || allowed.has("createOpenTrackingHandler")) &&
          node.arguments[0] &&
          ts.isStringLiteral(node.arguments[0]) &&
          node.arguments[0].text === (allowed.has("createOpenTrackingHandler") ? "accordion åpnet" : "navigere")
        )
          return true;
        if (!seen.has(callee.text) && functions.has(callee.text)) {
          seen.add(callee.text);
          if (containsTracking(functions.get(callee.text), allowed, seen)) return true;
        }
      }
    }
    if (ts.isIdentifier(node) && functions.has(node.text) && !seen.has(node.text)) {
      seen.add(node.text);
      if (containsTracking(functions.get(node.text), allowed, seen)) return true;
    }
    return ts.forEachChild(node, (child) => containsTracking(child, allowed, seen)) ?? false;
  }

  function visit(node) {
    if (ts.isJsxOpeningElement(node) || ts.isJsxSelfClosingElement(node)) {
      const tag = node.tagName.getText(source);
      const [root, ...parts] = tag.split(".");
      const imported = imports.get(root);
      const canonical = imported ? [imported.name, ...parts].filter(Boolean).join(".") : tag;
      const isAksel = imported?.module === "@navikt/ds-react" && akselControls.has(canonical);
      const isRouter = imported?.module === "@tanstack/react-router" && canonical === "Link";
      const attrs = node.attributes.properties;
      const named = (name) => attrs.find((attr) => ts.isJsxAttribute(attr) && attr.name.getText(source) === name);
      const literal = (name) => {
        const value = named(name)?.initializer;
        return value && ts.isStringLiteral(value) ? value.text : undefined;
      };
      const isNative =
        ["a", "button"].includes(tag) ||
        (tag === "input" && ["button", "submit", "reset", "image"].includes(literal("type"))) ||
        (/^[a-z]/.test(tag) && ["button", "link", "menuitem"].includes(literal("role")));
      const exclusion = named("data-klikksporing-unntatt");
      const reason = exclusion?.initializer;
      const hasReason = reason && ts.isStringLiteral(reason) && reason.text.trim().length > 0;
      const tracks = (name, allowed) => {
        const value = named(name)?.initializer;
        return value && ts.isJsxExpression(value) && value.expression && containsTracking(value.expression, allowed);
      };
      const report = (message) => {
        const { line, character } = source.getLineAndCharacterOfPosition(node.getStart(source));
        diagnostics.push({ line: line + 1, column: character + 1, message });
      };
      if (imported?.module === "@navikt/ds-react" && canonical === "Search" && !hasReason) {
        const clearButton = named("clearButton")?.initializer;
        const clearDisabled =
          clearButton && ts.isJsxExpression(clearButton) && clearButton.expression?.kind === ts.SyntaxKind.FalseKeyword;
        if (!clearDisabled && !tracks("onClear", new Set(["trackClick"]))) {
          report(`<${tag}> requires click tracking on onClear or data-klikksporing-unntatt with a reason.`);
        }
        const hasChildren =
          ts.isJsxElement(node.parent) &&
          node.parent.children.some((child) => !ts.isJsxText(child) || child.text.trim().length > 0);
        if (literal("variant") !== "simple" && !hasChildren && !tracks("onSearchClick", new Set(["trackClick"]))) {
          report(`<${tag}> requires click tracking on onSearchClick or data-klikksporing-unntatt with a reason.`);
        }
      }
      if (isAksel || isRouter || isNative) {
        const isOpening = openingControls.has(canonical) && isAksel;
        const handlers = isOpening ? ["onToggle", "onOpenChange"] : ["onClick", "onSelect"];
        const allowed = new Set(isOpening ? ["createOpenTrackingHandler"] : ["trackClick"]);
        const trackedHandler = handlers.some((name) => tracks(name, allowed));
        const as = named("as")?.initializer;
        const routerAs =
          as &&
          ts.isJsxExpression(as) &&
          as.expression &&
          ts.isIdentifier(as.expression) &&
          imports.get(as.expression.text)?.module === "@tanstack/react-router" &&
          imports.get(as.expression.text)?.name === "Link";
        const supportsAttributes =
          !isOpening &&
          (!(isRouter || routerAs || tag === "a" || (isAksel && canonical === "Link") || literal("as") === "a") ||
            literal("target") === "_blank") &&
          (canonical !== "ActionMenu.Item" || literal("as") === "a" || (routerAs && literal("target") === "_blank"));
        const trackedSpread =
          supportsAttributes &&
          attrs.some(
            (attr) =>
              ts.isJsxSpreadAttribute(attr) &&
              containsTracking(attr.expression, new Set(["getClickTrackingAttributes"])),
          );
        const trackedAttributes =
          supportsAttributes &&
          literal("data-sporing-event") === "navigere" &&
          (named("data-sporing-event-lenketekst") || named("data-sporing-event-destinasjon"));
        if (!hasReason && !trackedHandler && !trackedSpread && !trackedAttributes) {
          report(`<${tag}> requires click tracking or data-klikksporing-unntatt with a reason.`);
        }
      }
    }
    ts.forEachChild(node, visit);
  }
  visit(source);
  return diagnostics;
}

function sourceFiles(directory) {
  return readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    const path = resolve(directory, entry.name);
    if (entry.isDirectory()) return sourceFiles(path);
    return entry.isFile() && path.endsWith(".tsx") && !/\.(test|cy)\.tsx$/.test(path) ? [path] : [];
  });
}

function main() {
  const root = resolve("src");
  const files = process.argv.length > 2 ? process.argv.slice(2).map((file) => resolve(file)) : sourceFiles(root);
  let errors = 0;
  for (const file of files) {
    const rel = relative(root, file);
    if (rel.startsWith("..") || isAbsolute(rel) || !file.endsWith(".tsx") || /\.(test|cy)\.tsx$/.test(file)) continue;
    for (const diagnostic of checkSource(readFileSync(file, "utf8"), file)) {
      console.error(`${file}:${diagnostic.line}:${diagnostic.column}: ${diagnostic.message}`);
      errors++;
    }
  }
  if (errors) process.exitCode = 1;
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) main();
