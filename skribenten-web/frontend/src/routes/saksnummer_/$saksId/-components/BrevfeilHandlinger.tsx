import { Button, HStack } from "@navikt/ds-react";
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
  if (brevInfo && !brevInfo.data) {
    if (brevInfo.isError) {
      return (
        <Button onClick={() => void brevInfo.refetch()} size="small" variant="secondary">
          Hent brevopplysninger på nytt
        </Button>
      );
    }
    return <span role="status">Henter brevopplysninger …</span>;
  }

  return <HStack gap="space-8">{children}</HStack>;
}
