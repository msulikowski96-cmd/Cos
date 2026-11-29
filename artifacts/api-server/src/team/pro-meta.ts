// Meta i profile drużyn z meczów zawodowych (dane: Leaguepedia). Same obliczenia, bez sieci — łatwe do testów.
import { CHAMPIONS } from "@workspace/draft-core";
import type { RoleCode } from "./compact";

export interface ProSide {
  team: string;
  /** kolejność ról: Top, Jungle, Mid, Bot, Support */
  picks: string[];
  bans: string[];
}

/** Kolejność draftu jednej strony: bany 1–5 (1–3 w pierwszej fazie, 4–5 w drugiej) i picki w kolejności wyboru. */
export interface DraftSide {
  bans: string[];
  picks: { id: string; role: RoleCode | null }[];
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
  /** pełna kolejność draftu, jeśli Leaguepedia ją ma */
  draft?: { blue: DraftSide; red: DraftSide };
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

const ROLE_BY_NAME: Record<string, RoleCode> = { top: "T", jungle: "J", mid: "M", bot: "A", adc: "A", support: "S" };

/**
 * Kolejność draftu z PicksAndBansS7 (pola P{1,2}{B,P,R}{1..5} i PBTeam1). W tej tabeli Team1 to drużyna
 * wymieniona pierwsza w meczu, nie zawsze niebieska — stronę ustalamy, porównując z Team1 z ScoreboardGames.
 */
function draftFromRow(row: Record<string, unknown>, blueTeam: string): ProGame["draft"] | undefined {
  if (!row.P1P1 || !row.P2P1 || !row.PBTeam1) return undefined;
  const side = (t: 1 | 2): DraftSide => ({
    bans: [1, 2, 3, 4, 5].map((i) => {
      const v = String(row[`P${t}B${i}`] ?? "").trim();
      return v && v.toLowerCase() !== "none" && v !== "-" ? champFromName(v) : "";
    }),
    picks: [1, 2, 3, 4, 5].map((i) => ({
      id: champFromName(String(row[`P${t}P${i}`] ?? "")),
      role: ROLE_BY_NAME[String(row[`P${t}R${i}`] ?? "").toLowerCase()] ?? null,
    })),
  });
  if (side(1).picks.some((p) => !p.id) || side(2).picks.some((p) => !p.id)) return undefined;
  const t1Blue = norm(String(row.PBTeam1)) === norm(blueTeam);
  return t1Blue ? { blue: side(1), red: side(2) } : { blue: side(2), red: side(1) };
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
    draft: draftFromRow(row, t1),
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

export interface DraftOrderProfile {
  /** gier z pełną kolejnością draftu */
  games: number;
  /** pierwszy pick drużyny, gdy gra po niebieskiej (B1) */
  firstPicks: { id: string; n: number; wins: number }[];
  /** dwa pierwsze picki po czerwonej (R1–R2) */
  redOpeners: { id: string; n: number }[];
  /** kto wybierany w pierwszej fazie (picki 1–3) — tego się nie boją pokazać wcześnie */
  earlyPicks: { id: string; n: number }[];
  /** kto wybierany w drugiej fazie (picki 4–5) — counterpicki i ukrywane postacie */
  latePicks: { id: string; n: number }[];
  /** która rola idzie na którym picku drużyny (1–5), w % gier */
  roleBySlot: Partial<Record<RoleCode, number>>[];
  bansPhase1: { id: string; n: number }[];
  bansPhase2: { id: string; n: number }[];
}

const bump = (m: Map<string, number>, id: string) => id && m.set(id, (m.get(id) ?? 0) + 1);

export function draftOrder(games: ProGame[], team: string): DraftOrderProfile | null {
  const key = norm(team);
  const first = new Map<string, { n: number; wins: number }>();
  const redOpen = new Map<string, number>();
  const early = new Map<string, number>();
  const late = new Map<string, number>();
  const b1 = new Map<string, number>();
  const b2 = new Map<string, number>();
  const slots = [0, 1, 2, 3, 4].map(() => new Map<RoleCode, number>());
  let n = 0;
  for (const g of games) {
    if (!g.draft) continue;
    const side = norm(g.blue.team) === key ? "blue" : norm(g.red.team) === key ? "red" : null;
    if (!side) continue;
    n++;
    const d = g.draft[side];
    d.picks.forEach((p, i) => {
      bump(i < 3 ? early : late, p.id);
      if (p.role) slots[i]!.set(p.role, (slots[i]!.get(p.role) ?? 0) + 1);
    });
    d.bans.forEach((id, i) => bump(i < 3 ? b1 : b2, id));
    if (side === "blue") {
      const f = first.get(d.picks[0]!.id) ?? { n: 0, wins: 0 };
      f.n++;
      if (g.winner === "blue") f.wins++;
      first.set(d.picks[0]!.id, f);
    } else {
      bump(redOpen, d.picks[0]!.id);
      bump(redOpen, d.picks[1]!.id);
    }
  }
  if (!n) return null;
  return {
    games: n,
    firstPicks: [...first.entries()].map(([id, v]) => ({ id, ...v })).sort((a, b) => b.n - a.n).slice(0, 8),
    redOpeners: top(redOpen, 8),
    earlyPicks: top(early, 10),
    latePicks: top(late, 10),
    roleBySlot: slots.map((m) => {
      const total = [...m.values()].reduce((a, b) => a + b, 0);
      return Object.fromEntries([...m.entries()].map(([r, c]) => [r, pct(c, total)])) as Partial<Record<RoleCode, number>>;
    }),
    bansPhase1: top(b1, 10),
    bansPhase2: top(b2, 10),
  };
}
