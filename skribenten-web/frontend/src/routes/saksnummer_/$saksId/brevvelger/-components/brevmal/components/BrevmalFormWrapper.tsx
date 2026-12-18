import { Alert, Heading, Link, VStack } from "@navikt/ds-react";
import { type AxiosError } from "axios";
import type React from "react";

import { ApiError } from "~/components/ApiError";
import { trackClick } from "~/utils/clickTracking";

const BrevmalFormWrapper = (props: {
  onSubmit: (e: React.FormEvent<HTMLFormElement>) => void;
  formRef: React.RefObject<HTMLFormElement | null>;
  children: React.ReactNode;
}) => {
  const { onSubmit, formRef, children } = props;
  return (
    <VStack asChild flexGrow="1" gap="space-24">
      <form onSubmit={onSubmit} ref={formRef}>
        {children}
      </form>
    </VStack>
  );
};

export default BrevmalFormWrapper;

export const OrderLetterResult = (props: {
  error: Error | AxiosError<Error, unknown> | null;
  data: string | undefined;
}) => {
  return (
    <>
      {props.error && <ApiError error={props.error} title="Bestilling feilet" />}
      {props.data && (
        <Alert data-testid="order-letter-success-message" size="small" variant="success">
          <Heading level="3" size="xsmall">
            Brev bestilt
          </Heading>
          <span>
            Åpnet ikke brevet seg?{" "}
            <Link
              href={props.data}
              onClick={() => trackClick({ lenketekst: "Klikk her for å prøve igjen", komponent: "bestill brev" })}
            >
              Klikk her for å prøve igjen
            </Link>
          </span>
        </Alert>
      )}
    </>
  );
};
