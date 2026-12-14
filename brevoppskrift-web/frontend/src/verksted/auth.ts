export function workshopLoginUrl(href = globalThis.location.href): string {
  const fallback = "/oauth2/login?redirect=%2Farbeidsutkast";
  try {
    const url = new URL(href, globalThis.location.origin);
    const workshopPath =
      url.pathname === "/opprett" || url.pathname === "/arbeidsutkast" || url.pathname.startsWith("/arbeidsutkast/");
    if (url.origin !== globalThis.location.origin || !workshopPath) return fallback;
    return `/oauth2/login?redirect=${encodeURIComponent(`${url.pathname}${url.search}${url.hash}`)}`;
  } catch {
    return fallback;
  }
}
