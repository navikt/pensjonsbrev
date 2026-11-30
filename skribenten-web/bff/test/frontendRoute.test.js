import assert from "node:assert/strict";
import { IncomingMessage, ServerResponse } from "node:http";
import { Socket } from "node:net";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

import express from "express";

import { setupStaticRoutes } from "../src/frontendRoute.ts";

const devScript = "https://cdn.nav.no/team-researchops/sporing/sporing-dev.js";
const devProxy = "https://reops-event-proxy.ekstern.dev.nav.no";
const prodProxy = "https://reops-event-proxy.nav.no";
process.env.UMAMI_HOST_URL = prodProxy;
process.env.UMAMI_WEBSITE_ID = "production-website";

async function openShell(t, viteWebsiteId, viteMode, policy) {
  if (viteWebsiteId === undefined) delete process.env.VITE_MODE_INNBLIKK_WEBSITE_ID;
  else process.env.VITE_MODE_INNBLIKK_WEBSITE_ID = viteWebsiteId;
  if (policy === undefined) delete process.env.INNBLIKK_REFERRER_POLICY;
  else process.env.INNBLIKK_REFERRER_POLICY = policy;
  const app = express();
  setupStaticRoutes(app, fileURLToPath(new URL("../../frontend", import.meta.url)));
  const request = new IncomingMessage(new Socket());
  request.method = "GET";
  request.url = "/personvern";
  if (viteMode) request.headers.cookie = "use-local-vite-server=true";
  const response = new ServerResponse(request);
  const html = await new Promise((resolve, reject) => {
    t.mock.method(response, "end", (body) => resolve(body.toString()));
    app(request, response, (error) => reject(error ?? new Error("No matching route")));
  });
  assert.equal(response.statusCode, 200);
  return { html, csp: response.getHeader("content-security-policy") };
}

for (const id of [undefined, ""]) {
  test(`Vite-modus uten sporing når sporingskoden er ${id === undefined ? "utelatt" : "tom"}`, async (t) => {
    const { html, csp } = await openShell(t, id, true, "prod");
    assert.match(html, /\/@vite\/client/);
    assert.doesNotMatch(html, /umami-website-id|umami-host-url|innblikk-referrer-policy|production-website/);
    assert.ok(!csp.includes(devScript) && !csp.includes(devProxy));
  });
}

test("Vite-modus bruker utviklingskoden og beholder Vites CSP", async (t) => {
  const { html, csp } = await openShell(t, "development-website", true, "q2");
  assert.ok(html.includes('name="umami-website-id" content="development-website"'));
  assert.ok(html.includes(`name="umami-host-url" content="${devProxy}"`));
  assert.ok(html.includes('name="innblikk-referrer-policy" content="q2"'));
  assert.ok(!html.includes("production-website"));
  const directives = csp.split(";").map((directive) => directive.trim().split(/\s+/));
  for (const name of ["script-src", "script-src-elem"]) {
    const sources = directives.find(([directive]) => directive === name);
    assert.ok(sources.includes(devScript) && sources.includes("http://localhost:5173"));
    assert.ok(sources.some((source) => source.startsWith("'nonce-")));
  }
  assert.ok(directives.find(([directive]) => directive === "connect-src").includes(devProxy));
});

test("vanlig frontend beholder produksjonskoden uten Vite-konfigurasjon", async (t) => {
  const { html, csp } = await openShell(t, undefined, false, "prod");
  assert.ok(html.includes('content="production-website" name="umami-website-id"'));
  assert.ok(html.includes(`content="${prodProxy}" name="umami-host-url"`));
  assert.ok(html.includes('content="prod" name="innblikk-referrer-policy"'));
  assert.equal(csp, undefined);
});

test("utelatt eller ukjent miljø åpner ikke for eksterne henvisningskilder", async (t) => {
  for (const policy of [undefined, "ukjent"]) {
    const normal = await openShell(t, undefined, false, policy);
    const vite = await openShell(t, "development-website", true, policy);
    assert.ok(normal.html.includes('content="" name="innblikk-referrer-policy"'));
    assert.ok(vite.html.includes('name="innblikk-referrer-policy" content=""'));
  }
});
