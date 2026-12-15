import { BodyShort, Button, Tooltip } from "@navikt/ds-react";
import { type ReactNode } from "react";

import { useEditor } from "~/Brevredigering/LetterEditor/LetterEditor";
import { FontType } from "~/types/brevbakerTypes";
import { getClickTrackingAttributes } from "~/utils/clickTracking";

import Actions from "../actions";
import { type FormattingState, formattingStateOf } from "../actions/switchFontType";
import { applyAction } from "../lib/actions";
import { tooltipText } from "../utils";

const EditorFonts = () => {
  const { editorState, freeze, setEditorState } = useEditor();
  // The letter title can't be formatted, but a selection from it into the body formats the body text.
  const { focus, selection } = editorState;
  const onlyInTitle = selection ? selection.start.blockIndex < 0 && selection.end.blockIndex < 0 : focus.blockIndex < 0;

  return (
    <>
      <FontButton
        data-testid="fonttype-bold-button"
        disabled={freeze || onlyInTitle}
        label="Fet"
        onClick={() => {
          applyAction(Actions.switchFontType, setEditorState, FontType.BOLD);
        }}
        state={formattingStateOf(editorState, FontType.BOLD)}
        text={<BodyShort weight="semibold">F</BodyShort>}
        tooltip={tooltipText.bold}
      />
      <FontButton
        data-testid="fonttype-italic-button"
        disabled={freeze || onlyInTitle}
        label="Kursiv"
        onClick={() => {
          applyAction(Actions.switchFontType, setEditorState, FontType.ITALIC);
        }}
        state={formattingStateOf(editorState, FontType.ITALIC)}
        text={
          <BodyShort css={{ fontStyle: "italic" }} weight="semibold">
            K
          </BodyShort>
        }
        tooltip={tooltipText.italic}
      />
    </>
  );
};

export default EditorFonts;

const FontButton = (props: {
  state: FormattingState;
  onClick: () => void;
  text: ReactNode;
  disabled?: boolean;
  "data-testid": string;
  tooltip: string;
  label: string;
}) => {
  return (
    <Tooltip content={props.tooltip}>
      <Button
        {...getClickTrackingAttributes({ lenketekst: props.label, komponent: "redigeringsverktøy" })}
        aria-pressed={props.state === "mixed" ? "mixed" : props.state === "on"}
        color="text-neutral"
        data-testid={props["data-testid"]}
        disabled={props.disabled}
        onClick={props.onClick}
        size="small"
        type="button"
        variant={props.state === "on" ? "primary-neutral" : "tertiary-neutral"}
      >
        {props.text}
      </Button>
    </Tooltip>
  );
};
