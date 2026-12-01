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

async function openShell(t, { viteMode = false, policy, websiteId = "test-website" }) {
  process.env.INNBLIKK_HOST_URL = policy === "q2" ? devProxy : prodProxy;
  process.env.INNBLIKK_WEBSITE_ID = websiteId;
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

for (const policy of ["prod", "q2"]) {
  test(`Vite-modus i ${policy} tillater utviklingssporing uten å endre HTML-en`, async (t) => {
    const { html, csp } = await openShell(t, { viteMode: true, policy });
    assert.match(html, /\/@vite\/client/);
    assert.doesNotMatch(html, /innblikk-|test-website/);
    const nonce = html.match(/nonce="([^"]+)"/)[1];
    const directives = csp.split(";").map((directive) => directive.trim().split(/\s+/));
    for (const name of ["script-src", "script-src-elem"]) {
      const sources = directives.find(([directive]) => directive === name);
      assert.ok(sources.includes(devScript) && sources.includes("http://localhost:5173"));
      assert.ok(sources.includes(`'nonce-${nonce}'`));
    }
    const connect = directives.find(([directive]) => directive === "connect-src");
    assert.ok(connect.includes(devProxy) && connect.includes("ws://localhost:5173"));
    assert.ok(!connect.includes(prodProxy));
  });

  test(`vanlig frontend i ${policy} beholder miljøets konfigurasjon uten Vites CSP`, async (t) => {
    const websiteId = `${policy}-website`;
    const { html, csp } = await openShell(t, { policy, websiteId });
    assert.ok(html.includes(`content="${websiteId}" name="innblikk-website-id"`));
    assert.ok(html.includes(`content="${policy === "q2" ? devProxy : prodProxy}" name="innblikk-host-url"`));
    assert.ok(html.includes(`content="${policy}" name="innblikk-referrer-policy"`));
    assert.equal(csp, undefined);
  });
}

test("utelatt eller ukjent miljø åpner ikke for eksterne henvisningskilder", async (t) => {
  for (const policy of [undefined, "ukjent"]) {
    const normal = await openShell(t, { policy });
    assert.ok(normal.html.includes('content="" name="innblikk-referrer-policy"'));
  }
});
