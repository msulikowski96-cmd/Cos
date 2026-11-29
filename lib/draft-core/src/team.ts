// Strefa trenera: propozycje banów ze scoutingu i zasady serii z fearless draft.
import type { Draft, Side } from "./analysis";

export interface PoolLine {
  id: string;
  games: number;
  wins: number;
  lastPlayed: number;
  masteryPoints: number | null;
}

export interface ScoutedPlayer {
  name: string;
  champions: PoolLine[];
}

export interface BanSuggestion {
  id: string;
  score: number;
  reasons: { player: string; games: number; winRate: number; masteryPoints: number | null }[];
}

/**
 * Kogo banować przeciwko drużynie: championy, którymi rywale grają dużo, wygrywają i grali niedawno.
 * Wynik gracza na championie = gry^0,7 × (0,6 + wygrane wygładzone do 50%) × premia za świeżość
 * + premia za dużą maestrię. Gdy dwóch rywali gra tym samym, wyniki się sumują.
 */
export function suggestBans(players: ScoutedPlayer[], opts: { limit?: number; now?: number; exclude?: Iterable<string> } = {}): BanSuggestion[] {
  const now = opts.now ?? Date.now();
  const exclude = new Set(opts.exclude ?? []);
  const acc = new Map<string, BanSuggestion>();
  for (const p of players) {
    for (const c of p.champions) {
      if (!c.id || c.games <= 0 || exclude.has(c.id)) continue;
      const smoothedWr = (c.wins + 2) / (c.games + 4);
      const daysAgo = (now - c.lastPlayed) / 86_400_000;
      const fresh = daysAgo <= 7 ? 1.2 : daysAgo <= 30 ? 1 : 0.8;
      const mastery = (c.masteryPoints ?? 0) >= 300_000 ? 0.6 : (c.masteryPoints ?? 0) >= 100_000 ? 0.3 : 0;
      const score = c.games ** 0.7 * (0.6 + smoothedWr) * fresh + mastery;
      const line = acc.get(c.id) ?? { id: c.id, score: 0, reasons: [] };
      line.score += score;
      line.reasons.push({ player: p.name, games: c.games, winRate: Math.round((c.wins / c.games) * 100), masteryPoints: c.masteryPoints });
      acc.set(c.id, line);
    }
  }
  return [...acc.values()]
    .map((b) => ({ ...b, score: Math.round(b.score * 100) / 100, reasons: b.reasons.sort((x, y) => y.games - x.games) }))
    .sort((a, b) => b.score - a.score)
    .slice(0, opts.limit ?? 10);
}

export type FearlessMode = "off" | "hard" | "soft";
export type GameResult = "win" | "loss" | null;

export interface SeriesGame {
  /** po której stronie gramy my w tej grze */
  ourSide: Side;
  draft: Draft;
  result: GameResult;
}

const other = (s: Side): Side => (s === "blue" ? "red" : "blue");

/**
 * Championy niedostępne do wyboru w grze `index` dla drużyny po stronie `side`.
 * - hard: każdy champion wybrany wcześniej w serii przez którąkolwiek drużynę (zasada LEC/LCK od 2025),
 * - soft: tylko championy, które ta sama drużyna wybrała we wcześniejszych grach,
 * - off: nic.
 * Bany z poprzednich gier się nie liczą. Wartość mapy to opis do podpowiedzi, np. „Gra 1 · my”.
 */
export function fearlessBlocked(games: SeriesGame[], index: number, side: Side, mode: FearlessMode): Map<string, string> {
  const out = new Map<string, string>();
  if (mode === "off" || index <= 0) return out;
  const current = games[index];
  if (!current) return out;
  const drafterIsUs = side === current.ourSide;
  for (let j = 0; j < index && j < games.length; j++) {
    const g = games[j]!;
    const ours = g.draft[g.ourSide];
    const theirs = g.draft[other(g.ourSide)];
    const add = (list: (string | null)[], who: string) => {
      for (const id of list) if (id && !out.has(id)) out.set(id, `Gra ${j + 1} · ${who}`);
    };
    if (mode === "hard") {
      add(ours, "my");
      add(theirs, "rywal");
    } else {
      add(drafterIsUs ? ours : theirs, drafterIsUs ? "my" : "rywal");
    }
  }
  return out;
}

export function seriesScore(games: SeriesGame[]): { wins: number; losses: number } {
  return {
    wins: games.filter((g) => g.result === "win").length,
    losses: games.filter((g) => g.result === "loss").length,
  };
}

/** Seria rozstrzygnięta: ktoś ma większość z formatu (Bo1 → 1, Bo3 → 2, Bo5 → 3). */
export function seriesOver(games: SeriesGame[], format: 1 | 3 | 5): boolean {
  const need = Math.floor(format / 2) + 1;
  const { wins, losses } = seriesScore(games);
  return wins >= need || losses >= need;
}

/** Strona w następnej grze: przegrany wybiera stronę i zwykle bierze niebieską. */
export function nextOurSide(prev: SeriesGame): Side {
  if (prev.result === "loss") return "blue";
  if (prev.result === "win") return "red";
  return prev.ourSide;
}

/** Picki w drafcie, które łamią fearless (np. po zmianie wcześniejszej gry). */
export function fearlessConflicts(games: SeriesGame[], mode: FearlessMode): { game: number; side: Side; id: string; reason: string }[] {
  const out: { game: number; side: Side; id: string; reason: string }[] = [];
  games.forEach((g, i) => {
    for (const side of ["blue", "red"] as const) {
      const blocked = fearlessBlocked(games, i, side, mode);
      for (const id of g.draft[side]) if (id && blocked.has(id)) out.push({ game: i, side, id, reason: blocked.get(id)! });
    }
  });
  return out;
}
