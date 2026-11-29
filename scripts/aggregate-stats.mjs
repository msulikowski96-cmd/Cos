// Liczy statystyki z meczów pobranych przez collect-stats.mjs i zapisuje je jako moduł TypeScript.
//
//   STATS_DIR=<katalog> node scripts/aggregate-stats.mjs
//
// Wynik: lib/content/src/data/stats.generated.ts (albo OUT=<plik>). W wyniku nie ma żadnych danych
// pojedynczych graczy — tylko agregaty z liczbą przypadków (n).
import fs from "node:fs";
import path from "node:path";

const DIR = path.resolve(process.env.STATS_DIR ?? ".local/stats");
const OUT = path.resolve(process.env.OUT ?? "lib/content/src/data/stats.generated.ts");

const matches = fs
  .readdirSync(path.join(DIR, "matches"))
  .map((f) => JSON.parse(fs.readFileSync(path.join(DIR, "matches", f), "utf8")));
if (!matches.length) throw new Error("Brak meczów w " + DIR);

const GROUPS = ["BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER_PLUS"];
const ROLES = ["TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY"];

const r = (x, d = 1) => (x == null ? null : Math.round(x * 10 ** d) / 10 ** d);

// Każda ranga liczy się tak samo, niezależnie od tego, ile meczów w niej zebrano (Master+ jest w próbce
// nadreprezentowany, bo ci gracze grają najwięcej). W analizie jednej rangi wagi są równe, więc nic się nie zmienia.
const groupWeight = (list) => {
  const c = {};
  for (const x of list) c[x.g] = (c[x.g] ?? 0) + 1;
  return (x) => 1 / c[x.g];
};

// Kwantyl ważony (interpolacja jak w metodzie Hazena).
const wquant = (items, q) => {
  if (!items.length) return null;
  const s = [...items].sort((a, b) => a.v - b.v);
  const total = s.reduce((t, i) => t + i.w, 0);
  let cum = 0;
  const pts = s.map((i) => ({ v: i.v, p: (cum += i.w) / total - i.w / total / 2 }));
  if (q <= pts[0].p) return pts[0].v;
  if (q >= pts.at(-1).p) return pts.at(-1).v;
  const k = pts.findIndex((x) => x.p >= q);
  const lo = pts[k - 1];
  const hi = pts[k];
  return lo.v + ((hi.v - lo.v) * (q - lo.p)) / (hi.p - lo.p);
};
const summary = (list, f, d = 1) => {
  const w = groupWeight(list);
  const items = list.map((x) => ({ v: f(x), w: w(x) })).filter((i) => i.v != null && Number.isFinite(i.v));
  return { n: items.length, p25: r(wquant(items, 0.25), d), median: r(wquant(items, 0.5), d), p75: r(wquant(items, 0.75), d) };
};
// Odsetek z przedziałem ufności 95% liczonym z efektywnej liczby przypadków (Kish) — przy wagach jest ona mniejsza niż n.
const rate = (list, isWin) => {
  if (!list.length) return { n: 0, rate: null, ci: null };
  const w = groupWeight(list);
  let sw = 0, sww = 0, sx = 0;
  for (const x of list) {
    const wi = w(x);
    sw += wi;
    sww += wi * wi;
    if (isWin(x)) sx += wi;
  }
  const p = sx / sw;
  const nEff = (sw * sw) / sww;
  return { n: list.length, rate: r(p * 100, 1), ci: r(1.96 * Math.sqrt((p * (1 - p)) / nEff) * 100, 1) };
};

// --- uczestnicy ---
const parts = [];
for (const m of matches) {
  const min = m.dur / 60;
  for (const p of m.ps) {
    if (!ROLES.includes(p.pos)) continue;
    parts.push({
      g: m.g,
      role: p.pos,
      win: p.win,
      min,
      csMin: p.cs / min,
      vsMin: p.vs / min,
      wardMin: p.ward / min,
      ctl: p.ctl,
      d: p.d,
      kda: (p.k + p.a) / Math.max(1, p.d),
      kp: p.kp == null ? null : p.kp * 100,
      share: p.share == null ? null : p.share * 100,
      gold: p.gold / min,
      dmg: p.dmg / min,
      cs10: p.cs10,
      champ: p.champ,
    });
  }
}

const metrics = (list) => ({
  n: list.length,
  csMin: summary(list, (p) => p.csMin, 2),
  cs10: summary(list, (p) => p.cs10, 1),
  vsMin: summary(list, (p) => p.vsMin, 2),
  wardMin: summary(list, (p) => p.wardMin, 2),
  ctl: summary(list, (p) => p.ctl, 1),
  deaths: summary(list, (p) => p.d, 1),
  kda: summary(list, (p) => p.kda, 2),
  kp: summary(list, (p) => p.kp, 1),
  share: summary(list, (p) => p.share, 1),
  gold: summary(list, (p) => p.gold, 0),
  dmg: summary(list, (p) => p.dmg, 0),
});

const byRole = Object.fromEntries(ROLES.map((role) => [role, metrics(parts.filter((p) => p.role === role))]));
const byRoleGroup = Object.fromEntries(
  ROLES.map((role) => [role, Object.fromEntries(GROUPS.map((g) => [g, metrics(parts.filter((p) => p.role === role && p.g === g))]))]),
);

// --- zgony a wygrana ---
const BUCKETS = [
  ["0–2", 0, 2],
  ["3–4", 3, 4],
  ["5–6", 5, 6],
  ["7–8", 7, 8],
  ["9+", 9, 99],
];
const deathsWin = (list) =>
  BUCKETS.map(([label, lo, hi]) => {
    const l = list.filter((p) => p.d >= lo && p.d <= hi);
    return { label, ...rate(l, (p) => p.win) };
  });
const deathsAll = deathsWin(parts);
const deathsByRole = Object.fromEntries(ROLES.map((role) => [role, deathsWin(parts.filter((p) => p.role === role))]));

// --- obiekty (po jednym wpisie na drużynę w meczu) ---
const teams = matches.flatMap((m) => m.teams.map((t) => ({ ...t, g: m.g })));
const first = (key) => {
  return rate(teams.filter((t) => t[key].f), (t) => t.win);
};
const objectives = {
  champion: first("champion"),
  tower: first("tower"),
  dragon: first("dragon"),
  herald: first("herald"),
  baron: first("baron"),
  inhibitor: first("inhibitor"),
};
const dragonCount = [
  ["0", 0, 0],
  ["1", 1, 1],
  ["2", 2, 2],
  ["3", 3, 3],
  ["4+", 4, 99],
].map(([label, lo, hi]) => {
  const l = teams.filter((t) => t.dragon.n >= lo && t.dragon.n <= hi);
  return { label, ...rate(l, (t) => t.win) };
});
const baronCount = [
  ["0", 0, 0],
  ["1", 1, 1],
  ["2+", 2, 99],
].map(([label, lo, hi]) => {
  const l = teams.filter((t) => t.baron.n >= lo && t.baron.n <= hi);
  return { label, ...rate(l, (t) => t.win) };
});

// --- długość meczu i strona mapy ---
const DUR = [
  ["do 20 min", 0, 20],
  ["20–25 min", 20, 25],
  ["25–30 min", 25, 30],
  ["30–35 min", 30, 35],
  ["35–40 min", 35, 40],
  ["40+ min", 40, 999],
].map(([label, lo, hi]) => {
  const l = matches.filter((m) => m.dur / 60 >= lo && m.dur / 60 < hi);
  const share = rate(matches, (m) => m.dur / 60 >= lo && m.dur / 60 < hi);
  return { label, n: l.length, share: share.rate, ci: share.ci };
});
const blue = (m) => m.teams.find((t) => t.id === 100)?.win;
const duration = {
  overall: summary(matches, (m) => m.dur / 60, 1),
  byGroup: Object.fromEntries(GROUPS.map((g) => [g, summary(matches.filter((m) => m.g === g), (m) => m.dur / 60, 1)])),
  buckets: DUR,
  blueSide: rate(matches, blue),
  blueSideByGroup: Object.fromEntries(GROUPS.map((g) => [g, rate(matches.filter((m) => m.g === g), blue)])),
};

const patchCount = {};
for (const m of matches) patchCount[m.v] = (patchCount[m.v] ?? 0) + 1;
const ts = matches.map((m) => m.ts).filter(Boolean);
const day = (t) => new Date(t).toISOString().slice(0, 10);

const stats = {
  meta: {
    generatedAt: new Date().toISOString().slice(0, 10),
    region: "EUW",
    queue: "Solo/Duo (ranked)",
    matches: matches.length,
    participants: parts.length,
    from: day(Math.min(...ts)),
    to: day(Math.max(...ts)),
    patches: Object.entries(patchCount)
      .sort((a, b) => b[1] - a[1])
      .map(([patch, n]) => ({ patch, n })),
    weighting: "Każda ranga liczy się tak samo (wagi), bo Master+ jest w próbce nadreprezentowany.",
    matchesByGroup: Object.fromEntries(GROUPS.map((g) => [g, matches.filter((m) => m.g === g).length])),
  },
  byRole,
  byRoleGroup,
  deathsAll,
  deathsByRole,
  objectives,
  dragonCount,
  baronCount,
  duration,
};

fs.mkdirSync(path.dirname(OUT), { recursive: true });
fs.writeFileSync(
  OUT,
  `// Plik generowany przez scripts/aggregate-stats.mjs — nie edytuj ręcznie.
// Źródło: oficjalne API Riot Games (mecze Solo/Duo, EUW). Same agregaty, bez danych pojedynczych graczy.
export const STATS = ${JSON.stringify(stats, null, 1)} as const;

export type Stats = typeof STATS;
`,
);
console.log(`Zapisano ${OUT}: ${matches.length} meczów, ${parts.length} uczestników, patche`, JSON.stringify(stats.meta.patches));
