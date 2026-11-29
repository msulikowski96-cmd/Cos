// Zbieranie meczów do tier listy w tle: po kolei serwery (EUW, EUNE) i rangi (Iron … Master+), po kilka gier
// losowego gracza z danej rangi. Tempo jest stałe i niskie, żeby nie zabierać limitu klucza Riot reszcie strony;
// gdy ktoś korzysta ze Strefy trenera albo Riot zwróci 429, zbieranie robi przerwę.
import { CHAMP_ID_BY_KEY } from "@workspace/draft-core";
import { RANK_GROUPS, tierMatchFromRaw, type RankGroup } from "./aggregate";
import { knownIds, prune, saveMatch } from "./store";
import { teamRiotRecentlyUsed } from "../team/riot";

const CLUSTER: Record<string, string> = { euw1: "europe", eun1: "europe", tr1: "europe", ru: "europe", na1: "americas", kr: "asia" };
const DIVISIONS = ["I", "II", "III", "IV"];

export interface CollectorStatus {
  running: boolean;
  startedAt: number | null;
  requests: number;
  saved: number;
  skipped: number;
  errors: number;
  lastError: string | null;
  pausedUntil: number | null;
  rpm: number;
  platforms: string[];
}

const status: CollectorStatus = { running: false, startedAt: null, requests: 0, saved: 0, skipped: 0, errors: 0, lastError: null, pausedUntil: null, rpm: 0, platforms: [] };
export const collectorStatus = (): CollectorStatus => ({ ...status });

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
const key = () => process.env.RIOT_API_KEY?.trim() ?? "";

class RateLimited extends Error {}

let interval = 4000;
let last = 0;
async function riot<T>(url: string): Promise<T | null> {
  // przerwa, gdy trener właśnie wczytuje graczy — jego zapytania są ważniejsze
  while (teamRiotRecentlyUsed(90_000)) await sleep(15_000);
  const wait = last + interval - Date.now();
  if (wait > 0) await sleep(wait);
  last = Date.now();
  status.requests++;
  const res = await fetch(url, { headers: { "X-Riot-Token": key() }, signal: AbortSignal.timeout(15_000) });
  if (res.status === 429) throw new RateLimited(`429 (Retry-After ${res.headers.get("retry-after") ?? "?"})`);
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return (await res.json()) as T;
}

const ladderCache = new Map<string, { at: number; puuids: string[] }>();
async function playersOf(platform: string, group: RankGroup): Promise<string[]> {
  const page = group === "MASTER_PLUS" ? 1 : 1 + Math.floor(Math.random() * 3);
  const division = DIVISIONS[Math.floor(Math.random() * DIVISIONS.length)]!;
  const k = `${platform}:${group}:${division}:${page}`;
  const hit = ladderCache.get(k);
  if (hit && Date.now() - hit.at < 3600_000) return hit.puuids;
  let puuids: string[] = [];
  if (group === "MASTER_PLUS") {
    const r = await riot<{ entries?: { puuid?: string }[] }>(`https://${platform}.api.riotgames.com/lol/league/v4/masterleagues/by-queue/RANKED_SOLO_5x5`);
    puuids = (r?.entries ?? []).map((e) => e.puuid).filter((p): p is string => !!p);
  } else {
    const r = await riot<{ puuid?: string }[]>(`https://${platform}.api.riotgames.com/lol/league/v4/entries/RANKED_SOLO_5x5/${group}/${division}?page=${page}`);
    puuids = (r ?? []).map((e) => e.puuid).filter((p): p is string => !!p);
  }
  ladderCache.set(k, { at: Date.now(), puuids });
  return puuids;
}

const recentPlayers = new Set<string>();

async function cycle(platform: string, group: RankGroup, perPlayer: number) {
  const players = (await playersOf(platform, group)).filter((p) => !recentPlayers.has(p));
  if (!players.length) return;
  const puuid = players[Math.floor(Math.random() * players.length)]!;
  recentPlayers.add(puuid);
  if (recentPlayers.size > 5000) recentPlayers.delete(recentPlayers.values().next().value!);
  const cluster = CLUSTER[platform] ?? "europe";
  const since = Math.floor((Date.now() - 7 * 86_400_000) / 1000);
  const ids = (await riot<string[]>(`https://${cluster}.api.riotgames.com/lol/match/v5/matches/by-puuid/${puuid}/ids?queue=420&count=${perPlayer}&startTime=${since}`)) ?? [];
  const known = await knownIds(ids);
  for (const id of ids) {
    if (known.has(id)) {
      status.skipped++;
      continue;
    }
    const raw = await riot<unknown>(`https://${cluster}.api.riotgames.com/lol/match/v5/matches/${id}`);
    const m = raw ? tierMatchFromRaw(id, raw, group, CHAMP_ID_BY_KEY) : null;
    if (!m) {
      status.skipped++;
      continue;
    }
    await saveMatch(m);
    status.saved++;
  }
}

/**
 * Uruchamia zbieranie (raz na proces). Zmienne:
 *   TIER_COLLECTOR      "off" wyłącza; bez bazy PostgreSQL działa tylko z "on"
 *   TIER_COLLECTOR_RPM  zapytań na minutę (domyślnie 15)
 *   TIER_PLATFORMS      serwery, np. "euw1,eun1" (domyślnie)
 */
export function startTierCollector(opts: { hasDatabase: boolean; log: (msg: string) => void }) {
  const mode = (process.env.TIER_COLLECTOR ?? "").toLowerCase();
  if (status.running || !key() || mode === "off" || (!opts.hasDatabase && mode !== "on")) return false;
  const rpm = Math.min(Math.max(Number(process.env.TIER_COLLECTOR_RPM) || 15, 1), 120);
  interval = Math.round(60_000 / rpm);
  const platforms = (process.env.TIER_PLATFORMS ?? "euw1,eun1").split(",").map((s) => s.trim().toLowerCase()).filter((p) => CLUSTER[p]);
  Object.assign(status, { running: true, startedAt: Date.now(), rpm, platforms });
  opts.log(`[tier] zbieranie meczów: ${platforms.join(", ")}, ${rpm} zapytań/min`);

  (async () => {
    let i = 0;
    let sincePrune = 0;
    for (;;) {
      const platform = platforms[i % platforms.length]!;
      const group = RANK_GROUPS[Math.floor(i / platforms.length) % RANK_GROUPS.length]!;
      i++;
      try {
        await cycle(platform, group, 6);
        if (++sincePrune >= 200) {
          sincePrune = 0;
          await prune();
        }
      } catch (e) {
        status.errors++;
        status.lastError = (e as Error).message;
        // 429 albo błąd klucza: dłuższa przerwa, żeby nie przeszkadzać stronie
        const pause = e instanceof RateLimited ? 5 * 60_000 : /HTTP 40[13]/.test(status.lastError) ? 30 * 60_000 : 60_000;
        status.pausedUntil = Date.now() + pause;
        await sleep(pause);
        status.pausedUntil = null;
      }
    }
  })();
  return true;
}
