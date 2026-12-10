// Profil drużyny wroga pod build: rodzaj obrażeń, kontrola, frontline, mobilność i poke — z ocen championów,
// bez AI. Używa go strona kalkulatora (od razu, przed generowaniem) i serwer (jako fakty w poleceniu dla AI).
import { analyzeTeam, type Slot } from "./analysis";
import { CHAMP_BY_ID } from "./champs";

export interface BuildNeed {
  id: "armor" | "mr" | "tenacity" | "penetration" | "survive_burst" | "sustain" | "mixed";
  title: string;
  text: string;
}

export interface EnemyProfile {
  count: number;
  /** udział obrażeń fizycznych i magicznych w drużynie wroga, % */
  ad: number;
  ap: number;
  /** ile postaci z dużą wytrzymałością (frontline ≥ 3) */
  tanks: string[];
  /** ile postaci z dużą mobilnością (nurkujący, zabójcy) */
  divers: string[];
  /** suma kontroli tłumu w skali drużyny (0–15) */
  cc: number;
  poke: number;
  needs: BuildNeed[];
}

const names = (ids: string[]) => ids.map((id) => CHAMP_BY_ID[id]?.name ?? id).join(", ");

export function enemyProfile(enemies: Slot[]): EnemyProfile {
  const t = analyzeTeam(enemies);
  const ids = enemies.filter((x): x is string => !!x && !!CHAMP_BY_ID[x]);
  const ad = t.count ? Math.round(t.damage.ad * 100) : 50;
  const ap = 100 - ad;
  const tanks = ids.filter((id) => CHAMP_BY_ID[id]!.stats.front >= 3);
  const divers = ids.filter((id) => CHAMP_BY_ID[id]!.stats.mobility >= 3);
  // full = suma przeliczona na 5 osób, więc progi nie zależą od tego, ilu wrogów wybrano
  const cc = Math.round(t.full.cc * 10) / 10;
  const poke = Math.round(t.full.poke * 10) / 10;
  const needs: BuildNeed[] = [];
  if (t.count >= 2) {
    if (ad >= 65) needs.push({ id: "armor", title: "Pancerz", text: `${ad}% obrażeń wroga to obrażenia fizyczne — pancerz daje więcej niż odporność na magię.` });
    else if (ap >= 65) needs.push({ id: "mr", title: "Odporność na magię", text: `${ap}% obrażeń wroga to obrażenia magiczne — postaw na odporność na magię.` });
    else needs.push({ id: "mixed", title: "Mieszane obrażenia", text: `Wróg zadaje mieszane obrażenia (${ad}% fizycznych, ${ap}% magicznych) — jedna odporność nie wystarczy, warto zdrowie albo przedmioty z obiema.` });
    if (cc >= 10) needs.push({ id: "tenacity", title: "Nieustępliwość", text: "Wróg ma dużo kontroli tłumu — Obuwie Merkurego albo oczyszczenie zmniejszą ryzyko, że zginiesz w jednym łańcuchu ogłuszeń." });
    if (tanks.length >= 2) needs.push({ id: "penetration", title: "Przebicie", text: `Kilku wytrzymałych przeciwników (${names(tanks)}) — przyda się procentowe przebicie pancerza albo odporności na magię.` });
    if (divers.length >= 2) needs.push({ id: "survive_burst", title: "Przetrwanie wejścia", text: `Mobilni przeciwnicy (${names(divers)}) wejdą na ciebie — przedmiot obronny z aktywną umiejętnością albo tarczą ratuje walki.` });
    if (poke >= 9) needs.push({ id: "sustain", title: "Regeneracja", text: "Wróg ma dużo poke'u — leczenie, regeneracja i tarcze pozwolą dotrwać do walki z pełnym zdrowiem." });
  }
  return { count: t.count, ad, ap, tanks, divers, cc, poke, needs };
}
