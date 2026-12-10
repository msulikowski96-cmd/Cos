// Sprawdzenie buildu od AI z prawdziwymi danymi gry: odrzuca zmyślone przedmioty i runy spoza ścieżki,
// dokłada polskie nazwy i ikony. Same obliczenia — łatwe do testów.
import { SHARDS, norm, type GameData, type ItemInfo } from "./game-data";

export interface ItemOut {
  id: string;
  name: string;
  en: string;
  icon: string;
  gold: number;
  reason: string;
}

export interface RuneOut {
  name: string;
  en: string;
  icon: string;
}

export interface CheckedBuild {
  patch: string;
  boots: ItemOut | null;
  core: ItemOut[];
  situational: ItemOut[];
  runes: {
    primary: { name: string; en: string; icon: string; keystone: RuneOut | null; runes: RuneOut[] } | null;
    secondary: { name: string; en: string; icon: string; runes: RuneOut[] } | null;
    shards: string[];
  };
  summoners: RuneOut[];
  /** nazwy z odpowiedzi AI, których nie ma w grze (odrzucone) */
  dropped: string[];
}

export interface CheckResult {
  build: CheckedBuild;
  /** problemy, przez które warto poprosić AI o poprawkę */
  problems: string[];
}

const str = (v: unknown) => (typeof v === "string" ? v.trim() : "");
const list = (v: unknown): unknown[] => (Array.isArray(v) ? v : []);

function findItem(name: string, pool: ItemInfo[]): ItemInfo | undefined {
  const k = norm(name);
  return pool.find((i) => norm(i.en) === k || norm(i.pl) === k);
}

const itemOut = (i: ItemInfo, reason: string): ItemOut => ({ id: i.id, name: i.pl, en: i.en, icon: i.icon, gold: i.gold, reason: reason.slice(0, 200) });

export function checkBuild(raw: any, data: GameData): CheckResult {
  const problems: string[] = [];
  const dropped: string[] = [];
  const used = new Set<string>();

  const items = (arr: unknown, max: number) => {
    const out: ItemOut[] = [];
    for (const x of list(arr)) {
      const name = str((x as any)?.name);
      if (!name) continue;
      const it = findItem(name, data.legendary);
      if (!it) {
        dropped.push(name);
        continue;
      }
      if (used.has(it.id)) continue;
      used.add(it.id);
      if (out.length < max) out.push(itemOut(it, str((x as any)?.reason)));
    }
    return out;
  };

  const bootsName = str(raw?.build?.boots);
  const bootsInfo = bootsName ? findItem(bootsName, data.boots) : undefined;
  if (bootsName && !bootsInfo) {
    dropped.push(bootsName);
    problems.push(`buty „${bootsName}” nie istnieją w patchu ${data.patch}`);
  }
  const core = items(raw?.build?.core_items, 6);
  const situational = items(raw?.build?.situational_items, 4);
  if (core.length < 3) problems.push(`za mało prawdziwych przedmiotów w buildzie (${core.length}); odrzucone: ${dropped.join(", ") || "brak"}`);
  else if (dropped.length) problems.push(`przedmioty spoza listy: ${dropped.join(", ")}`);

  // runy
  const path = (name: string) => data.paths.find((p) => norm(p.en) === norm(name) || norm(p.pl) === norm(name));
  const rune = (name: string) => data.runes.get(norm(name)) ?? [...data.runes.values()].find((r) => norm(r.pl) === norm(name));
  const pPath = path(str(raw?.runes?.primary_path));
  const sPath = path(str(raw?.runes?.secondary_path));
  let primary: CheckedBuild["runes"]["primary"] = null;
  let secondary: CheckedBuild["runes"]["secondary"] = null;
  if (!pPath) problems.push(`nieznana ścieżka run „${str(raw?.runes?.primary_path)}”`);
  else {
    const ks = rune(str(raw?.runes?.primary_keystone));
    const keystone = ks && ks.path === pPath.en && ks.slot === 0 ? { name: ks.pl, en: ks.en, icon: ks.icon } : null;
    if (!keystone) problems.push(`runa kluczowa „${str(raw?.runes?.primary_keystone)}” nie należy do ścieżki ${pPath.en}`);
    const rows = new Set<number>();
    const runes: RuneOut[] = [];
    for (const n of list(raw?.runes?.primary_runes)) {
      const r = rune(str(n));
      if (r && r.path === pPath.en && r.slot > 0 && !rows.has(r.slot)) {
        rows.add(r.slot);
        runes.push({ name: r.pl, en: r.en, icon: r.icon });
      } else problems.push(`runa „${str(n)}” nie pasuje do ścieżki ${pPath.en} (albo powtarza rząd)`);
    }
    primary = { name: pPath.pl, en: pPath.en, icon: pPath.icon, keystone, runes };
  }
  if (!sPath || sPath.en === pPath?.en) problems.push(`nieprawidłowa ścieżka drugorzędna „${str(raw?.runes?.secondary_path)}”`);
  else {
    const rows = new Set<number>();
    const runes: RuneOut[] = [];
    for (const n of list(raw?.runes?.secondary_runes)) {
      const r = rune(str(n));
      if (r && r.path === sPath.en && r.slot > 0 && !rows.has(r.slot) && runes.length < 2) {
        rows.add(r.slot);
        runes.push({ name: r.pl, en: r.en, icon: r.icon });
      } else problems.push(`runa „${str(n)}” nie pasuje do drugorzędnej ścieżki ${sPath.en}`);
    }
    secondary = { name: sPath.pl, en: sPath.en, icon: sPath.icon, runes };
  }
  const shards = list(raw?.runes?.shards)
    .slice(0, 3)
    .map((s, i) => SHARDS.find((x) => (norm(x.en) === norm(str(s)) || norm(x.pl) === norm(str(s))) && x.rows.includes(i + 1))?.pl)
    .filter((x): x is string => !!x);

  const summoners: RuneOut[] = [];
  for (const n of [raw?.summoners?.primary, raw?.summoners?.secondary]) {
    const s = data.spells.get(norm(str(n))) ?? [...data.spells.values()].find((x) => norm(x.pl) === norm(str(n)));
    if (s) summoners.push({ name: s.pl, en: s.en, icon: s.icon });
    else problems.push(`nieznany czar przywoływacza „${str(n)}”`);
  }

  return {
    build: {
      patch: data.patch,
      boots: bootsInfo ? itemOut(bootsInfo, str(raw?.build?.boots_reason)) : null,
      core,
      situational,
      runes: { primary, secondary, shards },
      summoners,
      dropped,
    },
    problems,
  };
}

/** Listy dla polecenia AI: prawdziwe nazwy z bieżącego patcha. */
export function promptCatalog(data: GameData): string {
  const paths = data.paths
    .map((p) => `- ${p.en}: kluczowe [${p.keystones.join(", ")}]; rząd 1 [${p.rows[0]?.join(", ")}]; rząd 2 [${p.rows[1]?.join(", ")}]; rząd 3 [${p.rows[2]?.join(", ")}]`)
    .join("\n");
  return `PATCH ${data.patch}. Używaj WYŁĄCZNIE nazw z tych list (dokładnie tak, po angielsku):
BUTY: ${data.boots.map((b) => b.en).join(", ")}
PRZEDMIOTY LEGENDARNE: ${data.legendary.map((i) => i.en).join(", ")}
ŚCIEŻKI RUN:
${paths}
FRAGMENTY (rząd 1 / 2 / 3): [Adaptive Force, Attack Speed, Ability Haste] / [Adaptive Force, Move Speed, Health Scaling] / [Health, Tenacity and Slow Resist, Health Scaling]
CZARY: ${[...data.spells.values()].map((s) => s.en).join(", ")}`;
}
