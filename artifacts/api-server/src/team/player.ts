// Raport gracza dla Strefy trenera: pula championów, role i forma z ostatnich gier rankingowych.
import { CHAMP_ID_BY_KEY } from "@workspace/draft-core";
import type { CompactMatch, RoleCode } from "./compact";
import type { LeagueEntry, MasteryEntry } from "./riot";

export interface ChampionLine {
  id: string;
  games: number;
  wins: number;
  winRate: number;
  kda: number;
  csPerMin: number;
  /** rola, w której gracz najczęściej grał tym championem */
  role: RoleCode | null;
  lastPlayed: number;
  masteryPoints: number | null;
}

export interface RankInfo {
  queue: "solo" | "flex";
  tier: string;
  division: string;
  lp: number;
  wins: number;
  losses: number;
}

export interface PlayerReport {
  account: { gameName: string; tagLine: string };
  region: string;
  ranks: RankInfo[];
  games: number;
  wins: number;
  winRate: number;
  roles: Record<RoleCode, number>;
  mainRole: RoleCode | null;
  /** najnowsza gra pierwsza */
  form: ("W" | "L")[];
  kda: number;
  csPerMin: number;
  damagePerMin: number;
  killParticipation: number;
  visionPerMin: number;
  champions: ChampionLine[];
  /** championy z ostatnich 14 dni, którymi gracz prawie nie grał wcześniej (mało punktów maestrii) */
  newPicks: string[];
  masteryTop: { id: string; points: number; level: number; lastPlayed: number }[];
  lastGameAt: number | null;
  /** ile meczów dało się wczytać z listy */
  sampleNote: string;
}

const r1 = (x: number) => Math.round(x * 10) / 10;
const r2 = (x: number) => Math.round(x * 100) / 100;
const ROLES: RoleCode[] = ["T", "J", "M", "A", "S"];

export function rankInfo(entries: LeagueEntry[]): RankInfo[] {
  return entries
    .filter((e) => e.queueType === "RANKED_SOLO_5x5" || e.queueType === "RANKED_FLEX_SR")
    .map((e) => ({
      queue: e.queueType === "RANKED_SOLO_5x5" ? ("solo" as const) : ("flex" as const),
      tier: e.tier,
      division: ["MASTER", "GRANDMASTER", "CHALLENGER"].includes(e.tier) ? "" : e.rank,
      lp: e.leaguePoints,
      wins: e.wins,
      losses: e.losses,
    }))
    .sort((a, b) => (a.queue === "solo" ? -1 : 1) - (b.queue === "solo" ? -1 : 1));
}

export function summarizePlayer(
  puuid: string,
  account: { gameName: string; tagLine: string },
  region: string,
  matches: CompactMatch[],
  masteryList: MasteryEntry[],
  entries: LeagueEntry[],
  requested: number,
  now = Date.now(),
): PlayerReport {
  const mine = matches
    .filter((m) => !m.remake)
    .map((m) => ({ m, p: m.participants.find((p) => p.puuid === puuid) }))
    .filter((x): x is { m: CompactMatch; p: NonNullable<typeof x.p> } => !!x.p)
    .sort((a, b) => b.m.end - a.m.end);

  const masteryById = new Map<string, MasteryEntry>();
  for (const e of masteryList) {
    const id = CHAMP_ID_BY_KEY[e.championId];
    if (id) masteryById.set(id, e);
  }

  const roles = Object.fromEntries(ROLES.map((r) => [r, 0])) as Record<RoleCode, number>;
  const champs = new Map<string, { games: number; wins: number; k: number; d: number; a: number; cs: number; min: number; last: number; roles: Record<string, number> }>();
  let wins = 0, k = 0, d = 0, a = 0, cs = 0, dmg = 0, vision = 0, minutes = 0, kpSum = 0;

  for (const { m, p } of mine) {
    const min = Math.max(m.duration / 60, 1);
    if (p.role) roles[p.role]++;
    if (p.win) wins++;
    k += p.kills; d += p.deaths; a += p.assists; cs += p.cs; dmg += p.damage; vision += p.vision; minutes += min;
    const teamKills = m.participants.filter((x) => x.teamId === p.teamId).reduce((s, x) => s + x.kills, 0);
    kpSum += teamKills > 0 ? (p.kills + p.assists) / teamKills : 0;
    if (!p.champ) continue;
    const c = champs.get(p.champ) ?? { games: 0, wins: 0, k: 0, d: 0, a: 0, cs: 0, min: 0, last: 0, roles: {} };
    c.games++; if (p.win) c.wins++;
    c.k += p.kills; c.d += p.deaths; c.a += p.assists; c.cs += p.cs; c.min += min;
    c.last = Math.max(c.last, m.end);
    if (p.role) c.roles[p.role] = (c.roles[p.role] ?? 0) + 1;
    champs.set(p.champ, c);
  }

  const n = mine.length;
  const champions: ChampionLine[] = [...champs.entries()]
    .map(([id, c]) => ({
      id,
      games: c.games,
      wins: c.wins,
      winRate: r1((c.wins / c.games) * 100),
      kda: r2((c.k + c.a) / Math.max(c.d, 1)),
      csPerMin: r1(c.cs / Math.max(c.min, 1)),
      role: (Object.entries(c.roles).sort((x, y) => y[1] - x[1])[0]?.[0] as RoleCode | undefined) ?? null,
      lastPlayed: c.last,
      masteryPoints: masteryById.get(id)?.championPoints ?? null,
    }))
    .sort((x, y) => y.games - x.games || y.wins - x.wins || y.lastPlayed - x.lastPlayed);

  const twoWeeks = now - 14 * 86_400_000;
  const newPicks = champions
    .filter((c) => c.lastPlayed >= twoWeeks && (c.masteryPoints ?? 0) < 25_000)
    .map((c) => c.id);

  const mainRole = n ? (ROLES.slice().sort((x, y) => roles[y] - roles[x])[0] ?? null) : null;

  return {
    account,
    region,
    ranks: rankInfo(entries),
    games: n,
    wins,
    winRate: n ? r1((wins / n) * 100) : 0,
    roles,
    mainRole: mainRole && roles[mainRole] > 0 ? mainRole : null,
    form: mine.slice(0, 10).map(({ p }) => (p.win ? "W" : "L")),
    kda: r2((k + a) / Math.max(d, 1)),
    csPerMin: r1(cs / Math.max(minutes, 1)),
    damagePerMin: Math.round(dmg / Math.max(minutes, 1)),
    killParticipation: n ? r1((kpSum / n) * 100) : 0,
    visionPerMin: r2(vision / Math.max(minutes, 1)),
    champions,
    newPicks,
    masteryTop: masteryList
      .map((e) => ({ id: CHAMP_ID_BY_KEY[e.championId] ?? "", points: e.championPoints, level: e.championLevel, lastPlayed: e.lastPlayTime }))
      .filter((e) => e.id)
      .slice(0, 12),
    lastGameAt: mine[0]?.m.end ?? null,
    sampleNote: n < requested ? `Wczytano ${n} z ${requested} ostatnich gier rankingowych (reszta to remake'i albo gry niedostępne).` : "",
  };
}
