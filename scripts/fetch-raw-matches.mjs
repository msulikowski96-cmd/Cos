// Pobiera pełne dane meczów, których identyfikatory zebrał collect-stats.mjs, do kalibracji silnika profilu.
//
//   node --env-file=.env scripts/fetch-raw-matches.mjs
//
// Zmienne: RIOT_API_KEY, STATS_DIR (katalog z matches/ z collect-stats), CLUSTER (europe), REQ_PER_MIN (30).
// Surowe mecze trafiają do STATS_DIR/raw/ i zostają tylko lokalnie (zawierają identyfikatory graczy).
import fs from "node:fs";
import path from "node:path";

const KEY = process.env.RIOT_API_KEY;
if (!KEY) throw new Error("Brak RIOT_API_KEY");
const DIR = path.resolve(process.env.STATS_DIR ?? ".local/stats");
const CLUSTER = process.env.CLUSTER ?? "europe";
const INTERVAL_MS = Math.round(60_000 / Number(process.env.REQ_PER_MIN ?? 30));

fs.mkdirSync(path.join(DIR, "raw"), { recursive: true });
const ids = fs.readdirSync(path.join(DIR, "matches")).map((f) => f.replace(".json", ""));
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let last = 0;

async function riot(url) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const wait = last + INTERVAL_MS - Date.now();
    if (wait > 0) await sleep(wait);
    last = Date.now();
    let res;
    try {
      res = await fetch(url, { headers: { "X-Riot-Token": KEY } });
    } catch {
      await sleep(2000 * (attempt + 1));
      continue;
    }
    if (res.ok) return res.json();
    if (res.status === 404) return null;
    if (res.status === 429) {
      const s = Number(res.headers.get("retry-after") ?? 10);
      console.log(`429 — czekam ${s + 5}s`);
      await sleep((s + 5) * 1000);
      last = Date.now();
      continue;
    }
    if (res.status === 401 || res.status === 403) throw new Error(`Klucz odrzucony (${res.status}) — przerywam`);
    await sleep(2000 * (attempt + 1));
  }
  return null;
}

let done = 0;
const started = Date.now();
for (const id of ids) {
  const out = path.join(DIR, "raw", `${id}.json`);
  if (fs.existsSync(out)) {
    done++;
    continue;
  }
  const m = await riot(`https://${CLUSTER}.api.riotgames.com/lol/match/v5/matches/${id}`);
  if (m?.info) fs.writeFileSync(out, JSON.stringify(m));
  done++;
  if (done % 25 === 0) console.log(`[${((Date.now() - started) / 60000).toFixed(1)} min] ${done}/${ids.length}`);
}
console.log("GOTOWE", fs.readdirSync(path.join(DIR, "raw")).length, "meczów");
