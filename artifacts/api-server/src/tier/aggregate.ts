// Tier lista solo queue z naszych własnych meczów: win rate, pick rate, ban rate i tier dla championa na roli.
// Same obliczenia — bez sieci i bazy, żeby łatwo je testować.
import type { RoleCode } from "../team/compact";

export const RANK_GROUPS = ["IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER_PLUS"] as const;
export type RankGroup = (typeof RANK_GROUPS)[number];

/** Zakresy rang na stronie. */
export const SCOPES = {
  all: { label: "Wszystkie rangi", groups: RANK_GROUPS as readonly RankGroup[] },
  high: { label: "Emerald i wyżej", groups: ["EMERALD", "DIAMOND", "MASTER_PLUS"] as readonly RankGroup[] },
  low: { label: "Do Platyny", groups: ["IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM"] as readonly RankGroup[] },
} as const;
export type Scope = keyof typeof SCOPES;

export interface TierMatch {
  id: string;
  patch: string;
  group: RankGroup;
  /** koniec gry, ms */
  end: number;
  /** 10 graczy: [champion, rola, wygrana 1/0] */
  p: [string, RoleCode, 0 | 1][];
  /** zbanowane championy z obu drużyn (bez powtórzeń) */
  bans: string[];
}

export type Tier = "S" | "A" | "B" | "C" | "D";

export interface TierRow {
  id: string;
  role: RoleCode;
  games: number;
  wins: number;
  winRate: number;
  /** 95% przedział ufności win rate (Wilson) */
  ciLow: number;
  ciHigh: number;
  /** % meczów, w których champion grał na tej roli */
  pickRate: number;
  /** % meczów, w których był zbanowany (niezależnie od roli) */
  banRate: number;
  /** win rate ściągnięty do 50% przy małej liczbie gier — z tego liczymy tier */
  adjusted: number;
  tier: Tier;
}

export interface TierList {
  patch: string;
  scope: Scope;
  matches: number;
  minGames: number;
  rows: TierRow[];
}

/** Ile „wirtualnych” gier z wynikiem 50% dokładamy przy wygładzaniu. */
export const PRIOR_GAMES = 150;
export const MIN_GAMES = 40;
const THRESHOLDS: [Tier, number][] = [["S", 52.5], ["A", 51], ["B", 49.5], ["C", 48]];

const r1 = (x: number) => Math.round(x * 10) / 10;

export function wilson(wins: number, n: number, z = 1.96): [number, number] {
  if (n === 0) return [0, 0];
  const p = wins / n;
  const d = 1 + (z * z) / n;
  const c = (p + (z * z) / (2 * n)) / d;
  const h = (z * Math.sqrt((p * (1 - p)) / n + (z * z) / (4 * n * n))) / d;
  return [Math.max(0, c - h) * 100, Math.min(1, c + h) * 100];
}

export function tierOf(adjusted: number): Tier {
  return THRESHOLDS.find(([, min]) => adjusted >= min)?.[0] ?? "D";
}

export function aggregateTier(matches: TierMatch[], patch: string, scope: Scope, minGames = MIN_GAMES): TierList {
  const groups = new Set<RankGroup>(SCOPES[scope].groups);
  const list = matches.filter((m) => m.patch === patch && groups.has(m.group));
  const n = list.length;
  const acc = new Map<string, { games: number; wins: number }>();
  const bans = new Map<string, number>();
  for (const m of list) {
    for (const [id, role, win] of m.p) {
      const k = `${id}|${role}`;
      const a = acc.get(k) ?? { games: 0, wins: 0 };
      a.games++;
      a.wins += win;
      acc.set(k, a);
    }
    for (const id of new Set(m.bans)) bans.set(id, (bans.get(id) ?? 0) + 1);
  }
  const rows: TierRow[] = [];
  for (const [k, a] of acc) {
    if (a.games < minGames) continue;
    const [id, role] = k.split("|") as [string, RoleCode];
    const [lo, hi] = wilson(a.wins, a.games);
    const adjusted = ((a.wins + PRIOR_GAMES / 2) / (a.games + PRIOR_GAMES)) * 100;
    rows.push({
      id,
      role,
      games: a.games,
      wins: a.wins,
      winRate: r1((a.wins / a.games) * 100),
      ciLow: r1(lo),
      ciHigh: r1(hi),
      pickRate: r1((a.games / n) * 100),
      banRate: r1(((bans.get(id) ?? 0) / n) * 100),
      adjusted: Math.round(adjusted * 100) / 100,
      tier: tierOf(adjusted),
    });
  }
  rows.sort((x, y) => y.adjusted - x.adjusted || y.games - x.games);
  return { patch, scope, matches: n, minGames, rows };
}

/** Patche od najnowszego z liczbą meczów. */
export function patchCounts(matches: Pick<TierMatch, "patch">[]): { patch: string; matches: number }[] {
  const m = new Map<string, number>();
  for (const x of matches) m.set(x.patch, (m.get(x.patch) ?? 0) + 1);
  return [...m.entries()].map(([patch, n]) => ({ patch, matches: n })).sort((a, b) => b.patch.localeCompare(a.patch, undefined, { numeric: true }));
}

/** Patch do pokazania: najnowszy z wystarczającą próbką, a jeśli żaden jej nie ma — najnowszy w ogóle. */
export function pickPatch(counts: { patch: string; matches: number }[], minMatches: number): string | null {
  return counts.find((c) => c.matches >= minMatches)?.patch ?? counts[0]?.patch ?? null;
}

const ROLE_OF: Record<string, RoleCode> = { TOP: "T", JUNGLE: "J", MIDDLE: "M", BOTTOM: "A", UTILITY: "S" };

/**
 * Mecz z API Riot → wiersz tier listy. Odrzuca remake'i (< 5 min), inne kolejki i gry bez kompletu ról
 * (każda drużyna musi mieć po jednym graczu na każdej roli).
 */
export function tierMatchFromRaw(id: string, raw: any, group: RankGroup, champIdByKey: Record<number, string>): TierMatch | null {
  const info = raw?.info;
  if (!info || Number(info.queueId) !== 420 || Number(info.gameDuration) < 300) return null;
  const parts: any[] = info.participants ?? [];
  if (parts.length !== 10 || parts.some((p) => p.gameEndedInEarlySurrender)) return null;
  const p: TierMatch["p"] = [];
  for (const team of [100, 200]) {
    const seen = new Set<RoleCode>();
    for (const x of parts.filter((q) => q.teamId === team)) {
      const role = ROLE_OF[String(x.teamPosition ?? "")];
      const champ = champIdByKey[Number(x.championId)];
      if (!role || !champ || seen.has(role)) return null;
      seen.add(role);
      p.push([champ, role, x.win ? 1 : 0]);
    }
    if (seen.size !== 5) return null;
  }
  const bans = new Set<string>();
  for (const t of info.teams ?? []) for (const b of t.bans ?? []) {
    const c = champIdByKey[Number(b.championId)];
    if (c) bans.add(c);
  }
  return {
    id,
    patch: String(info.gameVersion ?? "").split(".").slice(0, 2).join("."),
    group,
    end: Number(info.gameEndTimestamp) || Number(info.gameCreation) + Number(info.gameDuration) * 1000,
    p,
    bans: [...bans],
  };
}
