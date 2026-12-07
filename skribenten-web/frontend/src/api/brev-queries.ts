import { type QueryClient, useQuery } from "@tanstack/react-query";
import axios, { type AxiosResponse } from "axios";

import { SKRIBENTEN_API_BASE_PATH } from "~/api/skribenten-api-endpoints";
import { type UnifiedLetterDiff } from "~/Brevredigering/LetterEditor/diff/diffModel";
import { type LetterMetadata } from "~/types/apiTypes";
import {
  type BrevInfo,
  type BrevResponse,
  type OppdaterBrevRequest,
  type OpprettBrevRequest,
  type ReservasjonResponse,
} from "~/types/brev";
import { type EditedLetter, type LetterModelSpecification } from "~/types/brevbakerTypes";
import { type P1Redigerbar } from "~/types/p1";

export const brevmetadataKeys = {
  all: ["BREVMETADATA"] as const,
};

export const getBrevmetadata = {
  queryKey: brevmetadataKeys.all,
  queryFn: async () => (await axios.get<LetterMetadata[]>(`${SKRIBENTEN_API_BASE_PATH}/brevmal`)).data,
};

export function finnBrevmal(queryClient: QueryClient, templateId: string) {
  return queryClient.query({
    ...getBrevmetadata,
    staleTime: "static",
    select: (katalog) => katalog.find(({ id }) => id === templateId),
  });
}

export const brevmalKeys = {
  all: ["BREVMAL"] as const,
  brevkode: (brevkode: string) => [...brevmalKeys.all, brevkode] as const,
  modelSpecification: (brevkode: string) => [...brevmalKeys.brevkode(brevkode), "MODEL_SPECIFICATION"],
};

export const getModelSpecification = {
  queryKey: brevmalKeys.modelSpecification,
  queryFn: async (brevkode: string) =>
    (await axios.get<LetterModelSpecification>(`${SKRIBENTEN_API_BASE_PATH}/brevmal/${brevkode}/modelSpecification`))
      .data,
};

export const brevKeys = {
  all: ["BREV"] as const,
  id: (brevId: number) => [...brevKeys.all, brevId] as const,
  reservasjon: (brevId: number) => [...brevKeys.id(brevId), "RESERVASJON"] as const,
};

export const getBrev = {
  queryKey: brevKeys.id,
  queryFn: async (saksId: string, brevId: number, reserver: boolean = true) =>
    (await axios.get<BrevResponse>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}?reserver=${reserver}`))
      .data,
};

export const attesteringBrevKeys = {
  all: ["BREV", "ATTESTERING"] as const,
  id: (brevId: number) => [...attesteringBrevKeys.all, brevId] as const,
  reservasjon: (brevId: number) => [...attesteringBrevKeys.id(brevId), "RESERVASJON"] as const,
};

export const getBrevAttestering = (saksId: string, brevId: number, reserver: boolean = true) => ({
  queryKey: attesteringBrevKeys.id(brevId),
  queryFn: async () =>
    (
      await axios.get<BrevResponse>(
        `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/attestering?reserver=${reserver}`,
      )
    ).data,
});

export const brevInfoKeys = {
  all: ["BREV_META"] as const,
  id: (brevId: number) => [...brevInfoKeys.all, brevId] as const,
};

export const getBrevInfo = (brevId: number) => ({
  queryKey: brevInfoKeys.id(brevId),
  queryFn: async () => (await axios.get<BrevInfo>(`${SKRIBENTEN_API_BASE_PATH}/brev/${brevId}/info`)).data,
});

export async function createBrev(saksId: string, request: OpprettBrevRequest) {
  return (await axios.post<BrevResponse>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev`, request)).data;
}

export async function oppdaterBrev(args: {
  saksId: number;
  brevId: number;
  request: OppdaterBrevRequest;
  /**
   * Required on purpose: releasing the caseworker's reservation lock must always be a deliberate
   * choice. Autosaving must pass `false`; only a final "done editing" submit passes `true`.
   */
  frigiReservasjon: boolean;
}) {
  return (
    await axios.put<BrevResponse>(
      `${SKRIBENTEN_API_BASE_PATH}/sak/${args.saksId}/brev/${args.brevId}?frigiReservasjon=${args.frigiReservasjon}`,
      {
        saksbehandlerValg: args.request.saksbehandlerValg,
        redigertBrev: args.request.redigertBrev,
      },
    )
  ).data;
}

export async function oppdaterBrevtekst(args: {
  brevId: number;
  redigertBrev: EditedLetter;
  /** Required on purpose — see `oppdaterBrev`. */
  frigiReservasjon: boolean;
}) {
  return (
    await axios.put<BrevResponse>(
      `${SKRIBENTEN_API_BASE_PATH}/brev/${args.brevId}/redigertBrev?frigiReservasjon=${args.frigiReservasjon}`,
      args.redigertBrev,
    )
  ).data;
}

export async function lagreAttestertBrevtekst(args: {
  saksId: string;
  brevId: number;
  redigertBrev: EditedLetter;
  /** Required on purpose — see `oppdaterBrev`. */
  frigiReservasjon: boolean;
}) {
  return (
    await axios.put<BrevResponse>(
      `${SKRIBENTEN_API_BASE_PATH}/sak/${args.saksId}/brev/${args.brevId}/attestering/redigertBrev?frigiReservasjon=${args.frigiReservasjon}`,
      args.redigertBrev,
    )
  ).data;
}

export async function tilbakestillBrev(brevId: number) {
  return (await axios.post<BrevResponse>(`${SKRIBENTEN_API_BASE_PATH}/brev/${brevId}/tilbakestill`)).data;
}

export const brevDiffKeys = {
  id: (brevId: number, redigertBrevHash: string) => ["BREV_DIFF", brevId, redigertBrevHash] as const,
};

export const getBrevDiff = {
  queryKey: brevDiffKeys.id,
  queryFn: async (brevId: number, redigertBrev: EditedLetter) =>
    (await axios.post<UnifiedLetterDiff>(`${SKRIBENTEN_API_BASE_PATH}/brev/${brevId}/diff`, redigertBrev)).data,
};

export const getBrevReservasjon = {
  querykey: brevKeys.reservasjon,
  queryFn: async (brevId: number) => {
    const response = await axios
      .get<ReservasjonResponse>(`${SKRIBENTEN_API_BASE_PATH}/brev/${brevId}/reservasjon`)
      .catch((error) => {
        if (error.response?.status === 423) {
          return error.response as AxiosResponse<ReservasjonResponse>;
        } else {
          throw error;
        }
      });
    return response.data;
  },
};

export function useModelSpecification<T>(brevkode: string, select: (data: LetterModelSpecification) => T) {
  const { status, data, error } = useQuery({
    queryKey: getModelSpecification.queryKey(brevkode),
    queryFn: () => getModelSpecification.queryFn(brevkode),
    select,
  });

  return { status, specification: data, error };
}

export const p1OverrideKeys = {
  all: ["P1_OVERRIDE"] as const,
  id: (brevId: number) => [...p1OverrideKeys.all, brevId] as const,
};

export const getP1Override = {
  queryKey: p1OverrideKeys.id,
  queryFn: async (saksId: string, brevId: number) =>
    (await axios.get<P1Redigerbar>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/p1`)).data,
};

export async function saveP1Override(saksId: string, brevId: number, payload: P1Redigerbar): Promise<P1Redigerbar> {
  return (await axios.post<P1Redigerbar>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/p1`, payload)).data;
}
