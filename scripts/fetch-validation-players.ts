// Pobiera prawdziwe historie graczy (po ostatnie 20 meczów Solo/Duo) do sprawdzenia szacowania rangi na całych profilach.
//
//   STATS_DIR=<katalog> node --env-file=.env --import tsx scripts/fetch-validation-players.ts
//
// Gracze pochodzą z planu próbki (players.json z collect-stats.mjs), a mecze, które weszły do zbioru uczącego,
// są pomijane. W wyniku (STATS_DIR/validation.json) są tylko dane meczowe w formacie silnika i grupa rangi —
// bez nicków i identyfikatorów graczy.
import fs from "node:fs";
import path from "node:path";
import { toMatchDataV2 } from "../artifacts/api-server/src/lib/match-data-v2";

const KEY = process.env.RIOT_API_KEY;
if (!KEY) throw new Error("Brak RIOT_API_KEY");
const DIR = path.resolve(process.env.STATS_DIR ?? ".local/stats");
const PER_GROUP = Number(process.env.VALIDATION_PER_GROUP ?? 4);
const GAMES = 20;
const INTERVAL_MS = Math.round(60_000 / Number(process.env.REQ_PER_MIN ?? 30));
const GROUPS = ["BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER_PLUS"];

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
let last = 0;
async function riot(url: string): Promise<any> {
  for (let attempt = 0; attempt < 5; attempt++) {
    const wait = last + INTERVAL_MS - Date.now();
    if (wait > 0) await sleep(wait);
    last = Date.now();
    let res: Response;
    try { res = await fetch(url, { headers: { "X-Riot-Token": KEY! } }); } catch { await sleep(2000 * (attempt + 1)); continue; }
    if (res.ok) return res.json();
    if (res.status === 404) return null;
    if (res.status === 429) { const s = Number(res.headers.get("retry-after") ?? 10); console.log(`429 — czekam ${s + 5}s`); await sleep((s + 5) * 1000); last = Date.now(); continue; }
    if (res.status === 401 || res.status === 403) throw new Error(`Klucz odrzucony (${res.status})`);
    await sleep(2000 * (attempt + 1));
  }
  return null;
}

const training = new Set(fs.readdirSync(path.join(DIR, "matches")).map((f) => f.replace(".json", "")));
const plan: { group: string; puuid: string }[] = JSON.parse(fs.readFileSync(path.join(DIR, "players.json"), "utf8"));
const outFile = path.join(DIR, "validation.json");
const result: { group: string; games: unknown[] }[] = fs.existsSync(outFile) ? JSON.parse(fs.readFileSync(outFile, "utf8")) : [];

for (const group of GROUPS) {
  let have = result.filter((r) => r.group === group).length;
  // od końca planu: te osoby są najmniej związane z początkiem próbki uczącej
  for (const cand of plan.filter((p) => p.group === group).reverse()) {
    if (have >= PER_GROUP) break;
    const ids: string[] = (await riot(`https://europe.api.riotgames.com/lol/match/v5/matches/by-puuid/${cand.puuid}/ids?queue=420&count=${GAMES + 6}`)) ?? [];
    const fresh = ids.filter((id) => !training.has(id)).slice(0, GAMES);
    if (fresh.length < 18) continue; // za mało gier na pełny profil
    const games: unknown[] = [];
    for (const id of fresh) {
      const m = await riot(`https://europe.api.riotgames.com/lol/match/v5/matches/${id}`);
      const g = m ? toMatchDataV2(m, cand.puuid, id) : null;
      if (g) games.push(g);
    }
    if (games.length < 18) continue;
    result.push({ group, games });
    have++;
    fs.writeFileSync(outFile, JSON.stringify(result));
    console.log(`${group}: gracz ${have}/${PER_GROUP}, ${games.length} gier`);
  }
}
console.log("GOTOWE", result.length, "graczy");
