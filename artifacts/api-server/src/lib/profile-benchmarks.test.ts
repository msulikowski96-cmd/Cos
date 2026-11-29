import { describe, expect, it } from "vitest";
import { computeIndependentAnalysisV2, derive, type MatchDataV2 } from "./analysis-engine-v2";
import { toMatchDataV2 } from "./match-data-v2";
import { BENCH_META, RANK_MODEL, RANK_VALIDATION, benchGroupForTier, estimateRank, targetsFor, tierMeansFor } from "./profile-benchmarks";
import { RANK_FEATURES, rankFeatures } from "./rank-features";

const ROLES = ["TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY"] as const;

/** Gra o zadanych parametrach na minutę (30 minut); resztę pól wypełnia wartościami neutralnymi. */
function game(over: Partial<MatchDataV2> & { role?: string; csMin?: number; dpm?: number; kpPct?: number; deathsPer10?: number; kda?: number; visionMin?: number } = {}): MatchDataV2 {
  const minutes = 30;
  const deaths = Math.round(((over.deathsPer10 ?? 2.2) * minutes) / 10);
  const kda = over.kda ?? 2.6;
  const ka = Math.round(kda * Math.max(deaths, 1));
  const teamKills = Math.max(Math.round(ka / ((over.kpPct ?? 40) / 100)), ka);
  const { role, csMin, dpm, kpPct, deathsPer10, kda: _k, visionMin, ...rest } = over;
  void kpPct; void deathsPer10; void _k;
  return {
    matchId: "T_" + Math.random().toString(36).slice(2), gameMode: "CLASSIC", gameDuration: minutes * 60, gameEndTimestamp: 1, win: true, championName: "Test",
    kills: Math.round(ka * 0.5), deaths, assists: ka - Math.round(ka * 0.5), totalDamageDealt: Math.round((dpm ?? 850) * minutes), goldEarned: 12000,
    cs: Math.round((csMin ?? 6.5) * minutes), visionScore: Math.round((visionMin ?? 0.8) * minutes), teamKills, teamDamageDealt: Math.round((dpm ?? 850) * minutes * 4),
    doubleKills: 0, tripleKills: 0, quadraKills: 0, pentaKills: 0, wardsPlaced: 10, wardsKilled: 3, controlWardsPlaced: 2, damageTaken: 20000, selfMitigatedDamage: 8000,
    soloKills: 1, turretKills: 1, firstBloodKill: false, firstBloodAssist: false, objectivesStolen: 0, teamPosition: role ?? "TOP", physicalDamage: 10000, magicDamage: 5000,
    trueDamage: 500, timeSpentDead: 200, longestTimeAlive: 600, dragonKills: 0, inhibitorKills: 0, bountyGold: 0, maxCsAdvantage: 5, skillshotsLanded: 20, skillshotsDodged: 20,
    teamDamagePct: 25, enemyMissedCS: 10, goldPerMinute: 400, teamTurretKills: 4, teamObjectivesStolen: 0, hadAfkTeammate: false, wasAfk: false,
    ...rest,
  };
}

describe("grupy rang", () => {
  it("mapuje rangi z aplikacji na grupy z próbki, bez rozróżniania wielkości liter", () => {
    expect(benchGroupForTier("GOLD")).toBe("GOLD");
    expect(benchGroupForTier("gold")).toBe("GOLD");
    expect(benchGroupForTier("IRON")).toBe("BRONZE"); // brak danych dla Iron — najbliższa grupa
    for (const t of ["MASTER", "GRANDMASTER", "CHALLENGER"]) expect(benchGroupForTier(t)).toBe("MASTER_PLUS");
  });
  it("nieznane wartości nie przechodzą", () => {
    for (const t of [undefined, null, "", "UNRANKED", "PLATINUM2", 3, {}]) expect(benchGroupForTier(t)).toBeNull();
  });
});

describe("wartości z danych", () => {
  it("średnie rang rosną z rangą tam, gdzie dane to pokazują (CS lanerów, wizja supporta)", () => {
    for (const r of ["TOP", "MIDDLE", "BOTTOM"] as const) expect(tierMeansFor(r, "MASTER_PLUS").csPerMin, r).toBeGreaterThan(tierMeansFor(r, "BRONZE").csPerMin + 0.5);
    expect(tierMeansFor("UTILITY", "MASTER_PLUS").visionPerMin).toBeGreaterThan(tierMeansFor("UTILITY", "BRONZE").visionPerMin + 0.5);
  });
  it("cele ról są dodatnie i leżą na górnej ćwiartce: wyżej niż średnia (przy śmierciach niżej)", () => {
    for (const r of ROLES) {
      const t = targetsFor(r);
      for (const [k, v] of Object.entries(t)) expect(v, `${r}.${k}`).toBeGreaterThan(0);
      const mid = tierMeansFor(r, "GOLD");
      expect(t.killParticipation, r).toBeGreaterThan(mid.killParticipation);
      expect(t.deathsPer10, r).toBeLessThan(mid.deathsPer10);
    }
  });
  it("nieznana rola dostaje średnią z ról zamiast błędu", () => {
    expect(targetsFor("").csPerMin).toBeGreaterThan(0);
    expect(tierMeansFor("", "GOLD").kda).toBeGreaterThan(0);
  });
  it("próbka kalibracyjna jest wystarczająca i model bije stałą odpowiedź", () => {
    expect(BENCH_META.matches).toBeGreaterThanOrEqual(250);
    expect(RANK_MODEL.accuracy.mae).toBeLessThan(RANK_MODEL.accuracy.trivialMae);
    expect(RANK_MODEL.features).toEqual(RANK_FEATURES);
  });
  it("na prawdziwych profilach spoza próbki uczącej model bije stałą odpowiedź", () => {
    expect(RANK_VALIDATION).not.toBeNull();
    expect(RANK_VALIDATION!.players).toBeGreaterThanOrEqual(20);
    expect(RANK_VALIDATION!.mae).toBeLessThan(RANK_VALIDATION!.trivialMae);
  });
});

describe("porównanie z rangą w silniku", () => {
  const goldTop = tierMeansFor("TOP", "GOLD");
  const games = Array.from({ length: 20 }, () => game({ role: "TOP", csMin: goldTop.csPerMin, dpm: goldTop.damagePerMin, kpPct: goldTop.killParticipation, deathsPer10: goldTop.deathsPer10, kda: goldTop.kda }));
  const diff = (a: ReturnType<typeof computeIndependentAnalysisV2>, stat: string) => a.rankBenchmarks.find((b) => b.stat === stat)!;

  it("gracz o średnich Złota na topie wypada około zera względem rangi Gold", () => {
    const a = computeIndependentAnalysisV2(games, { tier: "GOLD" });
    expect(a.benchmarkTier).toBe("GOLD");
    expect(a.benchmarkSource).toBe("actual");
    expect(diff(a, "CS/min").tierAvg).toBeCloseTo(goldTop.csPerMin, 1);
    expect(Math.abs(diff(a, "CS/min").pctDiff)).toBeLessThan(3);
    expect(Math.abs(diff(a, "Obrażenia/min").pctDiff)).toBeLessThan(2);
  });
  it("ten sam gracz względem Master+ jest poniżej średniej w CS (rzeczywista ranga zmienia porównanie)", () => {
    const a = computeIndependentAnalysisV2(games, { tier: "CHALLENGER" });
    expect(a.benchmarkTier).toBe("CHALLENGER");
    expect(diff(a, "CS/min").pctDiff).toBeLessThan(-5);
  });
  it("bez rangi porównuje z rangą oszacowaną i mówi o tym", () => {
    const a = computeIndependentAnalysisV2(games);
    expect(a.benchmarkSource).toBe("estimated");
    expect(typeof a.benchmarkTier).toBe("string");
  });
  it("nieznana ranga jest ignorowana, jak brak rangi", () => {
    expect(computeIndependentAnalysisV2(games, { tier: "UNRANKED" }).benchmarkSource).toBe("estimated");
  });
  it("przy śmierciach plus znaczy mniej śmierci niż średnia, a nie więcej", () => {
    const deadly = Array.from({ length: 20 }, () => game({ role: "TOP", deathsPer10: goldTop.deathsPer10 * 1.5 }));
    const careful = Array.from({ length: 20 }, () => game({ role: "TOP", deathsPer10: goldTop.deathsPer10 * 0.6 }));
    expect(diff(computeIndependentAnalysisV2(deadly, { tier: "GOLD" }), "Śmierci/10 min").pctDiff).toBeLessThan(-20);
    expect(diff(computeIndependentAnalysisV2(careful, { tier: "GOLD" }), "Śmierci/10 min").pctDiff).toBeGreaterThan(20);
  });
  it("support jest porównywany w wizji, nie w CS", () => {
    const sup = Array.from({ length: 20 }, () => game({ role: "UTILITY", csMin: 1.2, visionMin: 2.4 }));
    const stats = computeIndependentAnalysisV2(sup, { tier: "GOLD" }).rankBenchmarks.map((b) => b.stat);
    expect(stats).toContain("Wizja/min");
    expect(stats).not.toContain("CS/min");
  });
});

describe("szacowanie rangi", () => {
  const adc = (csMin: number, deathsPer10: number, kda: number) =>
    Array.from({ length: 20 }, () => derive(game({ role: "BOTTOM", csMin, dpm: 900, deathsPer10, kda, kpPct: 47 })));

  it("lepsze statystyki dają wyższy indeks (kierunek zgodny z danymi)", () => {
    const strong = estimateRank(adc(9, 2, 4))!;
    const weak = estimateRank(adc(4.5, 2.6, 2))!;
    expect(strong.index).toBeGreaterThan(weak.index);
  });
  it("grube różnice w CS przesuwają szacunek o co najmniej rangę", () => {
    const tiers = ["IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER"];
    const lo = tiers.indexOf(estimateRank(adc(4.5, 2.3, 2.5))!.tier);
    const hi = tiers.indexOf(estimateRank(adc(9, 2.3, 2.5))!.tier);
    expect(hi - lo).toBeGreaterThanOrEqual(1);
  });
  it("gry bez rozpoznanej roli nie dają szacunku, a profil mówi o tym wprost", () => {
    const noRole = Array.from({ length: 12 }, () => game({ teamPosition: "" }));
    expect(estimateRank(noRole.map(derive))).toBeNull();
    const a = computeIndependentAnalysisV2(noRole);
    expect(a.predictedTier.tier).toBe("UNRANKED");
    expect(a.predictedTier.confidence).toBe("Niska");
  });
  it("pewność nigdy nie jest „Wysoka”, a przy małej próbce jest niska", () => {
    const many = computeIndependentAnalysisV2(Array.from({ length: 20 }, () => game({ role: "TOP" })));
    expect(many.predictedTier.confidence).not.toBe("Wysoka");
    const few = computeIndependentAnalysisV2(Array.from({ length: 5 }, () => game({ role: "TOP" })));
    expect(few.predictedTier.confidence).toBe("Niska");
  });
  it("nie udaje dokładności: bez dywizji i LP", () => {
    const p = computeIndependentAnalysisV2(Array.from({ length: 20 }, () => game({ role: "TOP" }))).predictedTier;
    expect(p.division).toBe("");
    expect(p.lp).toBe(0);
  });
  it("cechy modelu liczą się tak samo w kalibracji i w silniku", () => {
    const d = derive(game({ role: "MIDDLE" }));
    expect(rankFeatures(d)).toHaveLength(RANK_FEATURES.length);
  });
});

describe("mapowanie meczu z API Riot", () => {
  const participant = (over: Record<string, unknown> = {}) => ({
    puuid: "P", teamId: 100, teamPosition: "BOTTOM", championName: "Jinx", win: true, kills: 5, deaths: 2, assists: 7, totalDamageDealtToChampions: 20000, goldEarned: 11000,
    totalMinionsKilled: 200, neutralMinionsKilled: 10, visionScore: 20, challenges: { skillshotsHit: 23, skillshotsDodged: 21 }, ...over,
  });
  const match = (p: object) => ({ info: { gameMode: "CLASSIC", gameDuration: 1800, gameEndTimestamp: 1, participants: [p, { ...participant(), puuid: "Q" }] } });

  it("trafienia skillshotów czytamy z pola skillshotsHit (poprzednio zawsze 0)", () => {
    const m = toMatchDataV2(match(participant()), "P", "EUW1_1")!;
    expect(m.skillshotsLanded).toBe(23);
    expect(m.skillshotsDodged).toBe(21);
  });
  it("pomija Arenę i graczy spoza meczu", () => {
    expect(toMatchDataV2({ info: { gameMode: "CHERRY", participants: [] } }, "P", "x")).toBeNull();
    expect(toMatchDataV2(match(participant()), "NIE_MA", "x")).toBeNull();
  });
  it("celność skillshotów w profilu nie jest już zerowa", () => {
    const games = Array.from({ length: 12 }, () => toMatchDataV2(match(participant()), "P", "EUW1_1")!);
    const a = computeIndependentAnalysisV2(games);
    expect(a.skillshotStats.avgLanded).toBeGreaterThan(0);
    expect(a.skillshotStats.hitRate).toBeGreaterThan(0);
  });
});

describe("uwagi z przeglądu", () => {
  it("pewność szacunku liczy się z gier użytych przez model, a nie ze wszystkich", () => {
    const mixed = [game({ role: "TOP" }), ...Array.from({ length: 19 }, () => game({ teamPosition: "" }))];
    const a = computeIndependentAnalysisV2(mixed);
    expect(a.predictedTier.confidence).toBe("Niska");
  });
  it("bez rangi i bez gier z rolą porównanie jest oznaczone jako domyślne", () => {
    const a = computeIndependentAnalysisV2(Array.from({ length: 12 }, () => game({ teamPosition: "" })));
    expect(a.benchmarkSource).toBe("default");
  });
});
