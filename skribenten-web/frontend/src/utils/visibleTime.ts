import { type InnblikkVisit } from "./innblikk";

export type VisibleTimePage = "brevvelger" | "brevbehandler" | "editor" | "attestering";

type Visit = {
  path: string;
  page: VisibleTimePage;
  context?: InnblikkVisit;
  ready: boolean;
  startedAt?: number;
  elapsed: number;
  reported: number;
};

export function createVisibleTimeTracker(
  normalize: (visit: InnblikkVisit) => Promise<InnblikkVisit>,
  send: (context: InnblikkVisit, page: VisibleTimePage, duration: number) => void,
  now: () => number = () => performance.now(),
) {
  let visit: Visit | undefined;
  let readyPath: string | undefined;
  let pageHidden = false;

  function start() {
    if (visit?.ready && visit.startedAt === undefined && !pageHidden && document.visibilityState === "visible") {
      visit.startedAt = now();
    }
  }

  function flush() {
    if (!visit || visit.startedAt === undefined) return;
    visit.elapsed += Math.max(0, now() - visit.startedAt);
    visit.startedAt = undefined;
    const total = Math.round(visit.elapsed);
    const delta = total - visit.reported;
    visit.reported = total;
    if (delta > 0 && visit.context) send(visit.context, visit.page, delta);
  }

  return {
    visit(path: string, page: VisibleTimePage | undefined, context: InnblikkVisit) {
      if (visit?.path === path) return;
      flush();
      const ready = readyPath === path;
      readyPath = ready ? path : undefined;
      visit = page
        ? { path, page, ready: page === "brevvelger" || page === "brevbehandler" || ready, elapsed: 0, reported: 0 }
        : undefined;
      if (!visit) return;
      const current = visit;
      void normalize(context)
        .then((normalized) => {
          current.context = normalized;
        })
        .catch(() => {});
      start();
    },
    ready(path: string, ready: boolean) {
      if (ready) readyPath = path;
      else if (readyPath === path) readyPath = undefined;
      if (!visit || visit.path !== path || visit.ready === ready) return;
      if (!ready) flush();
      visit.ready = ready;
      start();
    },
    visibilityChanged() {
      if (document.visibilityState === "hidden") flush();
      else start();
    },
    pagehide() {
      pageHidden = true;
      flush();
    },
    pageshow() {
      pageHidden = false;
      start();
    },
  };
}
