import axios, { type AxiosResponse, isAxiosError } from "axios";

import { type components } from "./api-types";
import { normalizeDraft } from "./normalize";
import {
  type ArchiveReason,
  type AttachmentUsage,
  type Draft,
  type DraftRecord,
  type DraftStatus,
  type DraftSummary,
  type GenerateResult,
  type Integrations,
  type Language,
  type Me,
  type PreviewResult,
  type ProblemBody,
  type PullRequestJob,
  type TemplateSource,
} from "./types";

type Schemas = components["schemas"];
export const WORKSHOP_API_BASE_PATH = "/api/v1";
export const workshopHttp = axios.create({
  baseURL: WORKSHOP_API_BASE_PATH,
  withCredentials: true,
  timeout: 45_000,
  headers: { "Content-Type": "application/json" },
});

export class ApiProblem extends Error {
  readonly status: number | undefined;
  readonly code: string | undefined;
  readonly detail: string | undefined;
  readonly errors: ProblemBody["errors"];
  readonly currentRevision: number | undefined;
  readonly unavailable: boolean;

  constructor(init: {
    message: string;
    status?: number;
    code?: string;
    detail?: string;
    errors?: ProblemBody["errors"];
    currentRevision?: number;
    unavailable?: boolean;
  }) {
    super(init.message);
    this.name = "ApiProblem";
    this.status = init.status;
    this.code = init.code;
    this.detail = init.detail;
    this.errors = init.errors;
    this.currentRevision = init.currentRevision;
    this.unavailable = init.unavailable ?? false;
  }

  get isConflict() {
    return this.status === 409;
  }
}

export function toApiProblem(error: unknown): ApiProblem {
  if (error instanceof ApiProblem) return error;
  if (isAxiosError(error)) {
    const response = error.response;
    if (!response) {
      return new ApiProblem({ message: "Får ikke kontakt med malverkstedet.", unavailable: true });
    }
    const contentType = String(response.headers["content-type"] ?? "");
    const body: unknown = response.data;
    if (!contentType.includes("json") && (typeof body !== "object" || body === null)) {
      return new ApiProblem({
        message: "Malverkstedet er ikke tilgjengelig.",
        status: response.status,
        unavailable: true,
      });
    }
    const problem = (typeof body === "object" && body !== null ? body : {}) as ProblemBody;
    return new ApiProblem({
      message: problem.detail ?? messageForStatus(response.status),
      status: response.status,
      code: problem.code,
      detail: problem.detail,
      errors: problem.errors,
      currentRevision: typeof problem.currentRevision === "number" ? problem.currentRevision : undefined,
      unavailable: [502, 503, 504].includes(response.status),
    });
  }
  return new ApiProblem({ message: error instanceof Error ? error.message : "Ukjent feil." });
}

function messageForStatus(status: number): string {
  switch (status) {
    case 400:
    case 422:
      return "Forespørselen er ugyldig.";
    case 401:
      return "Du er ikke innlogget.";
    case 403:
      return "Du har ikke tilgang til å gjøre endringer.";
    case 404:
      return "Fant ikke ressursen.";
    case 409:
      return "Utkastet er endret av noen andre.";
    case 413:
      return "Dokumentet er for stort.";
    case 429:
      return "For mange forespørsler. Prøv igjen senere.";
    default:
      return `Noe gikk galt (${status}).`;
  }
}

async function call<T>(request: Promise<AxiosResponse<T>>): Promise<T> {
  try {
    const response = await request;
    if (response.status !== 204 && !String(response.headers["content-type"] ?? "").includes("json")) {
      throw new ApiProblem({ message: "Malverkstedet er ikke tilgjengelig.", unavailable: true });
    }
    return response.data;
  } catch (error) {
    throw toApiProblem(error);
  }
}

const recordCall = async (request: Promise<AxiosResponse<Schemas["DraftRecord"]>>): Promise<DraftRecord> => {
  const record = await call(request);
  return { ...record, draft: normalizeDraft(record.draft) };
};
const draftPath = (id: string) => `/utkast/${encodeURIComponent(id)}`;

export const workshopKeys = {
  all: ["VERKSTED"] as const,
  me: ["VERKSTED", "ME"] as const,
  integrations: ["VERKSTED", "INTEGRASJONER"] as const,
  statistics: (brevkode: string) => ["VERKSTED", "STATISTIKK", brevkode] as const,
  catalog: ["VERKSTED", "KATALOG"] as const,
  drafts: ["VERKSTED", "UTKAST"] as const,
  draft: (id: string) => ["VERKSTED", "UTKAST", id] as const,
  pullRequest: (id: string) => ["VERKSTED", "UTKAST", id, "PR"] as const,
  usage: (id: string) => ["VERKSTED", "UTKAST", id, "BRUK"] as const,
};

const http = workshopHttp;
export const workshopApi = {
  me: () => call(http.get<Me>("/meg")),
  integrations: () => call(http.get<Integrations>("/integrasjoner")),
  statistics: (brevkode: string) =>
    call(http.get<Schemas["SkribentenStatisticsResponse"]>(`/statistikk/${encodeURIComponent(brevkode)}`)),
  catalog: () => call(http.get<TemplateSource[]>("/katalog")),
  catalogDraft: async (id: string): Promise<Draft> =>
    normalizeDraft(await call(http.get<Schemas["Draft"]>(`/katalog/${encodeURIComponent(id)}`))),
  drafts: () => call(http.get<DraftSummary[]>("/utkast")),
  draft: (id: string) => recordCall(http.get<Schemas["DraftRecord"]>(draftPath(id))),
  usage: (id: string) => call(http.get<AttachmentUsage[]>(`${draftPath(id)}/bruk`)),
  create: (body: Schemas["CreateDraftRequest"]) => recordCall(http.post<Schemas["DraftRecord"]>("/utkast", body)),
  save: (id: string, revision: number, draft: Draft) =>
    recordCall(
      http.put<Schemas["DraftRecord"]>(draftPath(id), { revision, draft } satisfies Schemas["UpdateDraftRequest"]),
    ),
  setStatus: (id: string, revision: number, status: DraftStatus) =>
    recordCall(
      http.post<Schemas["DraftRecord"]>(`${draftPath(id)}/status`, {
        revision,
        status,
      } satisfies Schemas["StatusRequest"]),
    ),
  approveBaseline: (id: string, revision: number) =>
    recordCall(
      http.post<Schemas["DraftRecord"]>(`${draftPath(id)}/grunnlinje`, {
        revision,
      } satisfies Schemas["RevisionRequest"]),
    ),
  archive: async (id: string, revision: number, reason: ArchiveReason) => {
    await call(http.post<void>(`${draftPath(id)}/arkiver`, { revision, reason } satisfies Schemas["ArchiveRequest"]));
  },
  generate: (draft: Draft) =>
    call(http.post<GenerateResult>("/generer", { draft } satisfies Schemas["GenerateRequest"])),
  preview: async (draft: Draft, language: Language, scenarioId?: string): Promise<PreviewResult> => {
    const result = await call(
      http.post<Schemas["PreviewResult"]>("/forhandsvisning", {
        draft,
        language,
        scenarioId,
      } satisfies Schemas["PreviewRequest"]),
    );
    return { ...result, warnings: result.warnings ?? [] };
  },
  aiNynorsk: (text: string, language: Language, instruction?: string) =>
    call(
      http.post<Schemas["AiResult"]>("/ki/nynorsk", {
        text,
        language,
        instruction,
      } satisfies Schemas["AiRequest"]),
    ),
  aiKlarsprak: (text: string, language: Language, instruction?: string) =>
    call(
      http.post<Schemas["AiResult"]>("/ki/klarsprak", {
        text,
        language,
        instruction,
      } satisfies Schemas["AiRequest"]),
    ),
  createPullRequest: (id: string, revision: number) =>
    call(http.post<PullRequestJob>(`${draftPath(id)}/pr`, { revision } satisfies Schemas["RevisionRequest"])),
  pullRequest: async (id: string): Promise<PullRequestJob | null> => {
    try {
      return await call(http.get<PullRequestJob>(`${draftPath(id)}/pr`));
    } catch (error) {
      if (error instanceof ApiProblem && error.status === 404 && error.code === "PR_NOT_FOUND" && !error.unavailable)
        return null;
      throw error;
    }
  },
};

export function isUnavailable(error: unknown): boolean {
  return error instanceof ApiProblem && error.unavailable;
}
