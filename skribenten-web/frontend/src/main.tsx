import "@navikt/ds-css";
import "./appStyles.css";

import { Theme } from "@navikt/ds-react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { createRouter, RouterProvider } from "@tanstack/react-router";
import { enablePatches } from "immer";
import React from "react";
import ReactDOM from "react-dom/client";

import { GlobalError } from "~/components/GlobalError";
import { initInnblikk, type RouteDurationEvent } from "~/utils/innblikk";
import { createInnblikkPathResolver } from "~/utils/innblikkPath";
import { type VisibleTimePage } from "~/utils/visibleTime";

import { routeTree } from "./routeTree.gen";

enablePatches();

// Disable staggered retries in tests to speed them up
const isBrowserAutomation = typeof navigator !== "undefined" && navigator.webdriver;
const queryClient = new QueryClient({
  defaultOptions: isBrowserAutomation
    ? {
        queries: { retry: false },
        mutations: { retry: false },
      }
    : undefined,
});

// Set up a Router instance
const router = createRouter({
  routeTree,
  /**
   * https://tanstack.com/router/v1/docs/framework/react/guide/not-found-errors#the-notfoundmode-option
   * For å fjerne deprecation, og opprettholde samme funksjonalitet som tidligere, settes denne til root.
   * Ideelt sett skal denne være 'fuzzy', så kan hver route håndtere NotFound selv.
   */
  notFoundMode: "root",
  defaultErrorComponent: ({ error }) => <GlobalError error={error} title="Teknisk feil" />,
  context: {
    queryClient,
  },
  defaultPreload: "intent",
  // Since we're using React Query, we don't want loader calls to ever be stale
  // This will ensure that the loader is always called when the route is preloaded or visited
  defaultPreloadStaleTime: 0,
});

const referrerPolicy = document.querySelector<HTMLMetaElement>('meta[name="innblikk-referrer-policy"]')?.content;
initInnblikk(createInnblikkPathResolver(router, queryClient, referrerPolicy), (onVisit) =>
  router.subscribe("onResolved", ({ toLocation }) => {
    let durationEvent: RouteDurationEvent | undefined;
    let visibleTimePage: VisibleTimePage | undefined;
    for (const match of router.state.matches) {
      if (match.status !== "success" || match._notFound) break;
      if (!durationEvent && match.staticData.durationEvent) {
        durationEvent = match.staticData.durationEvent;
      }
      if (match.staticData.visibleTimePage) visibleTimePage = match.staticData.visibleTimePage;
    }
    onVisit(toLocation.publicHref, durationEvent, visibleTimePage);
  }),
);

// Register things for typesafety
declare module "@tanstack/react-router" {
  interface Register {
    router: typeof router;
  }

  interface StaticDataRouteOption {
    durationEvent?: RouteDurationEvent;
    visibleTimePage?: VisibleTimePage;
  }
}

ReactDOM.createRoot(document.querySelector("#root") as HTMLElement).render(
  <React.StrictMode>
    <QueryClientProvider client={queryClient}>
      <Theme hasBackground={false}>
        <RouterProvider router={router} />
      </Theme>
    </QueryClientProvider>
  </React.StrictMode>,
);
