import fs from "node:fs";
import path from "node:path";

import { addServeSpaHandler, addViteModeHtmlToResponse, ViteModeCspPolicy } from "@navikt/vite-mode";
import express, { type Express } from "express";

function injectInnblikkConfig(html: string, referrerPolicy: string): string {
  return html
    .replace("{{INNBLIKK_HOST_URL}}", process.env.INNBLIKK_HOST_URL ?? "")
    .replace("{{INNBLIKK_WEBSITE_ID}}", process.env.INNBLIKK_WEBSITE_ID ?? "")
    .replace("{{INNBLIKK_REFERRER_POLICY}}", referrerPolicy);
}

function setupViteMode(server: Express) {
  addViteModeHtmlToResponse(server, {});
  server.get("*splat", (_req, res, next) => {
    if (!res.viteModeHtml) {
      return next();
    }

    // /vite-on brukes bare lokalt og i Q2, så Vite-modus trenger bare CSP-regler for utviklingssporing.
    const policy = new ViteModeCspPolicy(String(res.getHeader("content-security-policy") ?? ""));
    const tracker = new Set(["https://cdn.nav.no/team-researchops/sporing/sporing-dev.js"]);
    policy.addToDirective("script-src", tracker);
    policy.addToDirective("script-src-elem", tracker);
    policy.addToDirective("connect-src", new Set(["https://reops-event-proxy.ekstern.dev.nav.no"]));
    res.setHeader("content-security-policy", policy.asString());
    res.send(res.viteModeHtml);
  });
}

export function setupStaticRoutes(server: Express, publicDir = "./public") {
  server.use(express.static(publicDir, { index: false }));
  setupViteMode(server);
  const policy = process.env.INNBLIKK_REFERRER_POLICY;
  const referrerPolicy = policy === "prod" || policy === "q2" ? policy : "";

  // When deployed, the built frontend is copied into the public directory. If running BFF locally the directory will not exist.
  const spaFilePath = path.resolve(publicDir, "index.html");
  try {
    const injected = injectInnblikkConfig(fs.readFileSync(spaFilePath, "utf-8"), referrerPolicy);

    server.get("*splat", (_req, res) => {
      res.type("html").send(injected);
    });
  } catch {
    addServeSpaHandler(server, spaFilePath);
  }
}
