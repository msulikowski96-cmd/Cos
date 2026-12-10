// Mecze zawodowe z Leaguepedii (lol.fandom.com, Cargo API). Licencja treści: CC BY-SA 3.0 — w interfejsie podajemy źródło.
// Zapytań jest mało: wynik dla ligi i okresu trzymamy w pamięci na kilka godzin, a równoległe prośby o to samo łączymy.
import { gameFromRow, type ProGame } from "./pro-meta";

export interface LeagueDef {
  id: string;
  label: string;
  /** pole League w tabeli Tournaments */
  league: string;
  region: string;
}

export const LEAGUES: LeagueDef[] = [
  { id: "lec", label: "LEC", league: "LoL EMEA Championship", region: "EMEA" },
  { id: "lck", label: "LCK", league: "LoL Champions Korea", region: "Korea" },
  { id: "lpl", label: "LPL", league: "Tencent LoL Pro League", region: "Chiny" },
  { id: "lcs", label: "LCS", league: "League of Legends Championship Series", region: "Ameryka Płn." },
  { id: "lcp", label: "LCP", league: "League of Legends Championship Pacific", region: "Azja i Pacyfik" },
  { id: "cblol", label: "CBLOL", league: "Circuit Brazilian League of Legends", region: "Brazylia" },
  { id: "worlds", label: "Worlds", league: "World Championship", region: "Międzynarodowe" },
  { id: "msi", label: "MSI", league: "Mid-Season Invitational", region: "Międzynarodowe" },
  { id: "rl", label: "Rift Legends", league: "Rift Legends", region: "Polska i region" },
  { id: "emea-masters", label: "EMEA Masters", league: "EMEA Masters", region: "EMEA" },
  { id: "prime", label: "Prime League", league: "Prime League 1st Division", region: "DACH" },
  { id: "lfl", label: "LFL", league: "La Ligue Française", region: "Francja" },
  { id: "superliga", label: "Superliga", league: "Liga Española de League of Legends", region: "Hiszpania" },
  { id: "nlc", label: "NLC", league: "Northern League of Legends Championship", region: "Północna Europa" },
  { id: "hitpoint", label: "Hitpoint Masters", league: "Hitpoint Masters", region: "Czechy i Słowacja" },
  { id: "tcl", label: "TCL", league: "Turkish Championship League", region: "Turcja" },
];

const API = "https://lol.fandom.com/api.php";
const PAGE = 500;
const MAX_GAMES = 2000;
const TTL_MS = 3 * 3600_000;

// Kolejność draftu z PicksAndBansS7 pod krótkimi aliasami (P1B1 = ban 1 drużyny 1 itd.), bo nazwy kolumn
// powtarzają się z ScoreboardGames.
const DRAFT_FIELDS = [1, 2].flatMap((t) => [1, 2, 3, 4, 5].flatMap((i) => [`PB.Team${t}Ban${i}=P${t}B${i}`, `PB.Team${t}Pick${i}=P${t}P${i}`, `PB.Team${t}Role${i}=P${t}R${i}`]));
const FIELDS = [
  "SG.GameId", "SG.DateTime_UTC", "SG.Tournament", "T.League", "SG.Team1", "SG.Team2", "SG.Winner",
  "SG.Team1Picks", "SG.Team2Picks", "SG.Team1Bans", "SG.Team2Bans", "SG.Patch", "PB.Team1=PBTeam1",
  ...DRAFT_FIELDS,
].join(",");

export class LeaguepediaError extends Error {}

const cache = new Map<string, { at: number; games: ProGame[] }>();
const inflight = new Map<string, Promise<ProGame[]>>();

const sqlString = (s: string) => `'${s.replace(/\\/g, "\\\\").replace(/'/g, "\\'")}'`;
const isoDay = (ms: number) => new Date(ms).toISOString().slice(0, 10);

async function cargoPage(where: string, offset: number, fetchImpl: typeof fetch): Promise<Record<string, unknown>[]> {
  const params = new URLSearchParams({
    action: "cargoquery",
    format: "json",
    tables: "ScoreboardGames=SG,Tournaments=T,PicksAndBansS7=PB",
    join_on: "SG.OverviewPage=T.OverviewPage,SG.GameId=PB.GameId",
    fields: FIELDS,
    where,
    order_by: "SG.DateTime_UTC DESC",
    limit: String(PAGE),
    offset: String(offset),
  });
  let lastErr = "";
  for (let attempt = 0; attempt < 3; attempt++) {
    try {
      const res = await fetchImpl(`${API}?${params}`, { headers: { Accept: "application/json" }, signal: AbortSignal.timeout(25_000) });
      if (!res.ok) {
        lastErr = `HTTP ${res.status}`;
      } else {
        const body = (await res.json()) as { cargoquery?: { title: Record<string, unknown> }[]; error?: { info?: string } };
        if (body.error) throw new LeaguepediaError(body.error.info ?? "błąd zapytania");
        return (body.cargoquery ?? []).map((r) => r.title);
      }
    } catch (e) {
      if (e instanceof LeaguepediaError) throw e;
      lastErr = (e as Error).message;
    }
    await new Promise((r) => setTimeout(r, 1500 * (attempt + 1)));
  }
  throw new LeaguepediaError(`Leaguepedia nie odpowiada (${lastErr}).`);
}

/** Gry ligi z ostatnich `days` dni, od najnowszych. */
export async function leagueGames(leagueId: string, days: number, fetchImpl: typeof fetch = fetch, now = Date.now()): Promise<ProGame[]> {
  const def = LEAGUES.find((l) => l.id === leagueId);
  if (!def) throw new LeaguepediaError("Nieznana liga.");
  const key = `${leagueId}:${days}`;
  const hit = cache.get(key);
  if (hit && now - hit.at < TTL_MS) return hit.games;
  const running = inflight.get(key);
  if (running) return running;

  const job = (async () => {
    const where = `T.League = ${sqlString(def.league)} AND SG.DateTime_UTC >= ${sqlString(isoDay(now - days * 86_400_000))}`;
    const games: ProGame[] = [];
    const seen = new Set<string>();
    for (let offset = 0; offset < MAX_GAMES; offset += PAGE) {
      const rows = await cargoPage(where, offset, fetchImpl);
      for (const row of rows) {
        const g = gameFromRow(row);
        if (g && !seen.has(g.id)) {
          seen.add(g.id);
          games.push(g);
        }
      }
      if (rows.length < PAGE) break;
    }
    cache.set(key, { at: Date.now(), games });
    return games;
  })();
  inflight.set(key, job);
  try {
    return await job;
  } finally {
    inflight.delete(key);
  }
}

/** Tylko do testów. */
export function clearLeaguepediaCache() {
  cache.clear();
  inflight.clear();
}
