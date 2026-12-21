import { BodyShort, Button, HStack, LocalAlert } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";

import { ApiProblem, workshopApi, workshopKeys } from "~/verksted/api";

export function TemplateStatistics({ brevkode }: { brevkode: string }) {
  const me = useQuery({ queryKey: workshopKeys.me, queryFn: workshopApi.me, retry: false });
  const statistics = useQuery({
    queryKey: workshopKeys.statistics(brevkode),
    queryFn: () => workshopApi.statistics(brevkode),
    retry: false,
    enabled: me.isSuccess,
  });

  if (
    !me.isSuccess ||
    statistics.isPending ||
    (statistics.error instanceof ApiProblem && [401, 403].includes(statistics.error.status ?? 0))
  ) {
    return null;
  }

  if (statistics.isSuccess) {
    return (
      <HStack justify="center">
        <BodyShort size="small">Antall registreringer i Skribenten: {statistics.data.antallRegistreringer}</BodyShort>
      </HStack>
    );
  }

  return (
    <HStack justify="center">
      <LocalAlert size="small" status="error">
        <LocalAlert.Header>
          <LocalAlert.Title>Statistikken for malen er midlertidig utilgjengelig</LocalAlert.Title>
        </LocalAlert.Header>
        <LocalAlert.Content>
          <Button onClick={() => void statistics.refetch()} size="small" variant="secondary">
            Prøv igjen
          </Button>
        </LocalAlert.Content>
      </LocalAlert>
    </HStack>
  );
}
