// Dane gry z Data Dragon (Riot): bieżący patch, przedmioty, buty, runy i czary przywoływacza po angielsku i polsku.
// Służą do podania AI listy prawdziwych przedmiotów i do sprawdzenia, czy odpowiedź ich nie zmyśliła.
const DD = "https://ddragon.leagueoflegends.com";
const TTL_MS = 12 * 3600_000;

export interface ItemInfo {
  id: string;
  en: string;
  pl: string;
  gold: number;
  icon: string;
}

export interface RuneInfo {
  en: string;
  pl: string;
  icon: string;
  path: string;
  /** 0 = rune kluczowa, 1–3 = kolejne rzędy */
  slot: number;
}

export interface PathInfo {
  en: string;
  pl: string;
  icon: string;
  keystones: string[];
  rows: string[][];
}

export interface GameData {
  version: string;
  /** np. "16.23" */
  patch: string;
  legendary: ItemInfo[];
  boots: ItemInfo[];
  paths: PathInfo[];
  runes: Map<string, RuneInfo>;
  spells: Map<string, { en: string; pl: string; icon: string }>;
  champEn: Record<string, string>;
}

export const norm = (s: string) => s.toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/[^a-z0-9]/g, "");

/** Fragmenty statystyk (nie ma ich w Data Dragon). Rząd 1: atak, 2: elastyczny, 3: obrona. */
export const SHARDS: { en: string; pl: string; rows: number[] }[] = [
  { en: "Adaptive Force", pl: "Siła adaptacyjna", rows: [1, 2] },
  { en: "Attack Speed", pl: "Prędkość ataku", rows: [1] },
  { en: "Ability Haste", pl: "Przyspieszenie umiejętności", rows: [1] },
  { en: "Move Speed", pl: "Prędkość ruchu", rows: [2] },
  { en: "Health Scaling", pl: "Skalujące zdrowie", rows: [2, 3] },
  { en: "Health", pl: "Zdrowie", rows: [3] },
  { en: "Tenacity and Slow Resist", pl: "Nieustępliwość i odporność na spowolnienia", rows: [3] },
];

const SPELLS_ALLOWED = ["SummonerFlash", "SummonerDot", "SummonerTeleport", "SummonerHeal", "SummonerExhaust", "SummonerBoost", "SummonerSmite", "SummonerBarrier", "SummonerHaste", "SummonerMana", "SummonerCleanse"];

async function json<T>(url: string, fetchImpl: typeof fetch): Promise<T> {
  const r = await fetchImpl(url, { signal: AbortSignal.timeout(20_000) });
  if (!r.ok) throw new Error(`Data Dragon ${r.status}`);
  return (await r.json()) as T;
}

export async function loadGameData(fetchImpl: typeof fetch = fetch): Promise<GameData> {
  const [version] = await json<string[]>(`${DD}/api/versions.json`, fetchImpl);
  const base = `${DD}/cdn/${version}`;
  const [itemsEn, itemsPl, runesEn, runesPl, spellsEn, spellsPl, champs] = await Promise.all([
    json<any>(`${base}/data/en_US/item.json`, fetchImpl),
    json<any>(`${base}/data/pl_PL/item.json`, fetchImpl),
    json<any[]>(`${base}/data/en_US/runesReforged.json`, fetchImpl),
    json<any[]>(`${base}/data/pl_PL/runesReforged.json`, fetchImpl),
    json<any>(`${base}/data/en_US/summoner.json`, fetchImpl),
    json<any>(`${base}/data/pl_PL/summoner.json`, fetchImpl),
    json<any>(`${base}/data/en_US/champion.json`, fetchImpl),
  ]);

  const legendary: ItemInfo[] = [];
  const boots: ItemInfo[] = [];
  const seen = new Set<string>();
  for (const [id, d] of Object.entries<any>(itemsEn.data)) {
    if (!d.maps?.["11"] || !d.gold?.purchasable || d.requiredChampion || d.requiredAlly || d.inStore === false) continue;
    if ((d.tags ?? []).includes("Consumable") || (d.tags ?? []).includes("Trinket")) continue;
    const info: ItemInfo = { id, en: d.name, pl: itemsPl.data[id]?.name ?? d.name, gold: d.gold.total, icon: `${base}/img/item/${id}.png` };
    if (seen.has(norm(info.en))) continue;
    if ((d.tags ?? []).includes("Boots") && (d.depth ?? 1) === 2) {
      boots.push(info);
      seen.add(norm(info.en));
    } else if (!d.into?.length && d.gold.total >= 2200) {
      legendary.push(info);
      seen.add(norm(info.en));
    }
  }

  const runes = new Map<string, RuneInfo>();
  const paths: PathInfo[] = runesEn.map((p: any, i: number) => {
    const pp = runesPl.find((x: any) => x.id === p.id) ?? runesPl[i];
    const rows: string[][] = p.slots.map((s: any) => s.runes.map((r: any) => r.name));
    p.slots.forEach((s: any, slot: number) =>
      s.runes.forEach((r: any) => {
        const plName = pp?.slots?.[slot]?.runes?.find((x: any) => x.id === r.id)?.name ?? r.name;
        runes.set(norm(r.name), { en: r.name, pl: plName, icon: `${DD}/cdn/img/${r.icon}`, path: p.name, slot });
      }),
    );
    return { en: p.name, pl: pp?.name ?? p.name, icon: `${DD}/cdn/img/${p.icon}`, keystones: rows[0]!, rows: rows.slice(1) };
  });

  const spells = new Map<string, { en: string; pl: string; icon: string }>();
  for (const id of SPELLS_ALLOWED) {
    const d = spellsEn.data[id];
    if (!d) continue;
    spells.set(norm(d.name), { en: d.name, pl: spellsPl.data[id]?.name ?? d.name, icon: `${base}/img/spell/${id}.png` });
  }

  const champEn: Record<string, string> = {};
  for (const [id, d] of Object.entries<any>(champs.data)) champEn[id] = d.name;

  return { version, patch: version.split(".").slice(0, 2).join("."), legendary, boots, paths, runes, spells, champEn };
}

let cached: { at: number; data: GameData } | null = null;
let loading: Promise<GameData> | null = null;

/** Dane gry z cache (12 h). Przy błędzie sieci zwraca poprzednią wersję, jeśli jest. */
export async function gameData(): Promise<GameData> {
  if (cached && Date.now() - cached.at < TTL_MS) return cached.data;
  loading ??= loadGameData()
    .then((data) => {
      cached = { at: Date.now(), data };
      return data;
    })
    .catch((e) => {
      if (cached) return cached.data;
      throw e;
    })
    .finally(() => {
      loading = null;
    });
  return loading;
}
