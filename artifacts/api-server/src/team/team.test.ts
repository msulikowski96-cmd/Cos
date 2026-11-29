import { describe, expect, it } from "vitest";
import { aggregateMeta, champFromName, gameFromRow, splitList, teamProfile, teamsIn, type ProGame } from "./pro-meta";
import { summarizePlayer } from "./player";
import { compactMatch, type CompactMatch } from "./compact";
import { clearLeaguepediaCache, leagueGames } from "./leaguepedia";
import { workspaceSchema, emptyWorkspace } from "./store";

describe("nazwy championów z Leaguepedii", () => {
  it("mapuje nazwy z apostrofami, spacjami i wyjątki", () => {
    expect(champFromName("Kai'Sa")).toBe("Kaisa");
    expect(champFromName("Jarvan IV")).toBe("JarvanIV");
    expect(champFromName("K'Sante")).toBe("KSante");
    expect(champFromName("Nunu & Willump")).toBe("Nunu");
    expect(champFromName("Wukong")).toBe("MonkeyKing");
    expect(champFromName("Renata Glasc")).toBe("Renata");
    expect(champFromName("Dr. Mundo")).toBe("DrMundo");
    expect(champFromName("LeBlanc")).toBe("Leblanc");
  });
  it("nieznaną nazwę zostawia, a puste bany pomija", () => {
    expect(champFromName("Nowa Postać")).toBe("Nowa Postać");
    expect(splitList("None,None,Ahri,,-")).toEqual(["Ahri"]);
  });
});

const row = (o: Record<string, string>) => ({
  GameId: "G1", "DateTime UTC": "2026-09-20 17:13:00", Tournament: "LEC 2026 Summer", League: "LoL EMEA Championship", Patch: "16.18",
  Team1: "G2 Esports", Team2: "Fnatic", Winner: "1",
  Team1Picks: "K'Sante,Vi,Orianna,Jinx,Lulu", Team2Picks: "Renekton,Lee Sin,Ahri,Kalista,Nautilus",
  Team1Bans: "Yone,Skarner,Zed,None,None", Team2Bans: "Ambessa,Aurora,Smolder,None,None",
  ...o,
});

describe("gry pro", () => {
  it("Team1 to niebiescy, zwycięzca i data są czytane poprawnie", () => {
    const g = gameFromRow(row({}))!;
    expect(g.blue.team).toBe("G2 Esports");
    expect(g.winner).toBe("blue");
    expect(g.blue.picks[0]).toBe("KSante");
    expect(g.red.picks[1]).toBe("LeeSin");
    expect(g.blue.bans).toEqual(["Yone", "Skarner", "Zed"]);
    expect(new Date(g.date).toISOString()).toBe("2026-09-20T17:13:00.000Z");
  });
  it("odrzuca gry z niepełnym składem", () => {
    expect(gameFromRow(row({ Team2Picks: "Ahri" }))).toBeNull();
  });

  const games: ProGame[] = [
    gameFromRow(row({ GameId: "1" }))!,
    gameFromRow(row({ GameId: "2", Winner: "2" }))!,
    gameFromRow(row({ GameId: "3", "DateTime UTC": "2026-09-27 15:00:00", Team1: "Fnatic", Team2: "Karmine Corp", Team1Picks: "Renekton,Lee Sin,Ahri,Ezreal,Rell", Team2Picks: "Gnar,Vi,Taliyah,Jinx,Lulu", Team1Bans: "Orianna,None,None,None,None", Patch: "16.19" }))!,
  ];

  it("liczy obecność, win rate i role", () => {
    const m = aggregateMeta(games);
    expect(m.games).toBe(3);
    const ahri = m.champions.find((c) => c.id === "Ahri")!;
    expect(ahri.picks).toBe(3);
    expect(ahri.presence).toBe(100);
    expect(ahri.roles).toEqual({ M: 3 });
    const ori = m.champions.find((c) => c.id === "Orianna")!;
    expect(ori.picks + ori.bans).toBe(3);
    expect(ori.winRate).toBe(50);
    expect(m.patches).toEqual(["16.19", "16.18"]);
    expect(m.blueWinRate).toBeCloseTo(66.7, 1); // gra 1 i 3: niebiescy
    expect(m.champions[0]!.presence).toBeGreaterThanOrEqual(m.champions[m.champions.length - 1]!.presence);
  });

  it("profil drużyny: strony, picki według ról, bany własne i przeciwko", () => {
    const p = teamProfile(games, "fnatic");
    expect(p.team).toBe("Fnatic");
    expect(p.games).toBe(3);
    expect(p.wins).toBe(2); // przegrana w grze 1, wygrane w 2 (czerwoni) i 3 (niebiescy)
    expect(p.red).toEqual({ games: 2, wins: 1 });
    expect(p.blue).toEqual({ games: 1, wins: 1 });
    expect(p.picksByRole.T[0]).toEqual({ id: "Renekton", games: 3, wins: 2 });
    expect(p.picksByRole.A.map((x) => x.id).sort()).toEqual(["Ezreal", "Kalista"]);
    expect(p.bansAgainst[0]).toEqual({ id: "Yone", n: 2 });
    expect(p.recent[0]!.opponent).toBe("Karmine Corp");
    expect(teamsIn(games)[0]).toEqual({ name: "Fnatic", games: 3 });
  });
});

describe("pobieranie z Leaguepedii", () => {
  it("stronicuje, łączy duplikaty i trzyma wynik w pamięci", async () => {
    clearLeaguepediaCache();
    let calls = 0;
    const fake = (async (url: string) => {
      calls++;
      const offset = Number(new URL(url).searchParams.get("offset"));
      const where = new URL(url).searchParams.get("where")!;
      expect(where).toContain("T.League = 'LoL EMEA Championship'");
      const rows = offset === 0 ? Array.from({ length: 500 }, (_, i) => ({ title: row({ GameId: `g${i}` }) })) : [{ title: row({ GameId: "g1" }) }, { title: row({ GameId: "extra" }) }];
      return new Response(JSON.stringify({ cargoquery: rows }), { status: 200 });
    }) as typeof fetch;
    const first = await leagueGames("lec", 90, fake);
    expect(first).toHaveLength(501);
    await leagueGames("lec", 90, fake);
    expect(calls).toBe(2);
  });
  it("nieznana liga i błąd API dają czytelny komunikat", async () => {
    clearLeaguepediaCache();
    await expect(leagueGames("nie-ma", 90)).rejects.toThrow("Nieznana liga");
    const broken = (async () => new Response(JSON.stringify({ error: { info: "zła kolumna" } }), { status: 200 })) as typeof fetch;
    await expect(leagueGames("lck", 90, broken)).rejects.toThrow("zła kolumna");
  });
});

function raw(over: { me?: Record<string, unknown>; end?: number; duration?: number } = {}) {
  const base = (puuid: string, teamId: number, champ: number, pos: string, win: boolean) => ({
    puuid, teamId, championId: champ, teamPosition: pos, win, kills: 2, deaths: 2, assists: 2, totalMinionsKilled: 150, neutralMinionsKilled: 0,
    totalDamageDealtToChampions: 15000, goldEarned: 10000, visionScore: 20,
  });
  return {
    info: {
      queueId: 420, gameDuration: over.duration ?? 1800, gameEndTimestamp: over.end ?? Date.UTC(2026, 10, 28), gameVersion: "16.23.1.123",
      participants: [
        { ...base("ME", 100, 266, "TOP", true), kills: 6, deaths: 1, assists: 4, ...over.me },
        base("A", 100, 64, "JUNGLE", true), base("B", 100, 103, "MIDDLE", true), base("C", 100, 222, "BOTTOM", true), base("D", 100, 117, "UTILITY", true),
        base("E", 200, 58, "TOP", false), base("F", 200, 59, "JUNGLE", false), base("G", 200, 238, "MIDDLE", false), base("H", 200, 51, "BOTTOM", false), base("I", 200, 412, "UTILITY", false),
      ],
    },
  };
}

describe("raport gracza", () => {
  it("skraca mecz do potrzebnych pól, z rolami i ID championów", () => {
    const m = compactMatch("EUW1_1", raw())!;
    expect(m.patch).toBe("16.23");
    expect(m.participants).toHaveLength(10);
    expect(m.participants[0]).toMatchObject({ champ: "Aatrox", role: "T", win: true, cs: 150 });
    expect(m.remake).toBe(false);
    expect(compactMatch("x", raw({ duration: 200 }))!.remake).toBe(true);
  });

  it("liczy pulę, formę, KP i nowe picki; pomija remake'i", () => {
    const now = Date.UTC(2026, 10, 29);
    const matches: CompactMatch[] = [
      compactMatch("1", raw({ end: now - 86_400_000 }))!,
      compactMatch("2", raw({ end: now - 2 * 86_400_000, me: { win: false, championId: 122 } }))!,
      compactMatch("3", raw({ end: now - 3 * 86_400_000 }))!,
      compactMatch("4", raw({ duration: 200 }))!,
    ];
    const r = summarizePlayer("ME", { gameName: "Gracz", tagLine: "EUW" }, "euw1", matches, [{ championId: 266, championLevel: 10, championPoints: 300_000, lastPlayTime: now }], [
      { queueType: "RANKED_SOLO_5x5", tier: "GOLD", rank: "I", leaguePoints: 40, wins: 50, losses: 45 },
    ], 4, now);
    expect(r.games).toBe(3);
    expect(r.wins).toBe(2);
    expect(r.form).toEqual(["W", "L", "W"]);
    expect(r.mainRole).toBe("T");
    expect(r.champions[0]).toMatchObject({ id: "Aatrox", games: 2, wins: 2, winRate: 100, role: "T", masteryPoints: 300_000 });
    expect(r.newPicks).toEqual(["Darius"]);
    // w każdej grze: zabójstwa drużyny 6 + 4×2 = 14, udział (6+4)/14
    expect(r.killParticipation).toBeCloseTo((10 / 14) * 100, 0);
    expect(r.ranks[0]).toMatchObject({ queue: "solo", tier: "GOLD", division: "I" });
    expect(r.sampleNote).toContain("3 z 4");
  });
});

describe("zapis przestrzeni trenera", () => {
  it("pusta przestrzeń jest poprawna, zły Riot ID i za długie listy są odrzucane", () => {
    expect(workspaceSchema.safeParse(emptyWorkspace()).success).toBe(true);
    const ws = emptyWorkspace();
    ws.roster.players.push({ riotId: "bez taga", role: "T" });
    expect(workspaceSchema.safeParse(ws).success).toBe(false);
    const ok = emptyWorkspace();
    ok.roster.players.push({ riotId: "Gracz#EUW", role: "T" });
    ok.opponents.push({ id: "o1", name: "Rywal", region: "euw1", players: [], banPlan: Array(11).fill("Ahri"), notes: "" });
    expect(workspaceSchema.safeParse(ok).success).toBe(false);
  });
});
