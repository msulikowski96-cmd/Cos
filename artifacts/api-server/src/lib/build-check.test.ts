import { describe, expect, it } from "vitest";
import { checkBuild, promptCatalog } from "./build-check";
import { norm, type GameData } from "./game-data";
import { enemyProfile } from "@workspace/draft-core";

const item = (id: string, en: string, pl: string, gold = 3000) => ({ id, en, pl, gold, icon: `i/${id}.png` });
const runes = new Map(
  [
    ["Conqueror", "Zdobywca", "Precision", 0], ["Lethal Tempo", "Śmiertelne Tempo", "Precision", 0],
    ["Triumph", "Triumf", "Precision", 1], ["Legend: Alacrity", "Legenda: Żwawość", "Precision", 2], ["Last Stand", "Ostatni Bastion", "Precision", 3], ["Cut Down", "Powalenie", "Precision", 3],
    ["Electrocute", "Elektrokucja", "Domination", 0], ["Sudden Impact", "Nagłe Uderzenie", "Domination", 1],
    ["Grasp of the Undying", "Uścisk Nieumarłych", "Resolve", 0], ["Second Wind", "Drugi Oddech", "Resolve", 1], ["Unflinching", "Niezachwianie", "Resolve", 3], ["Bone Plating", "Kościana Płytka", "Resolve", 2],
  ].map(([en, pl, path, slot]) => [norm(en as string), { en: en as string, pl: pl as string, icon: "r.png", path: path as string, slot: slot as number }]),
);
const data: GameData = {
  version: "16.23.1",
  patch: "16.23",
  legendary: [item("6692", "Eclipse", "Zaćmienie"), item("6610", "Sundered Sky", "Rozdarte Niebo"), item("6333", "Death's Dance", "Taniec Śmierci"), item("3156", "Maw of Malmortius", "Paszcza Malmortiusa"), item("3026", "Guardian Angel", "Anioł Stróż")],
  boots: [item("3047", "Plated Steelcaps", "Pancerniaki", 1200), item("3111", "Mercury's Treads", "Obuwie Merkurego", 1250)],
  paths: [
    { en: "Precision", pl: "Precyzja", icon: "p.png", keystones: ["Conqueror", "Lethal Tempo"], rows: [["Triumph"], ["Legend: Alacrity"], ["Last Stand", "Cut Down"]] },
    { en: "Resolve", pl: "Determinacja", icon: "res.png", keystones: ["Grasp of the Undying"], rows: [["Second Wind"], ["Bone Plating"], ["Unflinching"]] },
    { en: "Domination", pl: "Dominacja", icon: "d.png", keystones: ["Electrocute"], rows: [["Sudden Impact"], [], []] },
  ],
  runes,
  spells: new Map([["flash", { en: "Flash", pl: "Błysk", icon: "f.png" }], ["ignite", { en: "Ignite", pl: "Podpalenie", icon: "ig.png" }]]),
  champEn: { Ahri: "Ahri" },
};

const good = {
  summoners: { primary: "Flash", secondary: "Ignite" },
  runes: { primary_path: "Precision", primary_keystone: "Conqueror", primary_runes: ["Triumph", "Legend: Alacrity", "Last Stand"], secondary_path: "Resolve", secondary_runes: ["Second Wind", "Unflinching"], shards: ["Adaptive Force", "Adaptive Force", "Health Scaling"] },
  build: { boots: "Plated Steelcaps", boots_reason: "4 AD", core_items: [{ name: "Eclipse", reason: "a" }, { name: "sundered sky", reason: "b" }, { name: "Death's Dance", reason: "c" }], situational_items: [{ name: "Maw of Malmortius", reason: "d" }] },
};

describe("sprawdzanie buildu od AI", () => {
  it("poprawny build: polskie nazwy, ikony, brak problemów", () => {
    const { build, problems } = checkBuild(good, data);
    expect(problems).toEqual([]);
    expect(build.boots).toMatchObject({ id: "3047", name: "Pancerniaki" });
    expect(build.core.map((i) => i.name)).toEqual(["Zaćmienie", "Rozdarte Niebo", "Taniec Śmierci"]);
    expect(build.runes.primary!.keystone!.name).toBe("Zdobywca");
    expect(build.runes.secondary!.runes.map((r) => r.name)).toEqual(["Drugi Oddech", "Niezachwianie"]);
    expect(build.runes.shards).toEqual(["Siła adaptacyjna", "Siła adaptacyjna", "Skalujące zdrowie"]);
    expect(build.summoners.map((s) => s.name)).toEqual(["Błysk", "Podpalenie"]);
  });

  it("odrzuca zmyślone i powtórzone przedmioty oraz nieistniejące buty", () => {
    const { build, problems } = checkBuild({ ...good, build: { ...good.build, boots: "Boots of Mobility", core_items: [{ name: "Eclipse" }, { name: "Eclipse" }, { name: "Infinity Blade of Doom" }, { name: "Guardian Angel" }] } }, data);
    expect(build.core.map((i) => i.en)).toEqual(["Eclipse", "Guardian Angel"]);
    expect(build.dropped).toEqual(["Boots of Mobility", "Infinity Blade of Doom"]);
    expect(problems.some((p) => p.startsWith("buty"))).toBe(true);
    expect(problems.some((p) => p.includes("za mało"))).toBe(true);
  });

  it("runa kluczowa z innej ścieżki, dwie runy z jednego rzędu i ta sama ścieżka drugorzędna to błędy", () => {
    const { build, problems } = checkBuild({ ...good, runes: { ...good.runes, primary_keystone: "Electrocute", primary_runes: ["Last Stand", "Cut Down"], secondary_path: "Precision" } }, data);
    expect(build.runes.primary!.keystone).toBeNull();
    expect(build.runes.primary!.runes).toHaveLength(1);
    expect(build.runes.secondary).toBeNull();
    expect(problems.length).toBeGreaterThanOrEqual(3);
  });

  it("fragment w złym rzędzie jest pomijany", () => {
    const { build } = checkBuild({ ...good, runes: { ...good.runes, shards: ["Move Speed", "Adaptive Force", "Health"] } }, data);
    expect(build.runes.shards).toEqual(["Siła adaptacyjna", "Zdrowie"]);
  });

  it("lista dla AI zawiera patch, przedmioty i runy", () => {
    const c = promptCatalog(data);
    expect(c).toContain("PATCH 16.23");
    expect(c).toContain("Sundered Sky");
    expect(c).toContain("Precision: kluczowe [Conqueror, Lethal Tempo]");
  });
});

describe("profil drużyny wroga", () => {
  it("zabójcy AD: pancerz i przetrwanie wejścia", () => {
    const p = enemyProfile(["Zed", "Talon", "Draven", "Renekton", "LeeSin"]);
    expect(p.ad).toBeGreaterThanOrEqual(65);
    expect(p.needs.map((n) => n.id)).toEqual(expect.arrayContaining(["armor", "survive_burst"]));
  });
  it("magowie i tanki z kontrolą: odporność na magię, nieustępliwość, przebicie", () => {
    const ids = enemyProfile(["Ahri", "Syndra", "Lulu", "Malphite", "Amumu"]).needs.map((n) => n.id);
    expect(ids).toEqual(expect.arrayContaining(["mr", "tenacity", "penetration"]));
  });
  it("jeden wróg to za mało na wnioski", () => {
    expect(enemyProfile(["Garen", null, null, null, null]).needs).toEqual([]);
  });
});
