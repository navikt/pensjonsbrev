import { useLocation } from "@tanstack/react-router";
import { useEffect } from "react";

import { setVisibleTimeReady } from "~/utils/innblikk";

export function useVisibleTimeReady(ready: boolean | undefined) {
  const pathname = useLocation({ select: (location) => location.pathname });
  useEffect(() => {
    if (ready !== undefined) setVisibleTimeReady(pathname, ready);
  }, [pathname, ready]);
}
