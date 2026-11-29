// Kalibracja silnika profilu (analysis-engine-v2) na prawdziwych meczach.
//
//   STATS_DIR=<katalog> npx tsx scripts/calibrate-profile.ts <faza>
//
// Fazy:
//   baseline — mierzy silnik w obecnym stanie na prawdziwych meczach (nic nie zapisuje)
//   inline   — porównuje stałe wpisane na sztywno w silniku z danymi (diagnostyka)
//   model    — liczy cele ról, średnie rangi i model szacowania rangi (z walidacją na meczach, których model
//              nie widział przy uczeniu) i zapisuje profile-benchmarks.generated.ts
//   report   — mierzy gotowy silnik na tych samych danych
//   validate — sprawdza szacowanie rangi na pełnych profilach prawdziwych graczy spoza próbki (fetch-validation-players.ts)
//
// Dane: STATS_DIR/raw/<matchId>.json (fetch-raw-matches.mjs) i STATS_DIR/matches/<matchId>.json (grupa rangi).
// Każda ranga liczy się w statystykach tak samo (wagi), bo Master+ jest w próbce nadreprezentowany.
import fs from "node:fs";
import path from "node:path";
import { computeIndependentAnalysisV2, derive, type DerivedMatch } from "../artifacts/api-server/src/lib/analysis-engine-v2";
import { toMatchDataV2 } from "../artifacts/api-server/src/lib/match-data-v2";
import { estimateRank, RANK_MODEL } from "../artifacts/api-server/src/lib/profile-benchmarks";
import { rankFeatures, RANK_FEATURES } from "../artifacts/api-server/src/lib/rank-features";

const DIR = path.resolve(process.env.STATS_DIR ?? ".local/stats");
const OUT = path.resolve("artifacts/api-server/src/lib/profile-benchmarks.generated.ts");
const GROUPS = ["BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER_PLUS"] as const;
const ROLES = ["TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY"] as const;
type Group = (typeof GROUPS)[number];
type Role = (typeof ROLES)[number];
// numer rangi w aplikacji: IRON 0, BRONZE 1, … MASTER 7 (Master+ w próbce to MASTER)
const TIERS = ["IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER"];

interface P { g: Group; gi: number; role: Role; match: string; d: DerivedMatch }

function load(): P[] {
  const out: P[] = [];
  for (const f of fs.readdirSync(path.join(DIR, "raw")).sort()) {
    const id = f.replace(".json", "");
    const raw = JSON.parse(fs.readFileSync(path.join(DIR, "raw", f), "utf8"));
    const g = JSON.parse(fs.readFileSync(path.join(DIR, "matches", f), "utf8")).g as Group;
    for (const p of raw.info.participants) {
      const m = toMatchDataV2(raw, p.puuid, id);
      if (!m || m.wasAfk || m.gameDuration <= 300) continue; // te same filtry, które stosuje silnik
      const role = m.teamPosition as Role;
      if (!ROLES.includes(role)) continue;
      out.push({ g, gi: GROUPS.indexOf(g), role, match: id, d: derive(m) });
    }
  }
  return out;
}

// --- statystyka ---
function rng(seed: number) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const mean = (a: number[]) => (a.length ? a.reduce((s, x) => s + x, 0) / a.length : 0);
const sd = (a: number[]) => { const m = mean(a); return Math.sqrt(mean(a.map((x) => (x - m) ** 2))); };
function wquant(items: { v: number; w: number }[], q: number) {
  const s = [...items].sort((a, b) => a.v - b.v);
  const total = s.reduce((t, i) => t + i.w, 0);
  let cum = 0;
  const pts = s.map((i) => ({ v: i.v, p: (cum += i.w) / total - i.w / total / 2 }));
  if (q <= pts[0]!.p) return pts[0]!.v;
  if (q >= pts.at(-1)!.p) return pts.at(-1)!.v;
  const k = pts.findIndex((x) => x.p >= q);
  const lo = pts[k - 1]!, hi = pts[k]!;
  return lo.v + ((hi.v - lo.v) * (q - lo.p)) / (hi.p - lo.p);
}
const r2 = (x: number) => Math.round(x * 100) / 100;
const groupCounts = (ps: P[]) => { const c = new Map<Group, number>(); ps.forEach((p) => c.set(p.g, (c.get(p.g) ?? 0) + 1)); return c; };
/** Każda ranga liczy się tak samo; wagi sumują się do liczby wpisów. */
function equalGroupWeights(ps: P[]) { const n = groupCounts(ps); const G = n.size; return ps.map((p) => ps.length / (G * n.get(p.g)!)); }

// --- cele ról i średnie rangi ---
const METRICS = ["kda", "csPerMin", "damagePerMin", "damageShare", "kp", "visionPerMin", "goldPerMin", "deathsPer10", "wardScorePer10", "objectiveActions", "lanePressure"] as const;
type Metric = (typeof METRICS)[number];
const val = (d: DerivedMatch, m: Metric) => d[m] as number;
const multi = (d: DerivedMatch) => d.source.doubleKills + d.source.tripleKills * 2 + d.source.quadraKills * 4 + d.source.pentaKills * 7;
const soloImpact = (d: DerivedMatch) => d.source.soloKills + multi(d) * 0.35;
const assistsPer10 = (d: DerivedMatch) => (d.source.assists / d.minutes) * 10;

/** Cel roli = górna ćwiartka graczy tej roli; przy metrykach „im mniej, tym lepiej” — najlepsza ćwiartka. */
function targetsFor(role: Role, ps: P[]) {
  const rp = ps.filter((p) => p.role === role);
  const w = equalGroupWeights(rp);
  const q = (f: (p: P) => number, quantile: number) => wquant(rp.map((p, i) => ({ v: f(p), w: w[i]! })), quantile);
  const t: Record<string, number> = {};
  for (const m of METRICS) t[m] = q((p) => val(p.d, m), m === "deathsPer10" ? 0.25 : 0.75);
  return {
    kda: r2(t.kda!), csPerMin: r2(t.csPerMin!), damagePerMin: Math.round(t.damagePerMin!), damageShare: r2(t.damageShare!), killParticipation: r2(t.kp!),
    visionPerMin: r2(t.visionPerMin!), goldPerMin: Math.round(t.goldPerMin!), deathsPer10: r2(t.deathsPer10!), wardScorePer10: r2(t.wardScorePer10!),
    objectiveActions: r2(t.objectiveActions!), lanePressure: r2(t.lanePressure!),
    assistsPer10: r2(q((p) => assistsPer10(p.d), 0.75)), soloImpact: r2(q((p) => soloImpact(p.d), 0.75)), timeDeadPct: r2(q((p) => p.d.timeDeadPct, 0.25)),
  };
}

function skillshotTarget(ps: P[]) {
  const sk = ps.filter((p) => p.d.source.skillshotsLanded + p.d.source.skillshotsDodged > 0);
  const w = equalGroupWeights(sk);
  return r2(wquant(sk.map((p, i) => ({ v: (p.d.source.skillshotsLanded / (p.d.source.skillshotsLanded + p.d.source.skillshotsDodged)) * 100, w: w[i]! })), 0.75));
}

/**
 * Średnia z meczów dla roli i rangi z trend-linii przez wszystkie rangi (regresja liniowa z równymi wagami rang).
 * Średnia KDA czy KP z kilkudziesięciu graczy na komórkę jest za szumna, a metryki zmieniają się z rangą mniej więcej liniowo.
 */
function tierMeans(role: Role, ps: P[]) {
  const rp = ps.filter((p) => p.role === role);
  const w = equalGroupWeights(rp);
  const W = w.reduce((t, x) => t + x, 0);
  const xs = rp.map((p) => p.gi);
  const xbar = rp.reduce((t, p, i) => t + w[i]! * p.gi, 0) / W;
  const sxx = rp.reduce((t, p, i) => t + w[i]! * (p.gi - xbar) ** 2, 0);
  const trend = (f: (p: P) => number) => {
    const ybar = rp.reduce((t, p, i) => t + w[i]! * f(p), 0) / W;
    const slope = rp.reduce((t, p, i) => t + w[i]! * (p.gi - xbar) * (f(p) - ybar), 0) / sxx;
    return (gi: number) => ybar + slope * (gi - xbar);
  };
  void xs;
  const fits = {
    kda: trend((p) => p.d.kda), csPerMin: trend((p) => p.d.csPerMin), visionPerMin: trend((p) => p.d.visionPerMin),
    damagePerMin: trend((p) => p.d.damagePerMin), killParticipation: trend((p) => p.d.kp), deathsPer10: trend((p) => p.d.deathsPer10),
  };
  const out: Record<string, Record<string, number>> = {};
  for (const [gi, g] of GROUPS.entries()) {
    out[g] = { kda: r2(fits.kda(gi)), csPerMin: r2(fits.csPerMin(gi)), visionPerMin: r2(fits.visionPerMin(gi)), damagePerMin: Math.round(fits.damagePerMin(gi)), killParticipation: Math.round(fits.killParticipation(gi) * 10) / 10, deathsPer10: r2(fits.deathsPer10(gi)) };
  }
  return out;
}

// --- model szacowania rangi: regresja grzbietowa na cechach gry, osobno dla roli ---
interface Row { x: number[]; y: number; w: number; match: string; g: Group }
interface Model { mu: number[]; sd: number[]; coef: number[]; intercept: number }

function solve(A: number[][], b: number[]): number[] {
  const n = b.length;
  const M = A.map((row, i) => [...row, b[i]!]);
  for (let c = 0; c < n; c++) {
    let piv = c;
    for (let r = c + 1; r < n; r++) if (Math.abs(M[r]![c]!) > Math.abs(M[piv]![c]!)) piv = r;
    [M[c], M[piv]] = [M[piv]!, M[c]!];
    for (let r = c + 1; r < n; r++) {
      const f = M[r]![c]! / M[c]![c]!;
      for (let k = c; k <= n; k++) M[r]![k]! -= f * M[c]![k]!;
    }
  }
  const x = new Array<number>(n).fill(0);
  for (let r = n - 1; r >= 0; r--) {
    let s = M[r]![n]!;
    for (let k = r + 1; k < n; k++) s -= M[r]![k]! * x[k]!;
    x[r] = s / M[r]![r]!;
  }
  return x;
}

function fit(rows: Row[], lambda: number): Model {
  const k = rows[0]!.x.length;
  const W = rows.reduce((t, r) => t + r.w, 0);
  const mu = Array.from({ length: k }, (_, j) => rows.reduce((t, r) => t + r.w * r.x[j]!, 0) / W);
  const sdv = Array.from({ length: k }, (_, j) => Math.max(Math.sqrt(rows.reduce((t, r) => t + r.w * (r.x[j]! - mu[j]!) ** 2, 0) / W), 1e-9));
  const ybar = rows.reduce((t, r) => t + r.w * r.y, 0) / W;
  const A = Array.from({ length: k }, (_, i) => Array.from({ length: k }, (_, j) => (i === j ? lambda : 0)));
  const b = new Array<number>(k).fill(0);
  for (const r of rows) {
    const z = r.x.map((v, j) => (v - mu[j]!) / sdv[j]!);
    for (let i = 0; i < k; i++) {
      b[i]! += r.w * z[i]! * (r.y - ybar);
      for (let j = 0; j < k; j++) A[i]![j]! += r.w * z[i]! * z[j]!;
    }
  }
  return { mu, sd: sdv, coef: solve(A, b), intercept: ybar };
}
const predict = (m: Model, x: number[]) => m.intercept + x.reduce((t, v, j) => t + (m.coef[j]! * (v - m.mu[j]!)) / m.sd[j]!, 0);

function rowsFor(role: Role, ps: P[]): Row[] {
  const rp = ps.filter((p) => p.role === role);
  const w = equalGroupWeights(rp);
  return rp.map((p, i) => ({ x: rankFeatures(p.d), y: p.gi + 1, w: w[i]!, match: p.match, g: p.g }));
}

/** Walidacja krzyżowa po meczach (wszystkich 10 graczy z meczu trafia do jednego zbioru): zwraca przewidywania „spoza uczenia”. */
function crossValidate(rows: Row[], lambda: number, folds: number, seed: number) {
  const ids = [...new Set(rows.map((r) => r.match))];
  const rand = rng(seed);
  for (let i = ids.length - 1; i > 0; i--) { const j = Math.floor(rand() * (i + 1)); [ids[i], ids[j]] = [ids[j]!, ids[i]!]; }
  const foldOf = new Map(ids.map((id, i) => [id, i % folds]));
  const oof = new Array<number>(rows.length).fill(0);
  for (let f = 0; f < folds; f++) {
    const train = rows.filter((r) => foldOf.get(r.match) !== f);
    const model = fit(train, lambda);
    rows.forEach((r, i) => { if (foldOf.get(r.match) === f) oof[i] = predict(model, r.x); });
  }
  return oof;
}
const wmse = (rows: Row[], pred: number[]) => rows.reduce((t, r, i) => t + r.w * (r.y - pred[i]!) ** 2, 0) / rows.reduce((t, r) => t + r.w, 0);

function pav(y: number[]) { // regresja monotoniczna (rosnąca)
  const out: { sum: number; n: number }[] = [];
  for (const v of y) {
    out.push({ sum: v, n: 1 });
    while (out.length > 1 && out.at(-2)!.sum / out.at(-2)!.n > out.at(-1)!.sum / out.at(-1)!.n) {
      const b2 = out.pop()!, b1 = out.pop()!;
      out.push({ sum: b1.sum + b2.sum, n: b1.n + b2.n });
    }
  }
  return out.flatMap((b) => Array(b.n).fill(b.sum / b.n) as number[]);
}

function buildRankModel(ps: P[]) {
  const roles: Record<string, Model & { lambda: number; gameR2: number }> = {};
  const oofByRole: Record<string, { rows: Row[]; oof: number[] }> = {};
  console.log("\nModel szacowania rangi — walidacja na meczach spoza uczenia (5 części):");
  for (const role of ROLES) {
    const rows = rowsFor(role, ps);
    const W = rows.reduce((t, r) => t + r.w, 0);
    const ybar = rows.reduce((t, r) => t + r.w * r.y, 0) / W;
    const base = rows.reduce((t, r) => t + r.w * (r.y - ybar) ** 2, 0) / W;
    let best = { lambda: 0, mse: Infinity };
    for (const lambda of [3, 30, 100, 300, 1000, 3000]) {
      const mse = wmse(rows, crossValidate(rows, lambda, 5, 777));
      if (mse < best.mse) best = { lambda, mse };
    }
    const oof = crossValidate(rows, best.lambda, 5, 777);
    const gameR2 = 1 - best.mse / base;
    const model = fit(rows, best.lambda);
    roles[role] = { ...model, lambda: best.lambda, gameR2: Math.round(gameR2 * 1000) / 1000 };
    oofByRole[role] = { rows, oof };
    console.log(`  ${role.padEnd(8)} λ=${String(best.lambda).padEnd(5)} R² pojedynczej gry (poza uczeniem): ${gameR2.toFixed(3)}`);
  }
  // profile 20 gier: średnia z przewidywań spoza uczenia, losowanie z tej samej rangi i roli
  const rand = rng(20261130);
  const profiles: { g: Group; role: Role; idx: number }[] = [];
  for (const role of ROLES) {
    const { rows, oof } = oofByRole[role]!;
    for (const g of GROUPS) {
      const idxs = rows.map((r, i) => (r.g === g ? i : -1)).filter((i) => i >= 0);
      if (idxs.length < 20) continue;
      for (let b = 0; b < 400; b++) {
        let s = 0;
        for (let k = 0; k < 20; k++) s += oof[idxs[Math.floor(rand() * idxs.length)]!]!;
        profiles.push({ g, role, idx: s / 20 });
      }
    }
  }
  const groupMeans = GROUPS.map((g) => mean(profiles.filter((p) => p.g === g).map((p) => p.idx)));
  const mono = pav(groupMeans);
  const mids = mono.slice(1).map((m, i) => (m + mono[i]!) / 2);
  const ironCut = mono[0]! - (mono[1]! - mono[0]!) / 2; // Iron: brak danych, symetryczna ekstrapolacja
  const cutValues = [ironCut, ...mids]; // dolne granice: BRONZE, SILVER, GOLD, PLATINUM, EMERALD, DIAMOND, MASTER
  const names = TIERS.slice(1);
  const cuts: [number, string][] = names.map((n, i) => [Math.round(cutValues[i]! * 1000) / 1000, n]);
  cuts.reverse();
  cuts.push([-99, "IRON"]);
  const classify = (idx: number) => TIERS.indexOf(cuts.find(([min]) => idx >= min)![1]);

  let exact = 0, within1 = 0, abs = 0, total = 0;
  const lines: string[] = [];
  for (const [gi, g] of GROUPS.entries()) {
    const truth = gi + 1;
    const ps2 = profiles.filter((p) => p.g === g);
    const dist: Record<string, number> = {};
    for (const p of ps2) {
      const e = classify(p.idx), d = e - truth;
      dist[TIERS[e]!] = (dist[TIERS[e]!] ?? 0) + 1;
      total++; abs += Math.abs(d); if (d === 0) exact++; if (Math.abs(d) <= 1) within1++;
    }
    lines.push(`  ${g.padEnd(12)} indeks ${groupMeans[gi]!.toFixed(2)} → ${Object.entries(dist).sort((a, b) => TIERS.indexOf(a[0]) - TIERS.indexOf(b[0])).map(([k, v]) => `${k} ${Math.round((v / ps2.length) * 100)}%`).join(", ")}`);
  }
  lines.forEach((l) => console.log(l));
  const trivial = mean(GROUPS.map((_, gi) => Math.abs(gi + 1 - 4))); // stała odpowiedź „Gold”
  const accuracy = { exactPct: Math.round((exact / total) * 100), within1Pct: Math.round((within1 / total) * 100), mae: r2(abs / total), trivialMae: r2(trivial), games: 20 };
  console.log(`  profil 20 gier, poza uczeniem: dokładnie ${accuracy.exactPct}% | ±1 ranga ${accuracy.within1Pct}% | błąd ${accuracy.mae} rangi (stała odpowiedź: ${accuracy.trivialMae}, silnik przed kalibracją: 1.74)`);
  return { roles, cuts, accuracy };
}

// --- zapis ---
function writeGenerated(ps: P[]) {
  const targets = Object.fromEntries(ROLES.map((r) => [r, targetsFor(r, ps)]));
  const means = Object.fromEntries(ROLES.map((r) => [r, tierMeans(r, ps)]));
  const rank = buildRankModel(ps);
  const roundArr = (a: number[]) => a.map((x) => Math.round(x * 1e5) / 1e5);
  const rankModel = {
    features: RANK_FEATURES,
    roles: Object.fromEntries(ROLES.map((r) => { const m = rank.roles[r]!; return [r, { mu: roundArr(m.mu), sd: roundArr(m.sd), coef: roundArr(m.coef), intercept: Math.round(m.intercept * 1e5) / 1e5, lambda: m.lambda, gameR2: m.gameR2 }]; })),
    cuts: rank.cuts,
    accuracy: rank.accuracy,
  };
  const matchIds = new Set(ps.map((p) => p.match));
  const meta = {
    generatedAt: new Date().toISOString().slice(0, 10), region: "EUW", queue: "Solo/Duo", matches: matchIds.size, participants: ps.length,
    matchesByGroup: Object.fromEntries(GROUPS.map((g) => [g, new Set(ps.filter((p) => p.g === g).map((p) => p.match)).size])),
  };
  fs.writeFileSync(OUT, `// Plik generowany przez scripts/calibrate-profile.ts — nie edytuj ręcznie.
// Źródło: prawdziwe mecze rankingowe z API Riot Games (patrz meta). Same agregaty i współczynniki, bez danych graczy.
export const BENCH_META = ${JSON.stringify(meta, null, 1)} as const;

/** Cel roli = górna ćwiartka graczy tej roli (przy śmierciach i czasie martwym: najlepsza ćwiartka). W silniku to 80 pkt za metrykę. */
export const ROLE_TARGETS = ${JSON.stringify(targets, null, 1)} as const;

/** Cel dla trafień skillshotów (trafione / trafione+uniknięte, %): górna ćwiartka. */
export const SKILLSHOT_TARGET = ${skillshotTarget(ps)};

/** Średnia z meczów dla roli i rangi (trend-linia przez rangi). Z tym porównujemy średnią gracza. */
export const TIER_MEANS = ${JSON.stringify(means, null, 1)} as const;

/**
 * Model szacowania rangi: regresja grzbietowa na cechach gry, osobno dla roli. "accuracy" to wynik na meczach,
 * których model nie widział przy uczeniu (profil z 20 gier wylosowanych z danej rangi i roli).
 */
export const RANK_MODEL = ${JSON.stringify(rankModel, null, 1)} as const;
`);
  console.log("zapisano", OUT);
}

// --- ocena silnika (prawdziwy silnik na symulowanych profilach z 20 gier) ---
function evaluateEngine(ps: P[], label: string) {
  console.log(`\n===== ${label} =====`);
  console.log("Wynik pojedynczej gry (średnia ± odch. std.) według rangi, wszystkie role razem:");
  for (const g of GROUPS) { const s = ps.filter((p) => p.g === g).map((p) => p.d.score); console.log(`  ${g.padEnd(12)} ${mean(s).toFixed(1)} ± ${sd(s).toFixed(1)} (n=${s.length})`); }
  const all = ps.map((p) => p.d.score), tier = ps.map((p) => p.gi);
  const mt = mean(tier), ma = mean(all);
  console.log(`  korelacja wyniku gry z rangą: ${(mean(ps.map((p, i) => (all[i]! - ma) * (tier[i]! - mt))) / (sd(all) * sd(tier))).toFixed(3)}`);
  const rand = rng(20261129);
  console.log("Symulowany profil (20 gier), prawdziwy silnik: wynik końcowy i szacowana ranga:");
  let sumAbs = 0, exact = 0, within1 = 0, total = 0, bias = 0;
  for (const [gi, g] of GROUPS.entries()) {
    const rs: { score: number; tier: string }[] = [];
    for (const role of ROLES) {
      const pool = ps.filter((p) => p.g === g && p.role === role);
      if (pool.length < 20) continue;
      for (let b = 0; b < 120; b++) {
        const a = computeIndependentAnalysisV2(Array.from({ length: 20 }, () => pool[Math.floor(rand() * pool.length)]!.d.source));
        rs.push({ score: a.overallScore, tier: a.predictedTier.tier });
      }
    }
    const truth = gi + 1;
    const dist: Record<string, number> = {};
    for (const x of rs) { const d = TIERS.indexOf(x.tier) - truth; dist[x.tier] = (dist[x.tier] ?? 0) + 1; total++; sumAbs += Math.abs(d); bias += d; if (d === 0) exact++; if (Math.abs(d) <= 1) within1++; }
    console.log(`  ${g.padEnd(12)} wynik ${mean(rs.map((x) => x.score)).toFixed(1)} (± ${sd(rs.map((x) => x.score)).toFixed(1)}), szacunek: ${Object.entries(dist).sort((a, b) => TIERS.indexOf(a[0]) - TIERS.indexOf(b[0])).map(([k, v]) => `${k} ${Math.round((v / rs.length) * 100)}%`).join(", ")}`);
  }
  console.log(`  trafienie dokładnie w rangę: ${((exact / total) * 100).toFixed(0)}% | ±1 ranga: ${((within1 / total) * 100).toFixed(0)}% | średni błąd: ${(sumAbs / total).toFixed(2)} rangi | przesunięcie: ${(bias / total).toFixed(2)} rangi`);
}

function inlineConstants(ps: P[]) {
  console.log("\nStałe wpisane na sztywno w silniku, porównane z danymi (mediana / górna ćwiartka):");
  const row = (name: string, hard: string, f: (p: P) => number) => {
    for (const role of ROLES) {
      const rp = ps.filter((p) => p.role === role);
      const w = equalGroupWeights(rp);
      const items = rp.map((p, i) => ({ v: f(p), w: w[i]! })).filter((x) => Number.isFinite(x.v));
      console.log(`  ${name.padEnd(30)} ${role.padEnd(8)} mediana ${wquant(items, 0.5).toFixed(2).padStart(7)} | p75 ${wquant(items, 0.75).toFixed(2).padStart(7)} | w silniku: ${hard}`);
    }
  };
  row("asysty/10 min", "support 4.5 i 5.2, reszta 3.2", (p) => assistsPer10(p.d));
  row("solo kille + 0.35 × multikille", "cel 1.2", (p) => soloImpact(p.d));
  row("czas martwy %", "cel 13 (niższy = lepiej)", (p) => p.d.timeDeadPct);
  row("zdobyte cele drużyny", "cel 1.1", (p) => p.d.source.teamObjectivesStolen + p.d.source.teamTurretKills * 0.12);
}

/** Sprawdza szacowanie rangi na prawdziwych, pełnych profilach graczy spoza zbioru uczącego (validation.json). */
async function validate() {
  const file = path.join(DIR, "validation.json");
  const players: { group: Group; games: Parameters<typeof computeIndependentAnalysisV2>[0] }[] = JSON.parse(fs.readFileSync(file, "utf8"));
  console.log(`\n===== PRAWDZIWE PROFILE (${players.length} graczy spoza próbki uczącej) =====`);
  // Surowy indeks modelu (bez kalibracji) dla każdego gracza; kalibracja skali to prosta regresja liniowa na prawdziwych profilach.
  const xs = players.map((p) => estimateRank(p.games.map(derive), { calibrate: false })!.index);
  const ys = players.map((p) => GROUPS.indexOf(p.group) + 1);
  const fitCal = (ix: number[]) => {
    const mx = mean(ix.map((i) => xs[i]!)), my = mean(ix.map((i) => ys[i]!));
    let sxy = 0, sxx = 0;
    for (const i of ix) { sxy += (xs[i]! - mx) * (ys[i]! - my); sxx += (xs[i]! - mx) ** 2; }
    return { mx, my, k: sxy / sxx };
  };
  const apply = (c: { mx: number; my: number; k: number }, x: number) => Math.min(7, Math.max(1, Math.round(c.my + c.k * (x - c.mx))));
  const all = players.map((_, i) => i);
  const score = (pred: number[]) => {
    let exact = 0, within1 = 0, abs = 0;
    pred.forEach((p, i) => { const d = p - ys[i]!; abs += Math.abs(d); if (d === 0) exact++; if (Math.abs(d) <= 1) within1++; });
    return { exactPct: Math.round((exact / pred.length) * 100), within1Pct: Math.round((within1 / pred.length) * 100), mae: r2(abs / pred.length) };
  };
  const cuts = RANK_MODEL.cuts as readonly (readonly [number, string])[];
  const rawPred = xs.map((x) => TIERS.indexOf((cuts.find(([min]) => x >= min) ?? cuts[cuts.length - 1]!)[1]));
  const before = score(rawPred);
  console.log("Model bez kalibracji skali: dokładnie", before.exactPct + "%", "| ±1 ranga", before.within1Pct + "%", "| błąd", before.mae);
  // Uczciwa ocena kalibracji: leave-one-out (każdy gracz oceniany kalibracją dopasowaną bez niego)
  const loo = score(all.map((i) => apply(fitCal(all.filter((j) => j !== i)), xs[i]!)));
  console.log("Po kalibracji skali (leave-one-out): dokładnie", loo.exactPct + "%", "| ±1 ranga", loo.within1Pct + "%", "| błąd", loo.mae);
  const cal = fitCal(all);
  console.log("Kalibracja:", JSON.stringify(cal), "korelacja indeksu z rangą:", r2(cal.k * Math.sqrt(mean(xs.map((x) => (x - cal.mx) ** 2))) / Math.sqrt(mean(ys.map((y) => (y - cal.my) ** 2)))));
  const trivial = r2(mean(ys.map((y) => Math.abs(y - 4))));
  console.log("Stała odpowiedź „Gold”: błąd", trivial, "rangi");
  const calRounded = { mx: Math.round(cal.mx * 1000) / 1000, my: Math.round(cal.my * 1000) / 1000, k: Math.round(cal.k * 1000) / 1000 };
  fs.writeFileSync(path.resolve("artifacts/api-server/src/lib/profile-validation.generated.ts"), `// Plik generowany przez scripts/calibrate-profile.ts (faza validate) — nie edytuj ręcznie.
// Szacowanie rangi sprawdzone na prawdziwych, pełnych profilach graczy spoza zbioru uczącego (pełne ${players[0]!.games.length}-meczowe historie).
// Wyniki (exactPct, within1Pct, mae) są po kalibracji skali, liczone metodą leave-one-out; trivialMae to błąd stałej odpowiedzi „Gold”.
export const RANK_VALIDATION = ${JSON.stringify({ players: players.length, games: Math.round(mean(players.map((p) => p.games.length))), exactPct: loo.exactPct, within1Pct: loo.within1Pct, mae: loo.mae, trivialMae: trivial, calibration: calRounded })} as null | { players: number; games: number; exactPct: number; within1Pct: number; mae: number; trivialMae: number; calibration: { mx: number; my: number; k: number } | null };
`);
  console.log("zapisano profile-validation.generated.ts");
}

const phase = process.argv[2];
const ps = phase === "validate" ? [] : load();
console.log(`wczytano ${ps.length} wpisów graczy z ${new Set(ps.map((p) => p.match)).size} meczów`);

if (phase === "baseline") evaluateEngine(ps, "STAN OBECNY (przed kalibracją)");
else if (phase === "inline") inlineConstants(ps);
else if (phase === "model") writeGenerated(ps);
else if (phase === "report") evaluateEngine(ps, "PO KALIBRACJI");
else if (phase === "validate") await validate();
else console.log("podaj fazę: baseline | inline | model | validate | report");
