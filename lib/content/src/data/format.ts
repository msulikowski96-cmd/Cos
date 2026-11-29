// Pomocnicze funkcje do artykułów opartych na danych: tabele w formacie z markup.ts i wspólna sekcja o metodzie.
import { STATS } from "./stats.generated";

export const GROUP_LABEL = {
  BRONZE: "Brąz",
  SILVER: "Srebro",
  GOLD: "Złoto",
  PLATINUM: "Platyna",
  EMERALD: "Szmaragd",
  DIAMOND: "Diament",
  MASTER_PLUS: "Master+",
} as const;
export const ROLE_LABEL = { TOP: "Top", JUNGLE: "Jungle", MIDDLE: "Mid", BOTTOM: "ADC", UTILITY: "Support" } as const;

export type Group = keyof typeof GROUP_LABEL;
export type Role = keyof typeof ROLE_LABEL;
export const GROUPS = Object.keys(GROUP_LABEL) as Group[];
export const ROLES = Object.keys(ROLE_LABEL) as Role[];

/** Komórki z mniejszą liczbą przypadków pokazujemy jako „—”, bo mediana z kilkunastu graczy nic nie mówi. */
export const MIN_N = 30;

export const fmt = (x: number | null | undefined, d = 1) => (x == null ? "—" : x.toFixed(d).replace(".", ","));
export const pct = (x: number | null | undefined, d = 1) => (x == null ? "—" : `${fmt(x, d)}%`);
export const int = (n: number) => String(n).replace(/\B(?=(\d{3})+(?!\d))/g, " ");

export const table = (head: string[], rows: (string | number)[][]) =>
  [head, ...rows].map((r) => `| ${r.join(" | ")} |`).join("\n");

export type MetricKey = "csMin" | "cs10" | "vsMin" | "wardMin" | "ctl" | "deaths" | "kda" | "kp" | "share" | "gold" | "dmg";

/** Mediana dla roli i rangi albo „—”, gdy przypadków jest za mało. */
export const medianCell = (role: Role, g: Group, key: MetricKey, d: number) => {
  const c = STATS.byRoleGroup[role][g][key];
  return c.n >= MIN_N ? fmt(c.median, d) : "—";
};

/** Tabela: wiersze to role, kolumny to rangi, w komórkach mediany. */
export const roleGroupTable = (key: MetricKey, d: number, roles: readonly Role[] = ROLES) =>
  table(["Rola", ...GROUPS.map((g) => GROUP_LABEL[g])], roles.map((r) => [ROLE_LABEL[r], ...GROUPS.map((g) => medianCell(r, g, key, d))]));

/** Dane wszystkich rang razem (każda ranga z równą wagą): mediana i typowy zakres (środkowe 50% graczy). */
export const pooled = (role: Role, key: MetricKey, d: number) => {
  const c = STATS.byRole[role][key];
  return { median: fmt(c.median, d), range: `${fmt(c.p25, d)}–${fmt(c.p75, d)}`, n: c.n };
};

/** Data w formacie „29 listopada 2026”. */
export const plDate = (iso: string) =>
  new Date(iso + "T12:00:00Z").toLocaleDateString("pl-PL", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" });

export const PATCHES = STATS.meta.patches.map((p) => p.patch);
export const patchLabel = () => (PATCHES.length === 1 ? `patch ${PATCHES[0]}` : `patche ${PATCHES.slice(0, -1).join(", ")} i ${PATCHES.at(-1)}`);

/** Wspólna, uczciwa sekcja o tym, skąd są liczby i czego z nich nie wolno wyciągać. */
export function methodSection(extra = ""): string {
  const m = STATS.meta;
  const perGroup = GROUPS.map((g) => `${GROUP_LABEL[g]}: ${m.matchesByGroup[g]}`).join(", ");
  return `
## Skąd te dane

Liczby w tym artykule pochodzą z własnej próbki meczów pobranych z oficjalnego API Riot Games: **${int(m.matches)} meczów rankingowych Solo/Duo z serwera EUW**, rozegranych między ${plDate(m.from)} a ${plDate(m.to)} (${patchLabel()}). Daje to **${int(m.participants)} wpisów graczy**. Dane zebraliśmy ${plDate(m.generatedAt)}.

Próbkę zbudowaliśmy tak: z każdej rangi od Brązu do Diamentu wylosowaliśmy graczy z listy rankingowej (ze wszystkich czterech dywizji), a dla Master+ z list Mastera, Grandmastera i Challengera. Dla każdego wylosowanego gracza pobraliśmy do dwóch ostatnich meczów z ostatnich 14 dni. Mecze w próbce według rang: ${perGroup}.

Trzeba pamiętać o kilku ograniczeniach:

- **Ranga dotyczy wylosowanego gracza, nie wszystkich dziesięciu.** Przyjmujemy, że w jednym meczu grają osoby o zbliżonym poziomie, bo tak działa dobieranie graczy, ale to przybliżenie. Dotyczy to zwłaszcza Master+, gdzie jedna grupa obejmuje trzy listy (Master, Grandmaster i Challenger).
- **Próbka jest niewielka.** Przy kilkuset meczach mediany są stabilne, ale różnice rzędu kilku setnych nie mają znaczenia. Komórki z mniej niż ${MIN_N} przypadkami pokazujemy jako „—”.
- **To korelacje, nie przyczyny.** Gracz, który wygrywa, ma z reguły mniej zgonów i więcej obiektów, ale z samych liczb nie wynika, co było przyczyną, a co skutkiem.
- **Używamy mediany, nie średniej**, żeby pojedyncze nietypowe gry nie przesuwały wyniku.
${extra}
Skrypty, którymi zebraliśmy i policzyliśmy dane, są częścią kodu Nexus Draft, a liczby odświeżamy przy kolejnych artykułach. Opis wszystkich naszych algorytmów znajdziesz w tekście [Jak działa Nexus Draft](/poradnik/jak-dziala-nexus-draft).
`;
}
