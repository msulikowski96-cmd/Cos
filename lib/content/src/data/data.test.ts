import { describe, expect, it } from "vitest";
import { STATS } from "./stats.generated";
import { GROUPS, ROLES, MIN_N } from "./format";
import { ARTICLES } from "../list";
import { renderRoute } from "../routes";

// Zdania w artykułach z danych opierają się na tych zależnościach. Gdy odświeżymy dane i któraś przestanie
// zachodzić, test się wyłoży i trzeba poprawić tekst, zamiast opublikować nieprawdziwe zdanie.
describe("dane, na których opierają się artykuły", () => {
  it("próbka jest wystarczająca i pochodzi z jednego okna czasu", () => {
    expect(STATS.meta.matches).toBeGreaterThanOrEqual(250);
    expect(STATS.meta.participants).toBe(STATS.meta.matches * 10);
    expect(STATS.meta.patches[0]!.n / STATS.meta.matches).toBeGreaterThan(0.8);
  });

  it("w tabelach rola × ranga każda komórka ma co najmniej MIN_N wpisów", () => {
    for (const r of ROLES) for (const g of GROUPS) expect(STATS.byRoleGroup[r][g].n, `${r}/${g}`).toBeGreaterThanOrEqual(MIN_N);
  });

  it("CS: ADC, top i mid zbierają więcej w Master+ niż w Brązie, a ADC zyskuje najwięcej", () => {
    const gain = (r: "TOP" | "MIDDLE" | "BOTTOM" | "JUNGLE") => STATS.byRoleGroup[r].MASTER_PLUS.csMin.median - STATS.byRoleGroup[r].BRONZE.csMin.median;
    for (const r of ["TOP", "MIDDLE", "BOTTOM", "JUNGLE"] as const) expect(gain(r), r).toBeGreaterThan(0.5);
    expect(gain("BOTTOM")).toBeGreaterThan(Math.max(gain("TOP"), gain("MIDDLE"), gain("JUNGLE")));
    expect(Math.max(...GROUPS.map((g) => STATS.byRoleGroup.UTILITY[g].csMin.median))).toBeLessThan(1.5);
  });

  it("wizja: support rośnie z rangą, pozostałe role są płaskie, Control Wardy kupuje głównie support", () => {
    const u = STATS.byRoleGroup.UTILITY;
    expect(u.MASTER_PLUS.vsMin.median).toBeGreaterThan(u.BRONZE.vsMin.median + 0.5);
    expect(u.MASTER_PLUS.ctl.median).toBeGreaterThan(u.BRONZE.ctl.median + 3);
    for (const r of ["TOP", "JUNGLE", "MIDDLE", "BOTTOM"] as const) {
      const v = GROUPS.map((g) => STATS.byRoleGroup[r][g].vsMin.median);
      expect(Math.max(...v) - Math.min(...v), r).toBeLessThan(0.2);
    }
    for (const r of ["TOP", "MIDDLE", "BOTTOM"] as const) for (const g of GROUPS) expect(STATS.byRoleGroup[r][g].ctl.median, `${r}/${g}`).toBe(0);
    for (const r of ["TOP", "MIDDLE", "BOTTOM"] as const) expect(STATS.byRole[r].vsMin.p75, r).toBeLessThan(1);
    expect(STATS.byRole.JUNGLE.vsMin.p75).toBeGreaterThan(1);
  });

  it("zgony: wygrane maleją z każdym przedziałem, najostrzejszy spadek jest między 3–4 a 5–6", () => {
    const d = STATS.deathsAll.map((b) => b.rate ?? 0);
    for (let i = 1; i < d.length; i++) expect(d[i]!, STATS.deathsAll[i]!.label).toBeLessThan(d[i - 1]!);
    const drops = d.slice(1).map((x, i) => d[i]! - x);
    expect(drops.indexOf(Math.max(...drops))).toBe(1);
    expect(Math.abs((STATS.deathsAll[2]!.rate ?? 0) - 50)).toBeLessThan(STATS.deathsAll[2]!.ci! + 1);
    for (const r of ROLES) for (const b of STATS.deathsByRole[r]) expect(b.n, `${r} ${b.label}`).toBeGreaterThanOrEqual(MIN_N);
    // artykuł pisze, że wzór jest taki sam we wszystkich rolach
    for (const r of ROLES) {
      const x = STATS.deathsByRole[r].map((b) => b.rate ?? 0);
      for (let i = 1; i < x.length; i++) expect(x[i]!, `${r} ${i}`).toBeLessThan(x[i - 1]!);
    }
    // oraz że w niektórych rolach mediana zgonów to 7, a przy 9+ wygrywa od ok. 23% do 32%
    expect(Math.max(...ROLES.map((r) => STATS.byRole[r].deaths.median))).toBe(7);
  });

  it("obiekty: smoki rosną monotonicznie, pierwsza wieża i pierwszy smok mają nakładające się przedziały", () => {
    const dr = STATS.dragonCount.map((b) => b.rate ?? 0);
    for (let i = 1; i < dr.length; i++) expect(dr[i]!).toBeGreaterThan(dr[i - 1]!);
    const lo = (x: { rate: number | null; ci: number | null }) => (x.rate ?? 0) - (x.ci ?? 0);
    const hi = (x: { rate: number | null; ci: number | null }) => (x.rate ?? 0) + (x.ci ?? 0);
    const { tower, dragon, champion, herald, baron, inhibitor } = STATS.objectives;
    expect(Math.max(lo(tower), lo(dragon))).toBeLessThan(Math.min(hi(tower), hi(dragon)));
    for (const x of [tower, dragon, herald, baron, inhibitor]) expect(lo(x)).toBeGreaterThan(50);
    expect(lo(champion)).toBeLessThanOrEqual(50.5);
    // artykuł pisze, że Baron i inhibitor mają najwyższy odsetek wygranych
    const others = [champion, herald, dragon, tower].map((x) => x.rate ?? 0);
    expect(Math.min(baron.rate ?? 0, inhibitor.rate ?? 0)).toBeGreaterThan(Math.max(...others));
    // różnica między „1” a „2+” Baronów mieści się w błędzie, więc artykuł mówi, że jej nie interpretuje
    const [, b1, b2] = STATS.baronCount;
    expect(Math.abs((b1!.rate ?? 0) - (b2!.rate ?? 0))).toBeLessThan((b1!.ci ?? 0) + (b2!.ci ?? 0));
  });

  it("długość i strona mapy: Master+ krótsze niż Brąz, przedział niebieskich ledwo wychodzi poza 50%", () => {
    expect(STATS.duration.byGroup.MASTER_PLUS.median).toBeLessThan(STATS.duration.byGroup.BRONZE.median);
    const b = STATS.duration.blueSide;
    // artykuł opisuje wynik jako „na granicy istotności”: dolna granica jest tuż nad 50%
    expect((b.rate ?? 0) - (b.ci ?? 0)).toBeGreaterThan(50);
    expect((b.rate ?? 0) - (b.ci ?? 0)).toBeLessThan(52);
    expect(STATS.duration.buckets.reduce((t, x) => t + x.n, 0)).toBe(STATS.meta.matches);
    expect((STATS.duration.buckets[2]!.share ?? 0) + (STATS.duration.buckets[3]!.share ?? 0)).toBeGreaterThan(50);
  });

  it("KP i udział w obrażeniach: wartości wstawione do starszych artykułów są zgodne z pomiarem", () => {
    const kp = (r: (typeof ROLES)[number]) => STATS.byRole[r].kp.median ?? 0;
    expect(kp("TOP")).toBeLessThan(kp("MIDDLE"));
    expect(kp("UTILITY")).toBeGreaterThan(kp("BOTTOM"));
    expect(Math.min(kp("JUNGLE"), kp("UTILITY"))).toBeGreaterThan(Math.max(kp("TOP"), kp("MIDDLE")));
    expect(STATS.byRole.UTILITY.share.median!).toBeLessThan(STATS.byRole.MIDDLE.share.median! / 1.5);
  });
});

describe("artykuły z danych w serwisie", () => {
  const data = ARTICLES.filter((a) => a.category === "Dane");
  it("jest ich pięć, mają tabele, opis metody i liczby z próbki", () => {
    expect(data.map((a) => a.slug).sort()).toEqual(
      ["cs-na-minute-normy-ranga", "dlugosc-meczow-i-strona-mapy", "obiekty-a-wygrana-dane", "vision-score-normy-ranga", "zgony-a-wygrana-dane"],
    );
    for (const a of data) {
      expect(a.body, a.slug).toContain("## Skąd te dane");
      expect(a.body, a.slug).toContain(String(STATS.meta.matches));
      expect(a.body, a.slug).toMatch(/\n\| /);
      expect(a.updated, a.slug).toBe(STATS.meta.generatedAt);
      expect(a.body, a.slug).not.toMatch(/undefined|NaN|null/);
    }
  });
  it("trafiają do mapy strony i do listy poradników", () => {
    for (const a of data) expect(renderRoute(`/poradnik/${a.slug}`).status).toBe(200);
    expect(renderRoute("/poradnik").bodyHtml).toContain("Dane");
  });
});
