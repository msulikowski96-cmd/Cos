// Meta i profile drużyn z meczów zawodowych (dane: Leaguepedia). Same obliczenia, bez sieci — łatwe do testów.
import { CHAMPIONS } from "@workspace/draft-core";
import type { RoleCode } from "./compact";

export interface ProSide {
  team: string;
  /** kolejność ról: Top, Jungle, Mid, Bot, Support */
  picks: string[];
  bans: string[];
}

export interface ProGame {
  id: string;
  /** ms */
  date: number;
  league: string;
  tournament: string;
  patch: string;
  blue: ProSide;
  red: ProSide;
  winner: "blue" | "red" | null;
}

const ROLES: RoleCode[] = ["T", "J", "M", "A", "S"];
const norm = (s: string) => s.toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/[^a-z0-9]/g, "");

// Angielskie nazwy z Leaguepedii, które różnią się od ID i polskich nazw z Data Dragon.
const ALIASES: Record<string, string> = { nunuwillump: "Nunu", nunu: "Nunu", wukong: "MonkeyKing", renata: "Renata" };
const BY_NAME = new Map<string, string>();
for (const c of CHAMPIONS) {
  BY_NAME.set(norm(c.id), c.id);
  BY_NAME.set(norm(c.name), c.id);
}
for (const [k, v] of Object.entries(ALIASES)) BY_NAME.set(k, v);

/** Nazwa z Leaguepedii → ID championa; nieznana nazwa zostaje bez zmian (np. nowa postać przed aktualizacją danych). */
export function champFromName(name: string): string {
  return BY_NAME.get(norm(name)) ?? name.trim();
}

export function splitList(raw: unknown): string[] {
  return String(raw ?? "")
    .split(",")
    .map((s) => s.trim())
    .filter((s) => s && s.toLowerCase() !== "none" && s !== "-")
    .map(champFromName);
}

/** Wiersz z Cargo (ScoreboardGames + Tournaments) → gra. Team1 to zawsze niebieska strona. */
export function gameFromRow(row: Record<string, unknown>): ProGame | null {
  const t1 = String(row.Team1 ?? "").trim();
  const t2 = String(row.Team2 ?? "").trim();
  const blue = splitList(row.Team1Picks);
  const red = splitList(row.Team2Picks);
  if (!t1 || !t2 || blue.length !== 5 || red.length !== 5) return null;
  const date = Date.parse(String(row["DateTime UTC"] ?? "").replace(" ", "T") + "Z");
  const w = String(row.Winner ?? "");
  return {
    id: String(row.GameId ?? `${t1}-${t2}-${date}`),
    date: Number.isFinite(date) ? date : 0,
    league: String(row.League ?? ""),
    tournament: String(row.Tournament ?? ""),
    patch: String(row.Patch ?? ""),
    blue: { team: t1, picks: blue, bans: splitList(row.Team1Bans) },
    red: { team: t2, picks: red, bans: splitList(row.Team2Bans) },
    winner: w === "1" ? "blue" : w === "2" ? "red" : null,
  };
}

export interface ChampionMeta {
  id: string;
  picks: number;
  bans: number;
  wins: number;
  /** % gier, w których champion był wybrany albo zbanowany */
  presence: number;
  /** % wygranych z gier, w których go wybrano */
  winRate: number;
  blueWinRate: number | null;
  redWinRate: number | null;
  roles: Partial<Record<RoleCode, number>>;
}

export interface MetaReport {
  games: number;
  from: number | null;
  to: number | null;
  patches: string[];
  blueWinRate: number;
  champions: ChampionMeta[];
}

const pct = (a: number, b: number) => (b > 0 ? Math.round((a / b) * 1000) / 10 : 0);

export function aggregateMeta(games: ProGame[]): MetaReport {
  const acc = new Map<string, { picks: number; bans: number; wins: number; bp: number; bw: number; rp: number; rw: number; roles: Partial<Record<RoleCode, number>> }>();
  const get = (id: string) => {
    let a = acc.get(id);
    if (!a) acc.set(id, (a = { picks: 0, bans: 0, wins: 0, bp: 0, bw: 0, rp: 0, rw: 0, roles: {} }));
    return a;
  };
  let blueWins = 0, decided = 0;
  for (const g of games) {
    if (g.winner) {
      decided++;
      if (g.winner === "blue") blueWins++;
    }
    for (const side of ["blue", "red"] as const) {
      const s = g[side];
      const won = g.winner === side;
      s.picks.forEach((id, i) => {
        const a = get(id);
        a.picks++;
        if (won) a.wins++;
        if (side === "blue") { a.bp++; if (won) a.bw++; } else { a.rp++; if (won) a.rw++; }
        const role = ROLES[i];
        if (role) a.roles[role] = (a.roles[role] ?? 0) + 1;
      });
      // ten sam champion nie może być zbanowany dwa razy w jednej grze, ale dane bywają brudne
      for (const id of new Set(s.bans)) get(id).bans++;
    }
  }
  const n = games.length;
  const champions = [...acc.entries()]
    .map(([id, a]) => ({
      id,
      picks: a.picks,
      bans: a.bans,
      wins: a.wins,
      presence: pct(Math.min(a.picks + a.bans, n), n),
      winRate: pct(a.wins, a.picks),
      blueWinRate: a.bp ? pct(a.bw, a.bp) : null,
      redWinRate: a.rp ? pct(a.rw, a.rp) : null,
      roles: a.roles,
    }))
    .sort((x, y) => y.presence - x.presence || y.picks - x.picks);
  const dates = games.map((g) => g.date).filter(Boolean);
  const patches = [...new Set(games.map((g) => g.patch).filter(Boolean))].sort((a, b) => b.localeCompare(a, undefined, { numeric: true }));
  return {
    games: n,
    from: dates.length ? Math.min(...dates) : null,
    to: dates.length ? Math.max(...dates) : null,
    patches,
    blueWinRate: pct(blueWins, decided),
    champions,
  };
}

export interface CountLine {
  id: string;
  games: number;
  wins: number;
}

export interface TeamProfile {
  team: string;
  games: number;
  wins: number;
  blue: { games: number; wins: number };
  red: { games: number; wins: number };
  picksByRole: Record<RoleCode, CountLine[]>;
  /** co ta drużyna banuje */
  bansBy: { id: string; n: number }[];
  /** co banują przeciwko niej (czego rywale się boją) */
  bansAgainst: { id: string; n: number }[];
  recent: { date: number; tournament: string; opponent: string; side: "blue" | "red"; win: boolean | null; picks: string[]; bans: string[]; opponentPicks: string[] }[];
}

const top = (m: Map<string, number>, k: number) => [...m.entries()].sort((a, b) => b[1] - a[1]).slice(0, k).map(([id, n]) => ({ id, n }));

export function teamProfile(games: ProGame[], team: string): TeamProfile {
  const key = norm(team);
  const mine = games
    .map((g) => ({ g, side: norm(g.blue.team) === key ? ("blue" as const) : norm(g.red.team) === key ? ("red" as const) : null }))
    .filter((x): x is { g: ProGame; side: "blue" | "red" } => x.side !== null)
    .sort((a, b) => b.g.date - a.g.date);
  const byRole = Object.fromEntries(ROLES.map((r) => [r, new Map<string, CountLine>()])) as Record<RoleCode, Map<string, CountLine>>;
  const bansBy = new Map<string, number>();
  const bansAgainst = new Map<string, number>();
  const sides = { blue: { games: 0, wins: 0 }, red: { games: 0, wins: 0 } };
  let wins = 0;
  for (const { g, side } of mine) {
    const other = side === "blue" ? "red" : "blue";
    const won = g.winner === side;
    sides[side].games++;
    if (won) { wins++; sides[side].wins++; }
    g[side].picks.forEach((id, i) => {
      const m = byRole[ROLES[i]!];
      const line = m.get(id) ?? { id, games: 0, wins: 0 };
      line.games++;
      if (won) line.wins++;
      m.set(id, line);
    });
    for (const id of g[side].bans) bansBy.set(id, (bansBy.get(id) ?? 0) + 1);
    for (const id of g[other].bans) bansAgainst.set(id, (bansAgainst.get(id) ?? 0) + 1);
  }
  return {
    team: mine[0] ? mine[0].g[mine[0].side].team : team,
    games: mine.length,
    wins,
    blue: sides.blue,
    red: sides.red,
    picksByRole: Object.fromEntries(ROLES.map((r) => [r, [...byRole[r].values()].sort((a, b) => b.games - a.games || b.wins - a.wins).slice(0, 6)])) as Record<RoleCode, CountLine[]>,
    bansBy: top(bansBy, 10),
    bansAgainst: top(bansAgainst, 10),
    recent: mine.slice(0, 12).map(({ g, side }) => {
      const other = side === "blue" ? "red" : "blue";
      return { date: g.date, tournament: g.tournament, opponent: g[other].team, side, win: g.winner ? g.winner === side : null, picks: g[side].picks, bans: g[side].bans, opponentPicks: g[other].picks };
    }),
  };
}

/** Drużyny z listy gier, od najaktywniejszej. */
export function teamsIn(games: ProGame[]): { name: string; games: number }[] {
  const m = new Map<string, number>();
  for (const g of games) for (const t of [g.blue.team, g.red.team]) m.set(t, (m.get(t) ?? 0) + 1);
  return [...m.entries()].map(([name, n]) => ({ name, games: n })).sort((a, b) => b.games - a.games || a.name.localeCompare(b.name));
}
