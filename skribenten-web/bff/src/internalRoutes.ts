import bodyParser from "body-parser";
import cookieParser from "cookie-parser";
import { type Express } from "express";

import config from "./config.js";
import { resolveStackTrace } from "./sourceMapResolver.js";

export const internalRoutes = (server: Express) => {
  server.get("/bff/api/logout", (_request, response) => {
    response.redirect("/oauth2/logout");
  });

  const baseUrls = config.baseUrls;
  server.get("/bff/api/baseurls", (request, response) => {
    let psak = baseUrls.psak;
    let penny = baseUrls.penny;

    const requestHost = request.hostname;
    if (requestHost.endsWith("ansatt.dev.nav.no")) {
      psak = psak.replace("intern.dev.nav.no", "ansatt.dev.nav.no");
      penny = penny.replace("intern.dev.nav.no", "ansatt.dev.nav.no");
    }

    response.json({
      psak,
      penny,
    });
  });

  server.post("/bff/api/logg", bodyParser.json(), cookieParser(), (request, response) => {
    if (request.cookies["use-local-vite-server"] === "true") {
      response.status(200).end();
      return;
    }

    const body = request.body;

    console.error(
      JSON.stringify({
        level: body.level ?? "ERROR",
        statusCode: body.status,
        timestamp: body.jsonContent?.timestamp,
        message: `Feil fra frontend: ${body.message}: ${body.jsonContent?.url}`,
        user_agent: body.jsonContent?.userAgent,
        stack_trace: resolveStackTrace(body.stack),
        x_correlationId: body.requestId,
      }),
    );
    response.status(200).end();
  });
};
