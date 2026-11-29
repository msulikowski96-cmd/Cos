import { describe, expect, it } from "vitest";
import { CHAMP_ID_BY_KEY } from "@workspace/draft-core";
import { aggregateTier, patchCounts, pickPatch, tierMatchFromRaw, tierOf, wilson, type TierMatch } from "./aggregate";

const ROLES = ["T", "J", "M", "A", "S"] as const;
const others = ["Garen", "Vi", "Ahri", "Jinx", "Lulu", "Darius", "LeeSin", "Zed", "Caitlyn", "Thresh"];

/** Mecz, w którym `champ` gra na topie niebieskich i wygrywa albo przegrywa. */
function match(i: number, champ: string, win: boolean, o: Partial<TierMatch> = {}): TierMatch {
  const p: TierMatch["p"] = [];
  ROLES.forEach((r, j) => p.push([j === 0 ? champ : others[j]!, r, win ? 1 : 0]));
  ROLES.forEach((r, j) => p.push([others[5 + j]!, r, win ? 0 : 1]));
  return { id: `M${i}-${champ}`, patch: "16.23", group: "GOLD", end: 0, p, bans: [], ...o };
}

describe("statystyka", () => {
  it("przedział Wilsona zawiera win rate i zwęża się z liczbą gier", () => {
    const [lo1, hi1] = wilson(55, 100);
    const [lo2, hi2] = wilson(550, 1000);
    expect(lo1).toBeLessThan(55);
    expect(hi1).toBeGreaterThan(55);
    expect(hi2 - lo2).toBeLessThan(hi1 - lo1);
    expect(wilson(0, 0)).toEqual([0, 0]);
  });
  it("progi tierów", () => {
    expect(tierOf(53)).toBe("S");
    expect(tierOf(51.5)).toBe("A");
    expect(tierOf(50)).toBe("B");
    expect(tierOf(48.2)).toBe("C");
    expect(tierOf(46)).toBe("D");
  });
});

describe("tier lista", () => {
  const ms: TierMatch[] = [];
  for (let i = 0; i < 300; i++) ms.push(match(i, "Aatrox", i % 100 < 56)); // 56% w 300 grach
  for (let i = 0; i < 45; i++) ms.push(match(i, "Teemo", i % 9 < 6)); // 66,7%, ale tylko 45 gier
  for (let i = 0; i < 10; i++) ms.push(match(i, "Rare", true)); // za mało gier
  ms.push(match(999, "Aatrox", true, { patch: "16.22" }));
  ms.push(match(998, "Aatrox", true, { group: "DIAMOND", bans: ["Yone", "Yone", "Zed"] }));

  it("liczy win rate, pick rate i ban rate z meczów jednego patcha", () => {
    const t = aggregateTier(ms, "16.23", "all");
    expect(t.matches).toBe(356);
    const a = t.rows.find((r) => r.id === "Aatrox" && r.role === "T")!;
    expect(a.games).toBe(301);
    expect(a.winRate).toBeCloseTo(56.1, 1);
    expect(a.pickRate).toBeCloseTo((301 / 356) * 100, 1);
    expect(t.rows.find((r) => r.id === "Yone")).toBeUndefined(); // ban to nie gra
    const zedMid = t.rows.find((r) => r.id === "Zed" && r.role === "M")!;
    expect(zedMid.banRate).toBeCloseTo((1 / 356) * 100, 1);
  });

  it("wygładzanie: duża próbka 56% jest wyżej niż mała 67%; poniżej progu gier championa nie ma", () => {
    const t = aggregateTier(ms, "16.23", "all");
    const a = t.rows.find((r) => r.id === "Aatrox")!;
    const te = t.rows.find((r) => r.id === "Teemo")!;
    expect(te.winRate).toBeGreaterThan(a.winRate);
    expect(a.adjusted).toBeGreaterThan(te.adjusted);
    expect(a.tier).toBe("S");
    expect(t.rows.find((r) => r.id === "Rare")).toBeUndefined();
  });

  it("zakres rang filtruje mecze", () => {
    expect(aggregateTier(ms, "16.23", "high", 1).matches).toBe(1);
    expect(aggregateTier(ms, "16.23", "low").matches).toBe(355);
  });

  it("wybór patcha: najnowszy z wystarczającą próbką", () => {
    const c = patchCounts(ms);
    expect(c[0]).toEqual({ patch: "16.23", matches: 356 });
    expect(pickPatch([{ patch: "16.24", matches: 50 }, ...c], 300)).toBe("16.23");
    expect(pickPatch([{ patch: "16.24", matches: 50 }], 300)).toBe("16.24");
    expect(pickPatch([], 300)).toBeNull();
  });
});

describe("mecz z API Riot", () => {
  const key = (id: string) => Number(Object.entries(CHAMP_ID_BY_KEY).find(([, v]) => v === id)![0]);
  const pos = ["TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY"];
  const raw = (o: { queueId?: number; duration?: number; dropRole?: boolean } = {}) => ({
    info: {
      queueId: o.queueId ?? 420, gameDuration: o.duration ?? 1800, gameEndTimestamp: 5, gameVersion: "16.23.712.1234",
      participants: Array.from({ length: 10 }, (_, i) => ({
        teamId: i < 5 ? 100 : 200, win: i < 5, championId: key(others[i]!), teamPosition: o.dropRole && i === 3 ? "" : pos[i % 5],
      })),
      teams: [{ bans: [{ championId: key("Yone") }, { championId: -1 }] }, { bans: [{ championId: key("Yone") }] }],
    },
  });
  it("zamienia mecz na wiersz z rolami, wynikiem i banami bez powtórzeń", () => {
    const m = tierMatchFromRaw("EUW1_1", raw(), "GOLD", CHAMP_ID_BY_KEY)!;
    expect(m.patch).toBe("16.23");
    expect(m.p).toHaveLength(10);
    expect(m.p[0]).toEqual(["Garen", "T", 1]);
    expect(m.p[9]).toEqual(["Thresh", "S", 0]);
    expect(m.bans).toEqual(["Yone"]);
  });
  it("odrzuca inne kolejki, remake'i i gry bez kompletu ról", () => {
    expect(tierMatchFromRaw("x", raw({ queueId: 440 }), "GOLD", CHAMP_ID_BY_KEY)).toBeNull();
    expect(tierMatchFromRaw("x", raw({ duration: 200 }), "GOLD", CHAMP_ID_BY_KEY)).toBeNull();
    expect(tierMatchFromRaw("x", raw({ dropRole: true }), "GOLD", CHAMP_ID_BY_KEY)).toBeNull();
  });
});
