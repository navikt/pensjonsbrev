import { type components } from "./api-types";

type Schemas = components["schemas"];
export type Language = Schemas["DraftLanguage"];
export const LANGUAGES: readonly Language[] = ["NB", "NN", "EN"];
export const LANGUAGE_LABELS: Record<Language, string> = { NB: "Bokmål", NN: "Nynorsk", EN: "Engelsk" };

type Defaulted =
  | "nullable"
  | "children"
  | "enumValues"
  | "ifFalse"
  | "formatter"
  | "fontType"
  | "replies"
  | "states"
  | "choices"
  | "warnings"
  | "fields"
  | "outline"
  | "scenarios"
  | "comments"
  | "attachments";

/** Bare serverens defaultfelt gjøres påkrevde; normaliseringen fyller dem inn rekursivt. */
export type Norm<T> = T extends readonly (infer U)[]
  ? Norm<U>[]
  : T extends object
    ? {
        [K in keyof T as K extends Defaulted ? never : K]: Norm<T[K]>;
      } & {
        [K in keyof T as K extends Defaulted ? K : never]-?: Norm<T[K]>;
      }
    : T;

export type Translations = Schemas["Draft"]["title"];
export type FieldKind = Schemas["FieldKind"];
export const FIELD_KINDS: readonly FieldKind[] = [
  "STRING",
  "NUMBER",
  "DOUBLE",
  "BOOLEAN",
  "DATE",
  "YEAR",
  "MONTH",
  "PERCENT",
  "ENUM",
  "OBJECT",
  "LIST",
];
export type Field = Norm<Schemas["DataField"]>;
export type Choice = Schemas["CaseworkerChoice"];
export type FontType = Schemas["FontType"];
export type Formatter = Schemas["Formatter"];
export type Operator = Schemas["Comparison"];
export type Literal = Schemas["Literal"];
export type Predicate = Schemas["Predicate"];
export type Inline = Norm<Schemas["Inline"]>;
export type Block = Norm<Schemas["Block"]>;
export type BlockType = Block["type"];
export type DraftType = Schemas["DocumentType"];
export type TargetModule = Schemas["TargetModule"];
export type DraftMetadata = Schemas["DraftMetadata"];
export type SourceReference = Schemas["SourceReference"];
export type Scenario = Norm<Schemas["TestScenario"]>;
export type CommentAnchor = Schemas["CommentAnchor"];
export type CommentReply = Schemas["CommentReply"];
export type CommentState = Schemas["CommentState"];
export type DraftComment = Norm<Schemas["DraftComment"]>;
export type Draft = Norm<Schemas["Draft"]>;
export type Attachment = Norm<Schemas["AttachmentCopy"]>;
export type DraftStatus = Schemas["DraftStatus"];
export type ArchiveReason = Schemas["ArchiveReason"];
export type Me = Schemas["DraftUser"];
export type Integrations = Schemas["Capabilities"];
export type TemplateSource = Schemas["TemplateSource"];
export type DraftSummary = Schemas["DraftSummary"];
export type DraftRecord = Omit<Schemas["DraftRecord"], "draft"> & { draft: Draft };
export type GenerateIssue = Schemas["ValidationIssue"];
export type GenerateResult = Schemas["GenerationResult"];
export type PreviewResult = Norm<Schemas["PreviewResult"]>;
export type AttachmentUsage = Schemas["AttachmentUse"];
export type PullRequestJob = Schemas["PrJob"];
export type ProblemBody = Partial<Schemas["Problem"]>;
