// Kalibracja silnika profilu (analysis-engine-v2) na prawdziwych meczach.
//
//   STATS_DIR=<katalog> npx tsx scripts/calibrate-profile.ts <faza>
//
// Fazy (uruchamiane po kolei, każda w osobnym procesie, bo silnik czyta wygenerowany plik przy imporcie):
//   baseline  — mierzy obecny silnik na prawdziwych meczach (nic nie zapisuje)
//   targets   — liczy cele ról (górna ćwiartka) i średnie rangi, zapisuje profile-benchmarks.generated.ts
//   cuts      — z silnika z nowymi celami dopasowuje progi szacowanej rangi i dopisuje je do pliku
//   report    — sprawdza gotowy silnik na tych samych danych
//
// Dane: STATS_DIR/raw/<matchId>.json (fetch-raw-matches.mjs) i STATS_DIR/matches/<matchId>.json (grupa rangi).
import fs from "node:fs";
import path from "node:path";
import { computeIndependentAnalysisV2, derive, type DerivedMatch } from "../artifacts/api-server/src/lib/analysis-engine-v2";
import { toMatchDataV2 } from "../artifacts/api-server/src/lib/match-data-v2";

const DIR = path.resolve(process.env.STATS_DIR ?? ".local/stats");
const OUT = path.resolve("artifacts/api-server/src/lib/profile-benchmarks.generated.ts");
const GROUPS = ["BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER_PLUS"] as const;
const ROLES = ["TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY"] as const;
type Group = (typeof GROUPS)[number];
type Role = (typeof ROLES)[number];
const OLD_CUTS: [number, string, string][] = [[88, "MASTER", ""], [80, "DIAMOND", "II"], [72, "EMERALD", "II"], [64, "PLATINUM", "II"], [55, "GOLD", "II"], [46, "SILVER", "II"], [36, "BRONZE", "II"], [0, "IRON", "II"]];

interface P { g: Group; gi: number; role: Role; d: DerivedMatch }

function load(): P[] {
  const out: P[] = [];
  for (const f of fs.readdirSync(path.join(DIR, "raw"))) {
    const id = f.replace(".json", "");
    const raw = JSON.parse(fs.readFileSync(path.join(DIR, "raw", f), "utf8"));
    const g = JSON.parse(fs.readFileSync(path.join(DIR, "matches", f), "utf8")).g as Group;
    for (const p of raw.info.participants) {
      const m = toMatchDataV2(raw, p.puuid, id);
      // te same filtry, które stosuje silnik
      if (!m || m.wasAfk || m.gameDuration <= 300) continue;
      const role = m.teamPosition as Role;
      if (!ROLES.includes(role)) continue;
      out.push({ g, gi: GROUPS.indexOf(g), role, d: derive(m) });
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
const groupN = (ps: P[]) => { const c = new Map<Group, number>(); ps.forEach((p) => c.set(p.g, (c.get(p.g) ?? 0) + 1)); return c; };

/** Każda ranga liczy się tak samo (Master+ jest w próbce nadreprezentowany). */
function equalGroupWeights(ps: P[]) { const n = groupN(ps); return ps.map((p) => 1 / n.get(p.g)!); }

const METRICS = ["kda", "csPerMin", "damagePerMin", "damageShare", "kp", "visionPerMin", "goldPerMin", "deathsPer10", "wardScorePer10", "objectiveActions", "lanePressure"] as const;
type Metric = (typeof METRICS)[number];
const val = (d: DerivedMatch, m: Metric) => d[m] as number;

function targetsFor(role: Role, ps: P[]) {
  const rp = ps.filter((p) => p.role === role);
  const w = equalGroupWeights(rp);
  const t: Record<string, number> = {};
  for (const m of METRICS) {
    const q = m === "deathsPer10" ? 0.25 : 0.75; // przy śmierciach „dobrze” znaczy mało
    t[m] = r2(wquant(rp.map((p, i) => ({ v: val(p.d, m), w: w[i]! })), q));
  }
  return { kda: t.kda!, csPerMin: t.csPerMin!, damagePerMin: Math.round(t.damagePerMin!), damageShare: t.damageShare!, killParticipation: t.kp!, visionPerMin: t.visionPerMin!, goldPerMin: Math.round(t.goldPerMin!), deathsPer10: t.deathsPer10!, wardScorePer10: t.wardScorePer10!, objectiveActions: t.objectiveActions!, lanePressure: t.lanePressure! };
}

/** Średnia z meczów dla roli i rangi; sąsiednie rangi wchodzą z połową wagi (wygładzenie szumu przy małych próbkach). */
function tierMeans(role: Role, ps: P[]) {
  const rp = ps.filter((p) => p.role === role);
  const n = groupN(rp);
  const out: Record<string, Record<string, number>> = {};
  for (const [gi, g] of GROUPS.entries()) {
    let sw = 0;
    const acc: Record<string, number> = { kda: 0, csPerMin: 0, visionPerMin: 0, damagePerMin: 0, killParticipation: 0, deathsPer10: 0 };
    for (const p of rp) {
      const dist = Math.abs(p.gi - gi);
      if (dist > 1) continue;
      const w = (dist === 0 ? 1 : 0.5) / n.get(p.g)!;
      sw += w;
      acc.kda! += w * p.d.kda; acc.csPerMin! += w * p.d.csPerMin; acc.visionPerMin! += w * p.d.visionPerMin;
      acc.damagePerMin! += w * p.d.damagePerMin; acc.killParticipation! += w * p.d.kp; acc.deathsPer10! += w * p.d.deathsPer10;
    }
    out[g] = { kda: r2(acc.kda! / sw), csPerMin: r2(acc.csPerMin! / sw), visionPerMin: r2(acc.visionPerMin! / sw), damagePerMin: Math.round(acc.damagePerMin! / sw), killParticipation: Math.round((acc.killParticipation! / sw) * 10) / 10, deathsPer10: r2(acc.deathsPer10! / sw) };
  }
  return out;
}

// --- symulacja profilu: 20 gier wylosowanych z danej rangi i roli, przez prawdziwy silnik ---
function bootstrap(ps: P[], B: number, seed: number) {
  const rand = rng(seed);
  const res: Record<string, { score: number; tier: string; role: Role; g: Group }[]> = {};
  for (const g of GROUPS) {
    res[g] = [];
    for (const role of ROLES) {
      const pool = ps.filter((p) => p.g === g && p.role === role);
      if (pool.length < 20) continue;
      for (let b = 0; b < B; b++) {
        const games = Array.from({ length: 20 }, () => pool[Math.floor(rand() * pool.length)]!.d.source);
        const a = computeIndependentAnalysisV2(games);
        res[g]!.push({ score: a.overallScore, tier: a.predictedTier.tier, role, g });
      }
    }
  }
  return res;
}

const TIER_ORDER = ["IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER"];
const TIER_OF_GROUP: Record<Group, number> = { BRONZE: 1, SILVER: 2, GOLD: 3, PLATINUM: 4, EMERALD: 5, DIAMOND: 6, MASTER_PLUS: 7 };

function evaluate(ps: P[], label: string) {
  console.log(`\n===== ${label} =====`);
  // 1) pojedyncze gry: czy wynik w ogóle zależy od rangi?
  console.log("Wynik pojedynczej gry (średnia ± odch. std.) według rangi, wszystkie role razem:");
  for (const g of GROUPS) { const s = ps.filter((p) => p.g === g).map((p) => p.d.score); console.log(`  ${g.padEnd(12)} ${mean(s).toFixed(1)} ± ${sd(s).toFixed(1)} (n=${s.length})`); }
  const all = ps.map((p) => p.d.score), tier = ps.map((p) => p.gi);
  const mt = mean(tier), ma = mean(all);
  const corr = mean(ps.map((p, i) => (all[i]! - ma) * (tier[i]! - mt))) / (sd(all) * sd(tier));
  console.log(`  korelacja wyniku gry z rangą: ${corr.toFixed(3)}`);
  // 2) symulowane profile 20 gier
  const boot = bootstrap(ps, 120, 20261129);
  console.log("Symulowany profil (20 gier), prawdziwy silnik: średni wynik końcowy i szacowana ranga:");
  const means: number[] = [];
  let sumAbs = 0, exact = 0, within1 = 0, total = 0, bias = 0;
  for (const g of GROUPS) {
    const rs = boot[g]!;
    const m = mean(rs.map((x) => x.score));
    means.push(m);
    const est = rs.map((x) => TIER_ORDER.indexOf(x.tier));
    const truth = TIER_OF_GROUP[g];
    for (const e of est) { const d = e - truth; sumAbs += Math.abs(d); bias += d; total++; if (d === 0) exact++; if (Math.abs(d) <= 1) within1++; }
    const dist: Record<string, number> = {};
    rs.forEach((x) => (dist[x.tier] = (dist[x.tier] ?? 0) + 1));
    console.log(`  ${g.padEnd(12)} wynik ${m.toFixed(1)} (± ${sd(rs.map((x) => x.score)).toFixed(1)}), szacunek: ${Object.entries(dist).sort((a, b) => TIER_ORDER.indexOf(a[0]) - TIER_ORDER.indexOf(b[0])).map(([k, v]) => `${k} ${Math.round((v / rs.length) * 100)}%`).join(", ")}`);
  }
  console.log(`  trafienie dokładnie w rangę: ${((exact / total) * 100).toFixed(0)}% | ±1 ranga: ${((within1 / total) * 100).toFixed(0)}% | średni błąd bezwzględny: ${(sumAbs / total).toFixed(2)} rangi | przesunięcie (szacunek − prawda): ${(bias / total).toFixed(2)} rangi`);
  return { means, boot };
}

function pav(y: number[]) { // regresja monotoniczna (rosnąca)
  const blocks = y.map((v) => ({ sum: v, n: 1 }));
  const out: { sum: number; n: number }[] = [];
  for (const b of blocks) {
    out.push({ ...b });
    while (out.length > 1 && out.at(-2)!.sum / out.at(-2)!.n > out.at(-1)!.sum / out.at(-1)!.n) {
      const b2 = out.pop()!, b1 = out.pop()!;
      out.push({ sum: b1.sum + b2.sum, n: b1.n + b2.n });
    }
  }
  return out.flatMap((b) => Array(b.n).fill(b.sum / b.n) as number[]);
}

function writeGenerated(ps: P[], cuts: [number, string, string][]) {
  const targets = Object.fromEntries(ROLES.map((r) => [r, targetsFor(r, ps)]));
  const means = Object.fromEntries(ROLES.map((r) => [r, tierMeans(r, ps)]));
  const matchCount = new Set(ps.map((p) => p.d.source.matchId)).size;
  const byGroup = Object.fromEntries(GROUPS.map((g) => [g, new Set(ps.filter((p) => p.g === g).map((p) => p.d.source.matchId)).size]));
  const meta = { generatedAt: new Date().toISOString().slice(0, 10), region: "EUW", queue: "Solo/Duo", matches: matchCount, participants: ps.length, matchesByGroup: byGroup };
  fs.writeFileSync(OUT, `// Plik generowany przez scripts/calibrate-profile.ts — nie edytuj ręcznie.
// Źródło: prawdziwe mecze rankingowe z API Riot Games (patrz meta). Same agregaty, bez danych graczy.
export const BENCH_META = ${JSON.stringify(meta, null, 1)} as const;

/** Cel roli = górna ćwiartka graczy tej roli (przy śmierciach: najlepsza ćwiartka). W silniku to 80 pkt za metrykę. */
export const ROLE_TARGETS = ${JSON.stringify(targets, null, 1)} as const;

/** Średnia z meczów dla roli i rangi (sąsiednie rangi z połową wagi). Z tym porównujemy średnią gracza. */
export const TIER_MEANS = ${JSON.stringify(means, null, 1)} as const;

/** Progi szacowanej rangi: [minimalny wynik końcowy, ranga, dywizja], od najwyższej. */
export const TIER_CUTS = ${JSON.stringify(cuts)} as const;
`);
  console.log("zapisano", OUT);
}

const phase = process.argv[2];
const ps = load();
console.log(`wczytano ${ps.length} wpisów graczy z ${new Set(ps.map((p) => p.d.source.matchId)).size} meczów`);

if (phase === "baseline") {
  evaluate(ps, "STAN OBECNY (przed kalibracją)");
} else if (phase === "targets") {
  writeGenerated(ps, OLD_CUTS);
} else if (phase === "cuts") {
  const { means } = evaluate(ps, "NOWE CELE, STARE PROGI RANGI");
  const mono = pav(means);
  const mids = mono.slice(1).map((m, i) => (m + mono[i]!) / 2); // granice między sąsiednimi rangami
  const half = (mono[1]! - mono[0]!) / 2;
  const bronzeLow = mono[0]! - half; // Iron: brak danych, symetryczna ekstrapolacja
  const cutScores = [bronzeLow, ...mids]; // BRONZE, SILVER, GOLD, PLATINUM, EMERALD, DIAMOND, MASTER
  const names = ["BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER"];
  const cuts: [number, string, string][] = names.map((n, i) => [Math.round(cutScores[i]! * 10) / 10, n, n === "MASTER" ? "" : "II"]);
  cuts.reverse();
  cuts.push([0, "IRON", "II"]);
  console.log("nowe progi:", JSON.stringify(cuts), "| średnie po PAV:", mono.map((x) => x.toFixed(1)).join(", "));
  writeGenerated(ps, cuts);
} else if (phase === "report") {
  evaluate(ps, "PO KALIBRACJI");
} else {
  console.log("podaj fazę: baseline | targets | cuts | report");
}
