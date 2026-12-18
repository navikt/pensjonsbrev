import { ArrowCirclepathReverseIcon, ExclamationmarkTriangleFillIcon } from "@navikt/aksel-icons";
import { BodyShort, Box, Button, HStack, Select, Tooltip } from "@navikt/ds-react";
import { format, isToday } from "date-fns";

import Actions from "~/Brevredigering/LetterEditor/actions";
import { useEditor } from "~/Brevredigering/LetterEditor/LetterEditor";
import { isTextContent } from "~/Brevredigering/LetterEditor/model/utils";
import { useRedigeringsflate } from "~/Brevredigering/LetterEditor/RedigeringsflateContext";
import { VerticalDivider } from "~/components/Divider";
import EditorTableTools from "~/components/EditorTableTools";
import { ListType } from "~/types/brevbakerTypes";
import { getClickTrackingAttributes } from "~/utils/clickTracking";
import { formatTime } from "~/utils/dateUtils";

import { applyAction } from "../lib/actions";
import { getCursorOffset } from "../services/caretUtils";
import { type Typography, TypographyToText, tooltipText } from "../utils";
import EditorFonts from "./EditorFonts";
import EditorListButton from "./EditorListButton";
import { EditorUndoRedo } from "./EditorUndoRedo";

const SelectTypography = () => {
  const { editorState, freeze, setEditorState } = useEditor();
  const changeableContent = isTextContent(
    editorState.redigertBrev.blocks[editorState.focus.blockIndex]?.content?.[editorState.focus.contentIndex],
  );

  return (
    <Select
      data-testid="typography-select"
      disabled={freeze || editorState.focus.blockIndex < 0}
      hideLabel
      label="Tekst stil"
      onChange={(e) => {
        applyAction(Actions.switchTypography, setEditorState, e.target.value as Typography);
        //setter fokuset tilbake til editor etter valgt tekststil
        applyAction(Actions.cursorPosition, setEditorState, getCursorOffset());
      }}
      readOnly={!changeableContent}
      size="small"
      value={editorState.redigertBrev.blocks[editorState.focus.blockIndex]?.type}
    >
      {Object.entries(TypographyToText).map(([key, value]) => (
        <option key={key} value={key}>
          {value}
        </option>
      ))}
    </Select>
  );
};

type EditorMenuProps = {
  undo: () => void;
  redo: () => void;
  canUndo: boolean;
  canRedo: boolean;
  setVilTilbakestilleMal?: (state: boolean) => void;
};

export const EditorMenu = ({ undo, redo, canUndo, canRedo, setVilTilbakestilleMal }: EditorMenuProps) => {
  const redigeringsflate = useRedigeringsflate();
  return (
    <Box
      asChild
      background="default"
      borderColor="neutral-subtle"
      borderWidth="0 0 1 0"
      flexShrink="0"
      minHeight="48px"
      width="100%"
    >
      <HStack align="center" gap="space-4" justify="space-between" paddingInline="space-8">
        <HStack align="center" gap="space-8" margin-block="2">
          <EditorUndoRedo canRedo={canRedo} canUndo={canUndo} redo={redo} undo={undo} />
          <VerticalDivider />
          <EditorFonts />
          <VerticalDivider />
          <EditorListButton listType={ListType.PUNKTLISTE} />
          <EditorListButton listType={ListType.NUMMERERT_LISTE} />
          <VerticalDivider />
          <EditorTableTools />
          <VerticalDivider />
          <SelectTypography />
        </HStack>

        <HStack align="center" gap="space-16">
          <LagringStatus />
          {setVilTilbakestilleMal && redigeringsflate === "saksbehandler-redigering" && (
            <Tooltip content={tooltipText.tilbakestill}>
              <Button
                {...getClickTrackingAttributes({ lenketekst: "Tilbakestill mal", komponent: "redigeringsverktøy" })}
                aria-label="Tilbakestill mal"
                data-color="danger"
                data-testid="tilbakestill-mal-button"
                icon={<ArrowCirclepathReverseIcon fontSize="1.5rem" title="Tilbakestill mal" />}
                onClick={() => setVilTilbakestilleMal(true)}
                size="small"
                type="button"
                variant="primary"
              />
            </Tooltip>
          )}
        </HStack>
      </HStack>
    </Box>
  );
};

const LagringStatus = () => {
  const { error, editorState, freeze } = useEditor();
  if (freeze || editorState.saveStatus === "SAVE_PENDING") {
    return (
      <HStack gap="space-4">
        <BodyShort size="small">Lagrer...</BodyShort>
      </HStack>
    );
  } else if (error) {
    const tekst = isToday(editorState.info.sistredigert)
      ? `Klarte ikke lagre. Sist lagret ${formatTime(editorState.info.sistredigert)}`
      : `Klarte ikke lagre. Sist lagret ${format(editorState.info.sistredigert, "dd.MM.yyyy HH:mm")}`;

    return (
      <HStack gap="space-4">
        <ExclamationmarkTriangleFillIcon color="#FF9100" fontSize="1.5rem" title="error-ikon" />
        {tekst}
      </HStack>
    );
  } else if (editorState.saveStatus === "SAVED") {
    return (
      <HStack gap="space-4">
        <BodyShort size="small">Lagret</BodyShort>
      </HStack>
    );
  }
};
