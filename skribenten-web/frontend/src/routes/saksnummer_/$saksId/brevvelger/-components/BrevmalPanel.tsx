import { VStack } from "@navikt/ds-react";

export default function BrevmalPanel({ children }: { children: React.ReactNode }) {
  return (
    <VStack overflowY="auto" padding="space-16" width="385px">
      {children}
    </VStack>
  );
}
