import { TableIcon } from "@navikt/aksel-icons";
import { Button, HStack, Tooltip } from "@navikt/ds-react";
import { useRef, useState } from "react";

import Actions from "~/Brevredigering/LetterEditor/actions";
import InsertTableDialog from "~/Brevredigering/LetterEditor/components/InsertTableDialog";
import { useEditor } from "~/Brevredigering/LetterEditor/LetterEditor";
import { applyAction } from "~/Brevredigering/LetterEditor/lib/actions";
import { type Focus } from "~/Brevredigering/LetterEditor/model/state";
import { tooltipText } from "~/Brevredigering/LetterEditor/utils";
import { getClickTrackingAttributes } from "~/utils/clickTracking";

const EditorTableTools = () => {
  const { editorState, freeze, setEditorState, focusEditor } = useEditor();
  const [isInsertTableDialogOpen, setIsInsertTableDialogOpen] = useState(false);
  const focusEditorOnCloseRef = useRef(false);
  const [focusAtOpen, setFocusAtOpen] = useState<Focus | null>(null);

  return (
    <>
      <HStack gap="space-8">
        <Tooltip content={tooltipText.table}>
          <Button
            {...getClickTrackingAttributes({ lenketekst: "Sett inn tabell", komponent: "redigeringsverktøy" })}
            aria-label={tooltipText.table}
            data-color="neutral"
            data-testid="toolbar-table-button"
            disabled={freeze || editorState.focus.blockIndex < 0}
            icon={<TableIcon fontSize="1.5rem" title="Sett inn tabell" />}
            onClick={() => {
              setFocusAtOpen(editorState.focus);
              setIsInsertTableDialogOpen(true);
            }}
            size="small"
            type="button"
            variant="tertiary"
          />
        </Tooltip>
      </HStack>
      <InsertTableDialog
        onCancel={() => {
          setIsInsertTableDialogOpen(false);
          // The dialog returns focus to the toolbar button as it closes, so focus the letter after that.
          if (focusEditorOnCloseRef.current) {
            focusEditorOnCloseRef.current = false;
            focusEditor?.();
          }
        }}
        onInsert={(columnCount, rowCount) => {
          const focus = focusAtOpen ?? editorState.focus;
          applyAction(Actions.insertTable, setEditorState, focus, rowCount, columnCount);
          focusEditorOnCloseRef.current = true;
          setIsInsertTableDialogOpen(false);
        }}
        open={isInsertTableDialogOpen}
      />
    </>
  );
};

export default EditorTableTools;
