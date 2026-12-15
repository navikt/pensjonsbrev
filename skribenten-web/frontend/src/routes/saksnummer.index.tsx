import { Box, Button, TextField, VStack } from "@navikt/ds-react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { createFileRoute, useNavigate } from "@tanstack/react-router";
import { type AxiosError } from "axios";
import { useForm } from "react-hook-form";

import { getSakContext } from "~/api/skribenten-api-endpoints";
import { ApiError } from "~/components/ApiError";
import { type SakContextDto } from "~/types/apiTypes";
import { getClickTrackingAttributes } from "~/utils/clickTracking";

type RootSearch = { enhetsId: string | undefined };

export const Route = createFileRoute("/saksnummer/")({
  validateSearch: (search: Record<string, unknown>): RootSearch => ({ enhetsId: search.enhetsId as string }),
  component: SaksnummerPage,
});

function SaksnummerPage() {
  const queryClient = useQueryClient();
  const navigate = useNavigate({ from: Route.fullPath });
  const { handleSubmit, register } = useForm({
    defaultValues: {
      saksnummer: "",
    },
  });
  const search = Route.useSearch();

  const hentSakContextMutation = useMutation<SakContextDto, AxiosError<unknown>, { saksnummer: string }>({
    mutationFn: ({ saksnummer }) => getSakContext(saksnummer, undefined).queryFn(),
    onSuccess: (sakContext, { saksnummer }) => {
      queryClient.setQueryData(getSakContext(saksnummer, undefined).queryKey, sakContext);
      return navigate({
        to: "/saksnummer/$saksId/brevvelger",
        params: { saksId: sakContext.sak.saksId.toString() },
        search: { ...search, vedtaksId: undefined },
      });
    },
  });

  return (
    /**
     * Saksnummer har ingen children som den skal dele styles med, men er likevel brukt som en
     * parent node i route-strukturen, derfor styler vi komponenten selv her, og ikke i parent. Merk
     * at saksnummer/$saksId, også har håndtering for styles og sine children.
     */
    <Box asChild background="default" minHeight="calc(100vh - var(--header-height))" padding="space-24">
      <form onSubmit={handleSubmit((values) => hentSakContextMutation.mutate(values))}>
        <VStack align="center" gap="space-24" padding="space-12">
          <TextField
            css={{ display: "flex", flexDirection: "column", alignItems: "center", width: "290px" }}
            {...register("saksnummer")}
            autoComplete="off"
            label="Skriv inn saksnummer"
          />
          {hentSakContextMutation.error && (
            <ApiError
              error={hentSakContextMutation.error}
              title={hentSakContextMutation.error?.response?.data?.toString() || "Finner ikke saksnummer"}
            />
          )}
          <Button
            {...getClickTrackingAttributes({
              lenketekst: "Åpne brevvelger",
              komponent: "saksnummer",
              destinasjon: "/saksnummer/:saksId/brevvelger",
            })}
            loading={hentSakContextMutation.isPending}
            type="submit"
          >
            Åpne brevvelger
          </Button>
        </VStack>
      </form>
    </Box>
  );
}
