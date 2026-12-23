// "When accessing a member from an await expression, the await expression has to be parenthesized, which is not readable."
// For the purpose of this file it is convenient to be able to access the data property of axios response as a one-liners.

// "When accessing a member from an await expression, the await expression has to be parenthesized, which is not readable."
// For the purpose of this file it is convenient to be able to access the data property of axios response as a one-liners.

import axios, { AxiosError, type AxiosResponse } from "axios";

import {
  type Avtaleland,
  type BestillOgRedigerBrevResponse,
  type BrukerStatusDto,
  type FinnSamhandlerRequestDto,
  type FinnSamhandlerResponseDto,
  type HentSamhandlerAdresseResponseDto,
  type HentSamhandlerRequestDto,
  type HentSamhandlerResponseDto,
  type KontaktAdresseResponse,
  type NavAnsattEnhet,
  type OrderEblankettRequest,
  type OrderExstreamAutobrevResponse,
  type OrderExstreamLetterRequest,
  type PreferredLanguage,
  type SakContextDto,
} from "~/types/apiTypes";
import {
  type ApiFeatureToggleResponse,
  type ApiNyhetsvarsler,
  type EnhetsoppslagRequest,
  type EnhetssoekRequest,
  type EnhetssoekResultat,
  type Registerenhet,
} from "~/types/skribenten-api";
import { type AttestForbiddenReason, parseAttest403 } from "~/utils/parseAttest403";

export const SKRIBENTEN_API_BASE_PATH = "/bff/skribenten-backend";

axios.interceptors.response.use(undefined, (error) => {
  if (error.response?.status === 401) {
    globalThis.location.assign(error.response.headers.location);
  } else if (error.response?.status === 403) {
    (error as AxiosError & { forbidReason?: AttestForbiddenReason }).forbidReason = parseAttest403(error.response.data);
  }
  return Promise.reject(error);
});

/**
 * Anbefalt lesing for react-query key factory pattern: https://tkdodo.eu/blog/effective-react-query-keys
 */

export const saksnummerKeys = {
  all: ["SAK"] as const,
  id: (saksId: string, vedtaksId: string | undefined) => [...saksnummerKeys.all, saksId, vedtaksId] as const,
};

export const navnKeys = {
  all: ["NAVN"] as const,
  saksId: (saksId: string) => [...navnKeys.all, saksId] as const,
};

export const letterKeys = {
  all: ["LETTER"] as const,
  brevkode: (brevkode: string) => [...letterKeys.all, brevkode] as const,
};

export const favoritterKeys = {
  all: ["FAVORITTER"] as const,
};

// Seen means shown in the open announcement bell; acknowledged means the Joyride tour was closed and stops auto-starting.
export const announcementStatusKeys = {
  all: ["ANNOUNCEMENT_STATUS"] as const,
};

export const featureToggleKeys = {
  all: ["FEATURE_TOGGLE"] as const,
  name: (featureName: string) => [...featureToggleKeys.all, featureName] as const,
};

export const getFeatureToggle = (featureName: string) => ({
  queryKey: featureToggleKeys.name(featureName),
  queryFn: async () =>
    (
      await axios.get<ApiFeatureToggleResponse>(
        `${SKRIBENTEN_API_BASE_PATH}/features/${encodeURIComponent(featureName)}`,
      )
    ).data,
  staleTime: Number.POSITIVE_INFINITY,
});

export const søkEtterOrganisasjon = async (request: EnhetssoekRequest) =>
  (await axios.post<EnhetssoekResultat>(`${SKRIBENTEN_API_BASE_PATH}/enhetsregister/soek`, request)).data;

export const organisasjonKeys = {
  all: ["ORGANISASJON"] as const,
  organisasjonsnummer: (organisasjonsnummer: string) => [...organisasjonKeys.all, organisasjonsnummer] as const,
};

export const hentOrganisasjon = (organisasjonsnummer: string) => ({
  queryKey: organisasjonKeys.organisasjonsnummer(organisasjonsnummer),
  queryFn: async () =>
    (
      await axios.post<Registerenhet>(`${SKRIBENTEN_API_BASE_PATH}/enhetsregister/oppslag`, {
        organisasjonsnummer,
      } satisfies EnhetsoppslagRequest)
    ).data,
});

export const avtalelandKeys = {
  all: ["AVTALE_LAND"] as const,
};

export const enheterKeys = {
  all: ["ENHETER"] as const,
};

export const adresseKeys = {
  all: ["ADRESSE"],
  saksId: (saksId: string) => [...adresseKeys.all, saksId] as const,
};

export const samhandlerKeys = {
  all: ["SAMHANDLER"],
  idTSSEkstern: (idTSSEkstern: string) => [...samhandlerKeys.all, idTSSEkstern] as const,
};

export const samhandlerAdresseKeys = {
  all: ["SAMHANDLER_ADRESSE"],
  idTSSEkstern: (idTSSEkstern: string) => [...samhandlerAdresseKeys.all, idTSSEkstern] as const,
};

export const preferredLanguageKeys = {
  all: ["PREFERRED_LANGUAGE"] as const,
  saksId: (saksId: string) => [...preferredLanguageKeys.all, saksId] as const,
};

export const brukerStatusKeys = {
  all: ["BRUKER_STATUS"] as const,
  saksId: (saksId: string) => [...brukerStatusKeys.all, saksId] as const,
};

export const orderLetterKeys = {
  all: ["ORDER_LETTER"],
  brevsystem: (brevsystem: string) => [...orderLetterKeys.all, brevsystem] as const,
};

export const getSakContext = (saksId: string, vedtaksId: string | undefined) => ({
  queryKey: saksnummerKeys.id(saksId, vedtaksId),
  queryFn: async () =>
    (await axios.get<SakContextDto>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}`, { params: { vedtaksId } })).data,
  staleTime: 5000,
});

export const getPreferredLanguage = (saksId: string) => ({
  queryKey: preferredLanguageKeys.saksId(saksId),
  queryFn: async () =>
    (await axios.get<PreferredLanguage>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/foretrukketSpraak`)).data,
});

export const getBrukerStatus = (saksId: string) => ({
  queryKey: brukerStatusKeys.saksId(saksId),
  queryFn: async () =>
    (await axios.get<BrukerStatusDto>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brukerstatus`)).data,
});

export const getKontaktAdresse = (saksId: string) => ({
  queryKey: adresseKeys.saksId(saksId),
  queryFn: async () =>
    (await axios.get<KontaktAdresseResponse>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/adresse`)).data,
});

export const getFavoritter = {
  queryKey: favoritterKeys.all,
  queryFn: async () => (await axios.get<string[]>(`${SKRIBENTEN_API_BASE_PATH}/me/favourites`)).data,
};

export const getAvtaleLand = {
  queryKey: avtalelandKeys.all,
  queryFn: async () => (await axios.get<Avtaleland[]>(`${SKRIBENTEN_API_BASE_PATH}/kodeverk/avtaleland`)).data,
};

export const getEnheter = {
  queryKey: enheterKeys.all,
  queryFn: async () => (await axios.get<NavAnsattEnhet[]>(`${SKRIBENTEN_API_BASE_PATH}/me/enheter`)).data,
};

export async function addFavoritt(id: string) {
  return (
    await axios.post<string>(`${SKRIBENTEN_API_BASE_PATH}/me/favourites`, id, {
      headers: { "Content-Type": "text/plain" },
    })
  ).data;
}

export async function deleteFavoritt(id: string) {
  return (await axios.delete<string>(`${SKRIBENTEN_API_BASE_PATH}/me/favourites`, { data: id })).data;
}

/** Ids of the announcements the user has seen in the notification bell, and of those whose tour the user has completed. */
export type AnnouncementStatus = ApiNyhetsvarsler;

export const getAnnouncementStatus = {
  queryKey: announcementStatusKeys.all,
  queryFn: async () => (await axios.get<AnnouncementStatus>(`${SKRIBENTEN_API_BASE_PATH}/me/nyhetsvarsel`)).data,
  staleTime: Number.POSITIVE_INFINITY,
  gcTime: Number.POSITIVE_INFINITY,
};

const announcementUrl = (announcementId: string) =>
  `${SKRIBENTEN_API_BASE_PATH}/me/nyhetsvarsel/${encodeURIComponent(announcementId)}`;

export async function acknowledgeAnnouncement(announcementId: string) {
  await axios.put(`${announcementUrl(announcementId)}/gjennomfoertOmvisningen`);
}

export async function markAnnouncementSeen(announcementId: string) {
  await axios.put(`${announcementUrl(announcementId)}/settAnnonsen`);
}

export async function orderExstreamLetter(saksId: string, orderLetterRequest: OrderExstreamLetterRequest) {
  const response = await axios.post<BestillOgRedigerBrevResponse>(
    `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/bestillBrev/exstream`,
    orderLetterRequest,
  );

  return convertBestillOgRedigerBrevResponse(response);
}

export async function orderEblankett(saksId: string, orderLetterRequest: OrderEblankettRequest) {
  const response = await axios.post<BestillOgRedigerBrevResponse>(
    `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/bestillBrev/exstream/eblankett`,
    orderLetterRequest,
  );

  return convertBestillOgRedigerBrevResponse(response);
}

export async function orderExstreamAutobrev(saksId: string, request: OrderExstreamLetterRequest) {
  const response = await axios.post<OrderExstreamAutobrevResponse>(
    `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/bestillBrev/exstream/autobrev`,
    request,
  );

  if (response.data.failureType) {
    throw convertResponseToAxiosError({ message: response.data.failureType, response });
  }

  return response.data.journalpostId ?? null;
}

function convertBestillOgRedigerBrevResponse(response: AxiosResponse<BestillOgRedigerBrevResponse>) {
  if (response.data.failureType) {
    throw convertResponseToAxiosError({ message: response.data.failureType, response });
  }
  const url = response.data.url;
  if (!url) {
    throw convertResponseToAxiosError({ message: "Responsen mangler url for redigering", response });
  }

  return url;
}

export async function finnSamhandler(request: FinnSamhandlerRequestDto): Promise<FinnSamhandlerResponseDto> {
  return (await axios.post<FinnSamhandlerResponseDto>(`${SKRIBENTEN_API_BASE_PATH}/finnSamhandler`, request)).data;
}

export const hentSamhandler = {
  queryKey: samhandlerKeys.idTSSEkstern,
  queryFn: async (request: HentSamhandlerRequestDto) => {
    const response = await axios.post<HentSamhandlerResponseDto>(`${SKRIBENTEN_API_BASE_PATH}/hentSamhandler`, request);

    if (response.data.failure) {
      throw convertResponseToAxiosError({ message: response.data.failure, response });
    }

    return response.data.success;
  },
};

export const hentSamhandlerAdresse = (idTSSEkstern: string) => ({
  queryKey: samhandlerAdresseKeys.idTSSEkstern(idTSSEkstern),
  queryFn: async () => {
    const response = await axios.post<HentSamhandlerAdresseResponseDto>(
      `${SKRIBENTEN_API_BASE_PATH}/hentSamhandlerAdresse`,
      { idTSSEkstern },
    );

    if (response.data.failureType) {
      throw convertResponseToAxiosError({ message: response.data.failureType, response });
    }

    // Not null assertion her siden pensjon-samhandler-proxy returnerer `failureType = NOT_FOUND` om adressen ikke finnes
    return response.data.adresse!;
  },
});

export const hentLandForManuellUtfyllingAvAdresse = {
  queryKey: ["LANDKODER_OG_NAVN"],
  queryFn: async () =>
    (await axios.get<Array<{ kode: string; navn: string }>>(`${SKRIBENTEN_API_BASE_PATH}/land`)).data,
};

export const hentLandForManuellUtfyllingAvAdresseForP1 = {
  queryKey: ["LANDKODER_OG_NAVN_P1"],
  queryFn: async () =>
    (await axios.get<Array<{ kode: string; navn: string }>>(`${SKRIBENTEN_API_BASE_PATH}/landForP1`)).data,
};

function convertResponseToAxiosError({ message, response }: { message: string; response: AxiosResponse }) {
  return new AxiosError(message, undefined, undefined, undefined, response);
}
