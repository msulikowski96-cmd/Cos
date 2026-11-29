// Tytuły stron: ta sama zasada na serwerze (dla robotów) i w aplikacji (po załadowaniu).
// Google ucina tytuły po ok. 60 znakach, więc dopisujemy markę tylko wtedy, gdy się mieści.

export const SITE_NAME = "Nexus Draft";
export const MAX_TITLE = 60;
export const HOME_TITLE = "Nexus Draft — statystyki LoL i analiza draftu";

export function pageTitle(base: string): string {
  const withBrand = `${base} | ${SITE_NAME}`;
  return withBrand.length <= MAX_TITLE ? withBrand : base;
}
