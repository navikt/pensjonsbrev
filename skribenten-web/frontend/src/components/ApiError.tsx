import { FilesIcon } from "@navikt/aksel-icons";
import { Alert, BodyShort, Box, CopyButton, Heading, HGrid, HStack, VStack } from "@navikt/ds-react";
import { AxiosError } from "axios";
import { useEffect } from "react";

import { type FailureType } from "~/types/apiTypes";
import { getClickTrackingAttributes } from "~/utils/clickTracking";
import { logError } from "~/utils/logger";

interface FunctionalErrorPayload {
  tittel?: string;
  melding?: string;
}

function isFunctionalError(error: AxiosError<unknown>): error is AxiosError<FunctionalErrorPayload> {
  const data = error.response?.data;
  return (
    error.response?.status === 422 &&
    data !== null &&
    typeof data === "object" &&
    ("tittel" in data || "melding" in data)
  );
}

export function ApiError({ error, title }: { error: unknown; title: string }) {
  useEffect(() => {
    if (error) {
      console.error(error);
      const originalStatus = error instanceof AxiosError ? error.status : undefined;
      logError(error, originalStatus).catch(() => console.error("Unable to log error message"));
    }
  }, [error]);

  if (error instanceof AxiosError) {
    if (isFunctionalError(error)) {
      const { tittel, melding } = error.response!.data;

      return (
        <HStack align="center" justify="center" marginBlock="space-12">
          <Alert
            css={{ width: "100%", maxWidth: "512px", overflowWrap: "anywhere" }}
            data-testid="functional-error-alert"
            size="medium"
            variant="error"
          >
            <Heading level="2" size="small">
              {tittel ?? title}
            </Heading>
            {melding && <Box marginBlock="space-4 space-0">{melding}</Box>}
          </Alert>
        </HStack>
      );
    }

    const correlationId = error.response?.headers["x-request-id"];
    return (
      <HStack align="center" justify="center" marginBlock="space-12">
        <HStack maxWidth="512px" width="100%">
          <Alert css={{ overflowWrap: "anywhere" }} data-testid="generic-error-alert" size="small" variant="error">
            <Heading level="2" size="small">
              {title}
            </Heading>
            {correlationId && (
              <VStack gap="space-4">
                <div>
                  <span>{mapErrorMessage(error.message)}</span>
                  <span>
                    Hvis det skjer igjen, trykk på knappen <i>Kopier ID</i> nedenfor og meld feil til oss i Porten.
                  </span>
                </div>
                <Box asChild background="default" borderColor="neutral" borderRadius="4" borderWidth="1">
                  <HGrid align="center" columns="auto max-content" paddingInline="space-8 space-0">
                    <BodyShort truncate>{correlationId}</BodyShort>
                    <Box asChild borderRadius="4">
                      <CopyButton
                        {...getClickTrackingAttributes({ lenketekst: "Kopier ID", komponent: "feilmelding" })}
                        copyText={correlationId}
                        data-color="accent"
                        icon={<FilesIcon />}
                        size="small"
                        text="Kopier ID"
                      />
                    </Box>
                  </HGrid>
                </Box>
              </VStack>
            )}
          </Alert>
        </HStack>
      </HStack>
    );
  }

  // If the error is not an axios error, then there is a programming error. Fallback to simple handling
  return (
    <HStack align="center" justify="center" marginBlock="space-12">
      <Alert variant="error">En feil har oppstått og blitt logget. Prøv igjen litt senere.</Alert>
    </HStack>
  );
}

function mapErrorMessage(errorMessage: string) {
  if (isOfFailureType(errorMessage)) {
    return mapFailureTypes(errorMessage);
  }

  return "";
}

const FAILURE_TYPES = [
  "EXSTREAM_BESTILLING_MANGLER_OBLIGATORISK_INPUT",
  "EXSTREAM_REDIGERING_GENERELL",
  "FERDIGSTILLING_TIMEOUT",
  "SAF_ERROR",
  "SKRIBENTEN_INTERNAL_ERROR",
  "ENHET_UNAUTHORIZED",
  "NAVANSATT_MANGLER_NAVN",
] as const satisfies ReadonlyArray<NonNullable<FailureType>>;

function isOfFailureType(error: string): error is NonNullable<FailureType> {
  return FAILURE_TYPES.some((type) => type === error);
}

function mapFailureTypes(failureType: FailureType) {
  switch (failureType) {
    case "EXSTREAM_BESTILLING_MANGLER_OBLIGATORISK_INPUT": {
      return "Mangler i data-grunnlaget til brukeren for å kunne bestille brevet.";
    }
    default: {
      return `Teknisk feil: ${failureType}`;
    }
  }
}
