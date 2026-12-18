import { Button } from "@navikt/ds-react";
import { type NavigateOptions, type RegisteredRouter, useNavigate } from "@tanstack/react-router";
import { type ComponentProps } from "react";

import { type FileRoutesByTo } from "~/routeTree.gen";
import { trackClick } from "~/utils/clickTracking";

type LinkButtonProps<TTo extends keyof FileRoutesByTo> = Omit<
  ComponentProps<typeof Button>,
  "as" | "children" | "onClick"
> & {
  /** Fixed text without personal data, also used as the button label. */
  label: string;
  /** Fixed description of where the button appears. */
  trackingComponent: string;
  /** Use a registered route template, with dynamic values in params or search. */
  navigation: NavigateOptions<RegisteredRouter, string, TTo, string, ""> & { to: TTo };
};

export function LinkButton<TTo extends keyof FileRoutesByTo>({
  label,
  trackingComponent,
  navigation,
  ...buttonProps
}: LinkButtonProps<TTo>) {
  const navigate = useNavigate();

  return (
    <Button
      {...buttonProps}
      onClick={() => {
        trackClick({
          lenketekst: label,
          komponent: trackingComponent,
          destinasjon: navigation.to.replace(/\$([A-Za-z0-9_]+)/g, ":$1"),
        });
        void navigate<RegisteredRouter, TTo>(navigation);
      }}
    >
      {label}
    </Button>
  );
}
