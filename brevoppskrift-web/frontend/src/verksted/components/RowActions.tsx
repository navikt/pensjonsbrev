import { ArrowDownIcon, ArrowUpIcon, FilesIcon, TrashIcon } from "@navikt/aksel-icons";
import { Button, HStack } from "@navikt/ds-react";
import { type ReactNode } from "react";

import { useEditorAccess } from "./EditorContext";

export function RowActions({
  what,
  index,
  count,
  onMove,
  onDuplicate,
  onDelete,
  extra,
  canDelete = true,
  canMove = true,
}: {
  what: string;
  index: number;
  count: number;
  onMove: (delta: -1 | 1) => void;
  onDuplicate?: () => void;
  onDelete: () => void;
  extra?: ReactNode;
  canDelete?: boolean;
  canMove?: boolean;
}) {
  const { canEditStructure: canEdit } = useEditorAccess();
  if (!canEdit) {
    return null;
  }
  return (
    <HStack gap="space-4" wrap>
      <Button
        disabled={!canMove || index === 0}
        icon={<ArrowUpIcon aria-hidden />}
        onClick={() => onMove(-1)}
        size="xsmall"
        title={`Flytt ${what} opp`}
        variant="tertiary"
      />
      <Button
        disabled={!canMove || index >= count - 1}
        icon={<ArrowDownIcon aria-hidden />}
        onClick={() => onMove(1)}
        size="xsmall"
        title={`Flytt ${what} ned`}
        variant="tertiary"
      />
      {onDuplicate ? (
        <Button
          icon={<FilesIcon aria-hidden />}
          onClick={onDuplicate}
          size="xsmall"
          title={`Kopier ${what}`}
          variant="tertiary"
        />
      ) : null}
      {extra}
      {canDelete ? (
        <Button
          data-color="danger"
          icon={<TrashIcon aria-hidden />}
          onClick={onDelete}
          size="xsmall"
          title={`Slett ${what}`}
          variant="tertiary"
        />
      ) : null}
    </HStack>
  );
}
