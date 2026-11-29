import { describe, expect, it } from "vitest";
import { emptyDraft, type Draft } from "./analysis";
import { fearlessBlocked, fearlessConflicts, nextOurSide, seriesOver, seriesScore, suggestBans, type SeriesGame } from "./team";

const NOW = Date.UTC(2026, 10, 29);
const day = 86_400_000;

describe("propozycje banów ze scoutingu", () => {
  it("wyżej stawia championa granego dużo, skutecznie i niedawno", () => {
    const bans = suggestBans(
      [
        {
          name: "Top rywala",
          champions: [
            { id: "Aatrox", games: 9, wins: 7, lastPlayed: NOW - day, masteryPoints: 400_000 },
            { id: "Garen", games: 1, wins: 0, lastPlayed: NOW - 40 * day, masteryPoints: 5_000 },
          ],
        },
      ],
      { now: NOW },
    );
    expect(bans[0]!.id).toBe("Aatrox");
    expect(bans[0]!.score).toBeGreaterThan(bans[1]!.score * 3);
    expect(bans[0]!.reasons[0]).toMatchObject({ player: "Top rywala", games: 9, winRate: 78 });
  });

  it("sumuje championa wspólnego dla dwóch rywali i pomija wykluczonych", () => {
    const bans = suggestBans(
      [
        { name: "A", champions: [{ id: "Ahri", games: 4, wins: 2, lastPlayed: NOW, masteryPoints: null }, { id: "Zed", games: 6, wins: 3, lastPlayed: NOW, masteryPoints: null }] },
        { name: "B", champions: [{ id: "Ahri", games: 4, wins: 2, lastPlayed: NOW, masteryPoints: null }] },
      ],
      { now: NOW, exclude: ["Zed"] },
    );
    expect(bans.map((b) => b.id)).toEqual(["Ahri"]);
    expect(bans[0]!.reasons).toHaveLength(2);
  });

  it("jedna wygrana gra nie przebija stałej puli (wygładzanie win rate)", () => {
    const [first] = suggestBans([{ name: "A", champions: [{ id: "Teemo", games: 1, wins: 1, lastPlayed: NOW, masteryPoints: null }, { id: "Orianna", games: 10, wins: 5, lastPlayed: NOW, masteryPoints: null }] }], { now: NOW });
    expect(first!.id).toBe("Orianna");
  });
});

const d = (blue: (string | null)[], red: (string | null)[]): Draft => ({ ...emptyDraft(), blue, red });

describe("fearless draft", () => {
  const series: SeriesGame[] = [
    { ourSide: "blue", draft: d(["KSante", "Vi", "Orianna", "Jinx", "Lulu"], ["Renekton", "LeeSin", "Ahri", "Kalista", "Nautilus"]), result: "loss" },
    { ourSide: "red", draft: d([null, null, null, null, null], [null, null, null, null, null]), result: null },
  ];

  it("hard: w grze 2 nikt nie może wybrać championów z gry 1", () => {
    const forUs = fearlessBlocked(series, 1, "red", "hard");
    const forThem = fearlessBlocked(series, 1, "blue", "hard");
    for (const m of [forUs, forThem]) {
      expect(m.size).toBe(10);
      expect(m.has("Orianna") && m.has("Ahri")).toBe(true);
    }
    expect(forUs.get("Orianna")).toBe("Gra 1 · my");
    expect(forUs.get("Ahri")).toBe("Gra 1 · rywal");
  });

  it("soft: blokuje tylko własne picki, także po zmianie strony", () => {
    // w grze 2 gramy po czerwonej, a w grze 1 byliśmy niebiescy
    const forUs = fearlessBlocked(series, 1, "red", "soft");
    expect([...forUs.keys()].sort()).toEqual(["Jinx", "KSante", "Lulu", "Orianna", "Vi"]);
    const forThem = fearlessBlocked(series, 1, "blue", "soft");
    expect(forThem.has("Ahri")).toBe(true);
    expect(forThem.has("Orianna")).toBe(false);
  });

  it("off i pierwsza gra: nic nie jest zablokowane, bany się nie liczą", () => {
    expect(fearlessBlocked(series, 1, "red", "off").size).toBe(0);
    expect(fearlessBlocked(series, 0, "blue", "hard").size).toBe(0);
    const withBans: SeriesGame[] = [{ ...series[0]!, draft: { ...series[0]!.draft, blueBans: ["Yone", null, null, null, null] } }, series[1]!];
    expect(fearlessBlocked(withBans, 1, "red", "hard").has("Yone")).toBe(false);
  });

  it("wykrywa pick łamiący zasadę po zmianie wcześniejszej gry", () => {
    const broken: SeriesGame[] = [series[0]!, { ...series[1]!, draft: d(["Ahri", null, null, null, null], [null, null, null, null, null]) }];
    expect(fearlessConflicts(broken, "hard")).toEqual([{ game: 1, side: "blue", id: "Ahri", reason: "Gra 1 · rywal" }]);
    // w soft rywal (niebiescy w grze 2) grał Ahri w grze 1, więc też nie może
    expect(fearlessConflicts(broken, "soft")).toHaveLength(1);
    expect(fearlessConflicts(broken, "off")).toHaveLength(0);
  });
});

describe("przebieg serii", () => {
  const g = (result: "win" | "loss" | null): SeriesGame => ({ ourSide: "blue", draft: emptyDraft(), result });
  it("liczy wynik i koniec serii dla Bo1, Bo3 i Bo5", () => {
    expect(seriesScore([g("win"), g("loss"), g(null)])).toEqual({ wins: 1, losses: 1 });
    expect(seriesOver([g("win")], 1)).toBe(true);
    expect(seriesOver([g("win"), g("loss")], 3)).toBe(false);
    expect(seriesOver([g("win"), g("win")], 3)).toBe(true);
    expect(seriesOver([g("loss"), g("loss"), g("win")], 5)).toBe(false);
  });
  it("po porażce bierzemy niebieską stronę, po wygranej wybiera rywal", () => {
    expect(nextOurSide(g("loss"))).toBe("blue");
    expect(nextOurSide({ ...g("win"), ourSide: "blue" })).toBe("red");
    expect(nextOurSide({ ...g(null), ourSide: "red" })).toBe("red");
  });
});
