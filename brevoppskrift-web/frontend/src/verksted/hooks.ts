import { useQuery } from "@tanstack/react-query";

import { workshopApi, workshopKeys } from "./api";

export function useDraftsLoader() {
  const me = useQuery({ queryKey: workshopKeys.me, queryFn: workshopApi.me, retry: false });
  const drafts = useQuery({
    queryKey: workshopKeys.drafts,
    queryFn: workshopApi.drafts,
    retry: false,
    enabled: me.isSuccess,
  });
  return { me, drafts };
}
