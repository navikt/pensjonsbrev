import { ArrowRedoIcon, ArrowUndoIcon } from "@navikt/aksel-icons";
import { Button, HStack, Tooltip } from "@navikt/ds-react";
import type React from "react";

import { getClickTrackingAttributes } from "~/utils/clickTracking";

import { tooltipText } from "../utils";

type EditorUndoRedoProps = {
  undo: () => void;
  redo: () => void;
  canUndo: boolean;
  canRedo: boolean;
};

export const EditorUndoRedo: React.FC<EditorUndoRedoProps> = ({ undo, redo, canUndo, canRedo }) => (
  <>
    <HStack gap="space-8">
      <Tooltip content={tooltipText.undo}>
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Angre", komponent: "redigeringsverktøy" })}
          aria-label="Angre (Undo)"
          data-color="neutral"
          data-testid="undo-button"
          disabled={!canUndo}
          icon={<ArrowUndoIcon fontSize="1.5rem" title="Angre (Undo)" />}
          onClick={undo}
          size="small"
          type="button"
          variant="tertiary"
        />
      </Tooltip>
    </HStack>
    <HStack gap="space-8">
      <Tooltip content={tooltipText.redo}>
        <Button
          {...getClickTrackingAttributes({ lenketekst: "Gjør om", komponent: "redigeringsverktøy" })}
          aria-label="Gjør om (Redo)"
          data-color="neutral"
          data-testid="redo-button"
          disabled={!canRedo}
          icon={<ArrowRedoIcon fontSize="1.5rem" title="Gjør om (Redo)" />}
          onClick={redo}
          size="small"
          type="button"
          variant="tertiary"
        />
      </Tooltip>
    </HStack>
  </>
);
