// "When accessing a member from an await expression, the await expression has to be parenthesized, which is not readable."
// For the purpose of this file it is convenient to be able to access the data property of axios response as a one-liners.

import axios from "axios";

import type * as generated from "../types/skribenten-api";
import { CACHE_FOR } from "./cache";

const BFF_BASE_URL = "/bff/api";

export type BaseUrls = {
  penny: string;
};

export type UserInfo = generated.ApiUserInfo;

export const getUserInfo = {
  queryKey: ["USER"],
  queryFn: async () => (await axios.get<UserInfo>("/bff/skribenten-backend/me/userinfo")).data,
  staleTime: CACHE_FOR.aDay,
};

export const getBaseUrls = {
  queryKey: ["BASE_URLS"],
  queryFn: async () => (await axios.get<BaseUrls>(`${BFF_BASE_URL}/baseUrls`)).data,
  staleTime: CACHE_FOR.aDay,
};

export async function krypterPid(pid: string) {
  return (
    await axios.post<string>("/bff/skribenten-backend/krypter", JSON.stringify(pid), {
      headers: { "Content-Type": "application/json" },
    })
  ).data;
}

export async function loggFeil(data: Feilmelding) {
  return await axios.post(`${BFF_BASE_URL}/logg`, data);
}

export type Feilmelding = {
  type: string;
  message: unknown;
  stack: unknown;
  requestId?: string;
  level: string;
  status: number | undefined;
  jsonContent: unknown;
};
