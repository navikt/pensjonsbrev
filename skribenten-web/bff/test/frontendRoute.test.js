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

async function openShell(t, { viteMode = false, tracking, policy, websiteId = "test-website" }) {
  process.env.INNBLIKK_HOST_URL = policy === "q2" ? devProxy : prodProxy;
  process.env.INNBLIKK_WEBSITE_ID = websiteId;
  if (tracking === undefined) delete process.env.ENABLE_VITE_MODE_TRACKING;
  else process.env.ENABLE_VITE_MODE_TRACKING = tracking;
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

for (const [description, options] of [
  ["flagget mangler", {}],
  ["flagget er false", { tracking: "false" }],
  ["flagget har en ukjent verdi", { tracking: "yes" }],
  ["flagget er true, men sporingskoden mangler", { tracking: "true", websiteId: "" }],
]) {
  test(`Vite-modus uten sporing når ${description}`, async (t) => {
    const { html, csp } = await openShell(t, { viteMode: true, policy: "prod", ...options });
    assert.match(html, /\/@vite\/client/);
    assert.doesNotMatch(html, /innblikk-website-id|innblikk-host-url|innblikk-referrer-policy|test-website/);
    assert.ok(!csp.includes(devScript) && !csp.includes(devProxy));
  });
}

test("Vite-modus bruker samme sporingskode som vanlig frontend og beholder Vites CSP", async (t) => {
  const config = { tracking: "true", policy: "q2", websiteId: "development-website" };
  const normal = await openShell(t, config);
  const { html, csp } = await openShell(t, { ...config, viteMode: true });
  assert.ok(normal.html.includes('content="development-website" name="innblikk-website-id"'));
  assert.ok(html.includes('name="innblikk-website-id" content="development-website"'));
  assert.ok(html.includes(`name="innblikk-host-url" content="${devProxy}"`));
  assert.ok(html.includes('name="innblikk-referrer-policy" content="q2"'));
  const directives = csp.split(";").map((directive) => directive.trim().split(/\s+/));
  for (const name of ["script-src", "script-src-elem"]) {
    const sources = directives.find(([directive]) => directive === name);
    assert.ok(sources.includes(devScript) && sources.includes("http://localhost:5173"));
    assert.ok(sources.some((source) => source.startsWith("'nonce-")));
  }
  assert.ok(directives.find(([directive]) => directive === "connect-src").includes(devProxy));
});

test("vanlig frontend beholder produksjonskoden uten Vite-konfigurasjon", async (t) => {
  const { html, csp } = await openShell(t, { policy: "prod", websiteId: "production-website" });
  assert.ok(html.includes('content="production-website" name="innblikk-website-id"'));
  assert.ok(html.includes(`content="${prodProxy}" name="innblikk-host-url"`));
  assert.ok(html.includes('content="prod" name="innblikk-referrer-policy"'));
  assert.equal(csp, undefined);
});

test("utelatt eller ukjent miljø åpner ikke for eksterne henvisningskilder", async (t) => {
  for (const policy of [undefined, "ukjent"]) {
    const normal = await openShell(t, { policy });
    const vite = await openShell(t, { tracking: "true", viteMode: true, policy });
    assert.ok(normal.html.includes('content="" name="innblikk-referrer-policy"'));
    assert.ok(vite.html.includes('name="innblikk-referrer-policy" content=""'));
  }
});
