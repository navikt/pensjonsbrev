// "When accessing a member from an await expression, the await expression has to be parenthesized, which is not readable."
// For the purpose of this file it is convenient to be able to access the data property of axios response as a one-liners.

import axios from "axios";

import { base64ToPdfBlob } from "~/Brevredigering/LetterEditor/actions/common";
import {
  type AlltidValgbartVedlegg,
  type BestillBrevResponse,
  type BrevInfo,
  type BrevResponse,
  type DistribusjonstypeRequest,
  type OppdaterAttesteringRequest,
  type OppdaterFoerstesideRequest,
  type OppdaterKlarStatusRequest,
  type OppdaterMottakerRequest,
  type ValgteVedleggRequest,
} from "~/types/brev";
import { type ApiTekstvalgKontrollResponse } from "~/types/skribenten-api";

import { SKRIBENTEN_API_BASE_PATH } from "./skribenten-api-endpoints";

export type PdfResponse = {
  pdf: string;
  rendretBrevErEndret: boolean;
  dokumentrevisjon: string;
};

export const hentAlleBrevInfoForSak = {
  queryKey: (sakId: string) => ["hentAlleBrevInfoForSak", sakId],
  queryFn: async (saksId: string) =>
    (await axios.get<BrevInfo[]>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev`)).data,
};

export const getBrevVedlegg = {
  queryKey: (saksId: string, brevId: number) => ["brevVedlegg", saksId, brevId] as const,
  queryFn: async (saksId: string, brevId: number) =>
    (
      await axios.get<AlltidValgbartVedlegg[]>(
        `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/alltidValgbareVedlegg`,
      )
    ).data,
};

const pdfQuery = (keyPrefix: string, path: (saksId: string, brevId: string | number) => string) => ({
  // Når redigertBrevHash er satt, sørger den for at en cachet PDF ikke gjenbrukes for en annen versjon av brevet.
  queryKey: (brevId: number, redigertBrevHash?: string) =>
    redigertBrevHash === undefined ? [keyPrefix, brevId] : [keyPrefix, brevId, redigertBrevHash],
  queryFn: async (saksId: string, brevId: string | number) => {
    const response = await axios
      .get<PdfResponse>(`${SKRIBENTEN_API_BASE_PATH}${path(saksId, brevId)}`, {
        responseType: "json",
        headers: { Accept: "application/json" },
      })
      .catch((error) => {
        if (error?.response?.status === 404) {
          return null;
        } else {
          throw error;
        }
      });

    if (!response?.data) return null;

    return {
      pdf: base64ToPdfBlob(response.data.pdf),
      rendretBrevErEndret: response.data.rendretBrevErEndret,
      dokumentrevisjon: response.data.dokumentrevisjon,
    };
  },
});

export const hentPdfForBrev = pdfQuery("hentPdfForBrev", (saksId, brevId) => `/sak/${saksId}/brev/${brevId}/pdf`);

export const hentPdfForAttestering = pdfQuery(
  "hentPdfForAttestering",
  (saksId, brevId) => `/sak/${saksId}/brev/${brevId}/attestering/pdf`,
);

export const veksleKlarStatus = async (saksId: string, brevId: string | number, body: OppdaterKlarStatusRequest) =>
  (await axios.put<BrevInfo>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/status`, body)).data;

export const oppdaterFoersteside = async (saksId: string, brevId: string | number, body: OppdaterFoerstesideRequest) =>
  (await axios.put<BrevInfo>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/foersteside`, body)).data;

export const endreDistribusjonstype = async (saksId: string, brevId: string | number, body: DistribusjonstypeRequest) =>
  (await axios.put<BrevInfo>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/distribusjon`, body)).data;

export const endreMottaker = async (saksId: string, brevId: string | number, body: OppdaterMottakerRequest) =>
  (await axios.put<BrevInfo>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/mottaker`, body)).data;

export const oppdaterVedlegg = async (saksId: string, brevId: number, body: ValgteVedleggRequest) =>
  (await axios.put<BrevResponse>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/valgteVedlegg`, body)).data;

export const fjernOverstyrtMottaker = async ({ saksId, brevId }: { saksId: string; brevId: string | number }) => {
  return (await axios.delete(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/mottaker`)).data;
};

export const slettBrev = async (saksId: string, brevId: string | number) =>
  (await axios.delete<void>(`${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}`)).data;

export const kontrollerTekstvalg = async (saksId: string, brevId: number) =>
  (
    await axios.get<ApiTekstvalgKontrollResponse>(
      `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/tekstvalgkontroll`,
    )
  ).data;

/**
 * `dokumentrevisjon` identifies the inputs used to generate the previewed PDF.
 * When provided, the backend returns 409 if the stored PDF was generated from different inputs.
 */
export const sendBrev = async (
  saksId: string,
  brevId: string | number,
  dokumentrevisjon?: string,
): Promise<BestillBrevResponse> =>
  (
    await axios.post<BestillBrevResponse>(
      `${SKRIBENTEN_API_BASE_PATH}/sak/${saksId}/brev/${brevId}/pdf/send`,
      undefined,
      {
        params: { dokumentrevisjon },
      },
    )
  ).data;

export const hentPdfForJournalpost = {
  queryKey: (sakId: string, journalpostId: string) => ["pdfForJournalpost", sakId, journalpostId],
  queryFn: async (sakId: string, journalpostId: string | number) =>
    (
      await axios.get<Blob>(`${SKRIBENTEN_API_BASE_PATH}/sak/${sakId}/pdf/${journalpostId}`, {
        responseType: "blob",
        headers: { Accept: "application/pdf" },
      })
    ).data,
};

export const attesterBrev = async (args: {
  saksId: string;
  brevId: string | number;
  frigiReservasjon?: boolean;
  request: OppdaterAttesteringRequest;
}) => {
  const frigiReservasjon = args.frigiReservasjon ?? true;

  return (
    await axios.put<BrevResponse>(
      `${SKRIBENTEN_API_BASE_PATH}/sak/${args.saksId}/brev/${args.brevId}/attestering?frigiReservasjon=${frigiReservasjon}`,
      {
        redigertBrev: args.request.redigertBrev,
      },
    )
  ).data;
};
