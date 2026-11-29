// Zbiera próbkę meczów rankingowych (Solo/Duo) z oficjalnego API Riot Games do analiz statystycznych.
//
//   node --env-file=.env scripts/collect-stats.mjs
//
// Zmienne: RIOT_API_KEY (wymagana), STATS_DIR (domyślnie .local/stats), PLATFORM (euw1), CLUSTER (europe),
//          PLAYERS_PER_GROUP (45), MATCHES_PER_PLAYER (2), MAX_MATCHES (bez limitu), REQ_PER_MIN (30),
//          DAYS (14) — bierzemy tylko mecze z ostatnich DAYS dni, żeby próbka pochodziła z jednego–dwóch patchy.
//
// Działanie jest wznawialne: wszystko, co już pobrano, leży w STATS_DIR i nie jest pobierane drugi raz.
// Zapisujemy tylko pola potrzebne do statystyk — bez nazw graczy i identyfikatorów (PUUID) w wynikach.
import fs from "node:fs";
import path from "node:path";

const KEY = process.env.RIOT_API_KEY;
if (!KEY) throw new Error("Brak RIOT_API_KEY");
const DIR = path.resolve(process.env.STATS_DIR ?? ".local/stats");
const PLATFORM = process.env.PLATFORM ?? "euw1";
const CLUSTER = process.env.CLUSTER ?? "europe";
const PER_GROUP = Number(process.env.PLAYERS_PER_GROUP ?? 45);
const DAYS = Number(process.env.DAYS ?? 14);
const PER_PLAYER = Number(process.env.MATCHES_PER_PLAYER ?? 2);
const MAX_MATCHES = Number(process.env.MAX_MATCHES ?? Infinity);
// Klucz jest wspólny z działającą stroną, więc zużywamy tylko część limitu (100 zapytań / 2 min).
const INTERVAL_MS = Math.round(60_000 / Number(process.env.REQ_PER_MIN ?? 30));

fs.mkdirSync(path.join(DIR, "matches"), { recursive: true });
fs.mkdirSync(path.join(DIR, "ids"), { recursive: true });

const GROUPS = [
  { id: "BRONZE", tier: "BRONZE" },
  { id: "SILVER", tier: "SILVER" },
  { id: "GOLD", tier: "GOLD" },
  { id: "PLATINUM", tier: "PLATINUM" },
  { id: "EMERALD", tier: "EMERALD" },
  { id: "DIAMOND", tier: "DIAMOND" },
  { id: "MASTER_PLUS", tier: null },
];

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let last = 0;
let calls = 0;

async function riot(url) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const wait = last + INTERVAL_MS - Date.now();
    if (wait > 0) await sleep(wait);
    last = Date.now();
    calls++;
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

// Powtarzalna losowość, żeby ten sam plan próbki dało się odtworzyć.
function rng(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const shuffle = (arr, rand) => {
  const a = [...arr];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(rand() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
};

async function buildPlan() {
  const file = path.join(DIR, "players.json");
  if (fs.existsSync(file)) return JSON.parse(fs.readFileSync(file, "utf8"));
  const rand = rng(20261129);
  const base = `https://${PLATFORM}.api.riotgames.com/lol/league/v4`;
  const plan = [];
  for (const g of GROUPS) {
    let pool = [];
    if (g.tier) {
      for (const div of ["I", "II", "III", "IV"]) {
        const page = await riot(`${base}/entries/RANKED_SOLO_5x5/${g.tier}/${div}?page=1`);
        pool.push(...(page ?? []).filter((e) => e.puuid && !e.inactive));
      }
    } else {
      for (const l of ["challengerleagues", "grandmasterleagues", "masterleagues"]) {
        const d = await riot(`${base}/${l}/by-queue/RANKED_SOLO_5x5`);
        pool.push(...(d?.entries ?? []).filter((e) => e.puuid && !e.inactive));
      }
    }
    const picked = shuffle(pool, rand).slice(0, PER_GROUP);
    console.log(`${g.id}: pula ${pool.length}, próbka ${picked.length}`);
    plan.push(...picked.map((e) => ({ group: g.id, puuid: e.puuid })));
  }
  fs.writeFileSync(file, JSON.stringify(plan));
  return plan;
}

const trim = (m, group) => {
  const info = m.info;
  const o = (t, k) => ({ f: !!t.objectives?.[k]?.first, n: t.objectives?.[k]?.kills ?? 0 });
  return {
    id: m.metadata.matchId,
    g: group,
    v: String(info.gameVersion ?? "").split(".").slice(0, 2).join("."),
    ts: info.gameStartTimestamp ?? info.gameCreation,
    dur: info.gameDuration,
    teams: info.teams.map((t) => ({
      id: t.teamId,
      win: !!t.win,
      champion: o(t, "champion"),
      tower: o(t, "tower"),
      dragon: o(t, "dragon"),
      baron: o(t, "baron"),
      inhibitor: o(t, "inhibitor"),
      herald: o(t, "riftHerald"),
    })),
    ps: info.participants.map((p) => ({
      pos: p.teamPosition,
      team: p.teamId,
      win: !!p.win,
      champ: p.championName,
      k: p.kills,
      d: p.deaths,
      a: p.assists,
      cs: (p.totalMinionsKilled ?? 0) + (p.neutralMinionsKilled ?? 0),
      vs: p.visionScore ?? 0,
      ward: p.wardsPlaced ?? 0,
      ctl: p.visionWardsBoughtInGame ?? 0,
      dmg: p.totalDamageDealtToChampions ?? 0,
      gold: p.goldEarned ?? 0,
      cs10: p.challenges?.laneMinionsFirst10Minutes ?? null,
      kp: p.challenges?.killParticipation ?? null,
      share: p.challenges?.teamDamagePercentage ?? null,
      surr: !!p.gameEndedInEarlySurrender,
    })),
  };
};

const counts = () => {
  const c = {};
  for (const f of fs.readdirSync(path.join(DIR, "matches"))) {
    const g = JSON.parse(fs.readFileSync(path.join(DIR, "matches", f), "utf8")).g;
    c[g] = (c[g] ?? 0) + 1;
  }
  return c;
};

const plan = await buildPlan();
console.log(`Plan: ${plan.length} graczy. Odstęp między zapytaniami: ${INTERVAL_MS} ms.`);

// Gracze po kolei z każdej grupy, żeby przerwanie w dowolnym momencie dawało wyrównane grupy.
const byGroup = GROUPS.map((g) => plan.filter((p) => p.group === g.id));
const order = [];
for (let i = 0; i < PER_GROUP; i++) for (const list of byGroup) if (list[i]) order.push(list[i]);

const have = new Set(fs.readdirSync(path.join(DIR, "matches")).map((f) => f.replace(".json", "")));
let done = have.size;
const started = Date.now();

for (const [i, p] of order.entries()) {
  if (done >= MAX_MATCHES) break;
  const idsFile = path.join(DIR, "ids", `${i}.json`);
  let ids;
  if (fs.existsSync(idsFile)) ids = JSON.parse(fs.readFileSync(idsFile, "utf8"));
  else {
    const since = Math.floor(Date.now() / 1000) - DAYS * 86400;
    ids = (await riot(`https://${CLUSTER}.api.riotgames.com/lol/match/v5/matches/by-puuid/${p.puuid}/ids?queue=420&startTime=${since}&count=${PER_PLAYER + 3}`)) ?? [];
    fs.writeFileSync(idsFile, JSON.stringify(ids));
  }
  let taken = 0;
  for (const id of ids) {
    if (taken >= PER_PLAYER || done >= MAX_MATCHES) break;
    if (have.has(id)) continue;
    const m = await riot(`https://${CLUSTER}.api.riotgames.com/lol/match/v5/matches/${id}`);
    if (!m?.info) continue;
    // remaki i przerwane gry nie opisują normalnej rozgrywki
    if (m.info.gameDuration < 300 || m.info.participants.some((x) => x.gameEndedInEarlySurrender)) {
      have.add(id);
      continue;
    }
    fs.writeFileSync(path.join(DIR, "matches", `${id}.json`), JSON.stringify(trim(m, p.group)));
    have.add(id);
    taken++;
    done++;
  }
  if ((i + 1) % 10 === 0) {
    const min = ((Date.now() - started) / 60000).toFixed(1);
    console.log(`[${min} min] gracze ${i + 1}/${order.length}, mecze ${done}, zapytania ${calls}`, JSON.stringify(counts()));
  }
}
console.log("GOTOWE", done, "meczów", JSON.stringify(counts()));
