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

const sorted = (a) => [...a].sort((x, y) => x - y);
const quant = (a, q) => {
  if (!a.length) return null;
  const s = sorted(a);
  const i = (s.length - 1) * q;
  const lo = Math.floor(i);
  return s[lo] + (s[Math.ceil(i)] - s[lo]) * (i - lo);
};
const r = (x, d = 1) => (x == null ? null : Math.round(x * 10 ** d) / 10 ** d);
const summary = (a, d = 1) => ({ n: a.length, p25: r(quant(a, 0.25), d), median: r(quant(a, 0.5), d), p75: r(quant(a, 0.75), d) });
// Odsetek z przedziałem ufności 95% (przybliżenie normalne) — pokazujemy, jak bardzo próbka może się mylić.
const rate = (wins, n) => {
  if (!n) return { n: 0, rate: null, ci: null };
  const p = wins / n;
  return { n, rate: r(p * 100, 1), ci: r(1.96 * Math.sqrt((p * (1 - p)) / n) * 100, 1) };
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

const pick = (list, f) => list.map(f).filter((x) => x != null && Number.isFinite(x));
const metrics = (list) => ({
  n: list.length,
  csMin: summary(pick(list, (p) => p.csMin), 2),
  cs10: summary(pick(list, (p) => p.cs10), 1),
  vsMin: summary(pick(list, (p) => p.vsMin), 2),
  wardMin: summary(pick(list, (p) => p.wardMin), 2),
  ctl: summary(pick(list, (p) => p.ctl), 1),
  deaths: summary(pick(list, (p) => p.d), 1),
  kda: summary(pick(list, (p) => p.kda), 2),
  kp: summary(pick(list, (p) => p.kp), 1),
  share: summary(pick(list, (p) => p.share), 1),
  gold: summary(pick(list, (p) => p.gold), 0),
  dmg: summary(pick(list, (p) => p.dmg), 0),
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
    return { label, ...rate(l.filter((p) => p.win).length, l.length) };
  });
const deathsAll = deathsWin(parts);
const deathsByRole = Object.fromEntries(ROLES.map((role) => [role, deathsWin(parts.filter((p) => p.role === role))]));

// --- obiekty (po jednym wpisie na drużynę w meczu) ---
const teams = matches.flatMap((m) => m.teams.map((t) => ({ ...t, g: m.g })));
const first = (key) => {
  const withFirst = teams.filter((t) => t[key].f);
  return rate(withFirst.filter((t) => t.win).length, withFirst.length);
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
  return { label, ...rate(l.filter((t) => t.win).length, l.length) };
});
const baronCount = [
  ["0", 0, 0],
  ["1", 1, 1],
  ["2+", 2, 99],
].map(([label, lo, hi]) => {
  const l = teams.filter((t) => t.baron.n >= lo && t.baron.n <= hi);
  return { label, ...rate(l.filter((t) => t.win).length, l.length) };
});

// --- długość meczu i strona mapy ---
const mins = matches.map((m) => m.dur / 60);
const DUR = [
  ["do 20 min", 0, 20],
  ["20–25 min", 20, 25],
  ["25–30 min", 25, 30],
  ["30–35 min", 30, 35],
  ["35–40 min", 35, 40],
  ["40+ min", 40, 999],
].map(([label, lo, hi]) => {
  const l = matches.filter((m) => m.dur / 60 >= lo && m.dur / 60 < hi);
  return { label, n: l.length, share: r((l.length / matches.length) * 100, 1) };
});
const blueWins = (list) => rate(list.filter((m) => m.teams.find((t) => t.id === 100)?.win).length, list.length);
const duration = {
  overall: summary(mins, 1),
  byGroup: Object.fromEntries(GROUPS.map((g) => [g, summary(matches.filter((m) => m.g === g).map((m) => m.dur / 60), 1)])),
  buckets: DUR,
  blueSide: blueWins(matches),
  blueSideByGroup: Object.fromEntries(GROUPS.map((g) => [g, blueWins(matches.filter((m) => m.g === g))])),
};

// --- najczęściej wybierani championowie ---
const champs = {};
for (const role of ROLES) {
  const list = parts.filter((p) => p.role === role);
  const c = {};
  for (const p of list) c[p.champ] = (c[p.champ] ?? 0) + 1;
  champs[role] = Object.entries(c)
    .sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]))
    .slice(0, 5)
    .map(([champ, n]) => ({ champ, n, share: r((n / list.length) * 100, 1) }));
}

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
  champs,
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
