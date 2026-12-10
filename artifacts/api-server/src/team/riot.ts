// Klient API Riot dla Strefy trenera: własny budżet zapytań (żeby wczytanie całego składu nie wyczerpało
// limitu klucza dla reszty strony), cache kont i skrócone mecze w pamięci.
import { PLATFORMS, RiotError } from "../draft/riot";
import { compactMatch, type CompactMatch } from "./compact";

export { PLATFORMS, RiotError };

const key = () => process.env.RIOT_API_KEY?.trim() ?? "";
export const teamRiotEnabled = () => key().length > 0;

/**
 * Budżet w formacie "liczba/sekundy,liczba/sekundy". Domyślnie mieści się w kluczu deweloperskim
 * (20/1 s, 100/120 s) z zapasem dla reszty strony. Z kluczem produkcyjnym ustaw TEAM_RIOT_BUDGET wyżej.
 */
function parseBudget(raw: string | undefined): { max: number; ms: number }[] {
  const parsed = (raw ?? "")
    .split(",")
    .map((p) => p.trim().split("/").map(Number))
    .filter(([n, s]) => Number.isFinite(n) && Number.isFinite(s) && n! > 0 && s! > 0)
    .map(([n, s]) => ({ max: n!, ms: s! * 1000 }));
  return parsed.length ? parsed : [{ max: 15, ms: 1000 }, { max: 70, ms: 120_000 }];
}

const windows = parseBudget(process.env.TEAM_RIOT_BUDGET);
const sent: number[] = [];
let chain: Promise<void> = Promise.resolve();

/** Czeka, aż zapytanie zmieści się w budżecie. Kolejka jest jedna, więc zapytania idą po kolei. */
function slot(): Promise<void> {
  const next = chain.then(async () => {
    for (;;) {
      const now = Date.now();
      const longest = Math.max(...windows.map((w) => w.ms));
      while (sent.length && now - sent[0]! > longest) sent.shift();
      const wait = Math.max(
        0,
        ...windows.map((w) => {
          const inWindow = sent.filter((t) => now - t < w.ms);
          return inWindow.length < w.max ? 0 : inWindow[inWindow.length - w.max]! + w.ms - now + 5;
        }),
      );
      if (wait <= 0) {
        sent.push(now);
        return;
      }
      await new Promise((r) => setTimeout(r, wait));
    }
  });
  chain = next.catch(() => undefined);
  return next;
}

/** Ile sekund trzeba by czekać na N zapytań przy obecnym budżecie (do komunikatu dla użytkownika). */
export function budgetHint(requests: number): number {
  const w = windows.reduce((a, b) => (b.ms / b.max > a.ms / a.max ? b : a));
  return Math.ceil(Math.max(0, requests - w.max) * (w.ms / w.max) / 1000);
}

const cache = new Map<string, { at: number; ttl: number; value: unknown }>();
function remember<T>(k: string, ttl: number, value: T): T {
  if (cache.size > 4000) {
    const now = Date.now();
    for (const [ck, v] of cache) if (now - v.at > v.ttl) cache.delete(ck);
    if (cache.size > 4000) cache.delete(cache.keys().next().value!);
  }
  cache.set(k, { at: Date.now(), ttl, value });
  return value;
}

let lastUsed = 0;
/** Czy Strefa trenera pytała Riot w ostatnim czasie (zbieranie do tier listy wtedy czeka). */
export const teamRiotRecentlyUsed = (ms: number) => Date.now() - lastUsed < ms;

async function get<T>(url: string, ttlMs: number, allow404 = false): Promise<T | null> {
  const hit = cache.get(url);
  if (hit && Date.now() - hit.at < hit.ttl) return hit.value as T | null;
  lastUsed = Date.now();
  for (let attempt = 0; attempt < 3; attempt++) {
    await slot();
    let res: Response;
    try {
      res = await fetch(url, { headers: { "X-Riot-Token": key() }, signal: AbortSignal.timeout(15_000) });
    } catch {
      continue;
    }
    if (res.ok) return remember(url, ttlMs, (await res.json()) as T);
    if (res.status === 404) {
      if (allow404) return remember(url, Math.min(ttlMs, 60_000), null);
      throw new RiotError("Nie znaleziono gracza o tym Riot ID w tym regionie.", 404);
    }
    if (res.status === 429 && attempt < 2) {
      const wait = Math.min(Number(res.headers.get("Retry-After") ?? 2) * 1000, 15_000);
      await new Promise((r) => setTimeout(r, Math.max(wait, 1000)));
      continue;
    }
    if (res.status === 401 || res.status === 403) throw new RiotError("Klucz API Riot jest nieprawidłowy albo wygasł.", 503);
    if (res.status === 429) throw new RiotError("Za dużo zapytań do API Riot. Spróbuj za chwilę.", 429);
    if (res.status >= 500 && attempt < 2) continue;
    throw new RiotError(`API Riot zwróciło błąd ${res.status}.`, 502);
  }
  throw new RiotError("API Riot nie odpowiada.", 502);
}

const clusterOf = (platform: string) => PLATFORMS[platform]?.cluster ?? "europe";

export interface Account {
  puuid: string;
  gameName: string;
  tagLine: string;
}

export async function account(platform: string, gameName: string, tagLine: string): Promise<Account> {
  const a = await get<Account>(
    `https://${clusterOf(platform)}.api.riotgames.com/riot/account/v1/accounts/by-riot-id/${encodeURIComponent(gameName)}/${encodeURIComponent(tagLine)}`,
    6 * 3600_000,
  );
  return a!;
}

/** Serwer, na którym gracz naprawdę gra (np. wybrano EUNE, a gra na EUW). */
export async function activePlatform(platform: string, puuid: string): Promise<string> {
  const cluster = clusterOf(platform) === "sea" ? "asia" : clusterOf(platform);
  try {
    const r = await get<{ region?: string }>(`https://${cluster}.api.riotgames.com/riot/account/v1/region/by-game/lol/by-puuid/${puuid}`, 6 * 3600_000, true);
    const region = r?.region?.toLowerCase();
    return region && PLATFORMS[region] ? region : platform;
  } catch {
    return platform;
  }
}

export interface LeagueEntry {
  queueType: string;
  tier: string;
  rank: string;
  leaguePoints: number;
  wins: number;
  losses: number;
}

export async function leagueEntries(platform: string, puuid: string): Promise<LeagueEntry[]> {
  return (await get<LeagueEntry[]>(`https://${platform}.api.riotgames.com/lol/league/v4/entries/by-puuid/${puuid}`, 20 * 60_000, true)) ?? [];
}

export interface MasteryEntry {
  championId: number;
  championLevel: number;
  championPoints: number;
  lastPlayTime: number;
}

export async function mastery(platform: string, puuid: string, count = 30): Promise<MasteryEntry[]> {
  return (await get<MasteryEntry[]>(`https://${platform}.api.riotgames.com/lol/champion-mastery/v4/champion-masteries/by-puuid/${puuid}/top?count=${count}`, 60 * 60_000, true)) ?? [];
}

/** Ostatnie mecze rankingowe (Solo/Duo i Flex). */
export async function rankedMatchIds(platform: string, puuid: string, count: number): Promise<string[]> {
  return (
    (await get<string[]>(`https://${clusterOf(platform)}.api.riotgames.com/lol/match/v5/matches/by-puuid/${puuid}/ids?type=ranked&count=${count}`, 10 * 60_000, true)) ?? []
  );
}

/** Mecze się nie zmieniają, więc trzymamy je długo, ale tylko w skróconej postaci (kilka KB zamiast ~50). */
const matches = new Map<string, CompactMatch | null>();
export async function match(platform: string, matchId: string): Promise<CompactMatch | null> {
  if (matches.has(matchId)) return matches.get(matchId)!;
  const raw = await get<any>(`https://${clusterOf(platform)}.api.riotgames.com/lol/match/v5/matches/${matchId}`, 60_000, true);
  cache.delete(`https://${clusterOf(platform)}.api.riotgames.com/lol/match/v5/matches/${matchId}`);
  const compact = raw ? compactMatch(matchId, raw) : null;
  if (matches.size > 6000) matches.delete(matches.keys().next().value!);
  matches.set(matchId, compact);
  return compact;
}
