import { type BrowserContext } from "@playwright/test";

export const WEBSITE_ID = "85abe8ab-e9d6-4179-b727-9c856715343f";
export const SCRIPT_URL = /^https:\/\/cdn\.nav\.no\/team-researchops\/sporing\/sporing(?:-dev)?\.js$/;

export type AnalyticsEvent = {
  type: string;
  payload: {
    id?: string;
    website: string;
    url: string;
    referrer: string;
    name?: string;
    data?: Record<string, unknown>;
  };
};

export async function interceptAnalytics(context: BrowserContext, baseURL: string, origin = baseURL, policy = "q2") {
  const events: AnalyticsEvent[] = [];
  // Pinned copy of sporing.js: both variants use the same hook and payload.
  await context.route(SCRIPT_URL, (route) =>
    route.fulfill({ path: "test/e2e/fixtures/sporing.js.txt", contentType: "application/javascript" }),
  );
  await context.route("**/api/send", (route) => {
    if (route.request().method() !== "OPTIONS") {
      events.push(route.request().postDataJSON() as AnalyticsEvent);
    }
    return route.fulfill({
      headers: { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*" },
      json: { cache: "test-cache" },
    });
  });
  await context.route(`${origin}/**`, async (route) => {
    const url = new URL(route.request().url());
    const response = await route.fetch({ url: `${baseURL}${url.pathname}${url.search}` });
    if (route.request().isNavigationRequest()) {
      const html = (await response.text())
        .replace("{{INNBLIKK_WEBSITE_ID}}", WEBSITE_ID)
        .replace("{{INNBLIKK_HOST_URL}}", "https://reops-event-proxy.ekstern.dev.nav.no")
        .replace(
          /content="[^"]*" name="innblikk-referrer-policy"/,
          `content="${policy}" name="innblikk-referrer-policy"`,
        );
      return route.fulfill({ response, body: html });
    }
    return route.fulfill({ response });
  });
  return events;
}
