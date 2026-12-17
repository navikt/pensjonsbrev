import { HStack } from "@navikt/ds-react";
import { type UseQueryResult } from "@tanstack/react-query";
import { type ReactNode } from "react";

import { type BrevInfo } from "~/types/brev";

export function BrevfeilHandlinger({
  brevInfo,
  children,
}: {
  brevInfo?: UseQueryResult<BrevInfo>;
  children: ReactNode;
}) {
  if (brevInfo?.isPending) {
    return <span role="status">Henter brevopplysninger …</span>;
  }

  return <HStack gap="space-8">{children}</HStack>;
}
