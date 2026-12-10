// Tier lista gotowa do wyświetlenia: wybór patcha, cache wyników i dane dla strony dla robotów.
import { CHAMP_BY_ID, ROLE_LABEL } from "@workspace/draft-core";
import type { TierPageData } from "@workspace/content";
import { SCOPES, aggregateTier, pickPatch, type Scope, type TierList } from "./aggregate";
import { collectorStatus } from "./collector";
import { counts, matchesForPatch } from "./store";

/** Od tylu meczów na patchu pokazujemy go jako bieżący. Mniej — zostajemy przy poprzednim. */
export const MIN_MATCHES_FOR_PATCH = 800;
/** Poniżej tylu meczów nie publikujemy listy, tylko informację, że zbieramy dane. */
export const MIN_MATCHES_TO_SHOW = Math.max(Number(process.env.TIER_MIN_MATCHES) || 300, 50);

const cache = new Map<string, { at: number; value: TierList }>();
let countsCache: { at: number; value: { patch: string; matches: number }[] } | null = null;

async function patchCounts() {
  if (countsCache && Date.now() - countsCache.at < 120_000) return countsCache.value;
  const value = await counts();
  countsCache = { at: Date.now(), value };
  return value;
}

export interface TierResponse {
  patch: string | null;
  patches: { patch: string; matches: number }[];
  scope: Scope;
  scopes: { id: Scope; label: string }[];
  enough: boolean;
  minMatches: number;
  list: TierList | null;
  collecting: boolean;
  updatedAt: number;
}

export async function getTier(scope: Scope, requestedPatch?: string): Promise<TierResponse> {
  const patches = await patchCounts();
  const patch = requestedPatch && patches.some((p) => p.patch === requestedPatch) ? requestedPatch : pickPatch(patches, MIN_MATCHES_FOR_PATCH);
  let list: TierList | null = null;
  if (patch) {
    const k = `${patch}:${scope}`;
    const hit = cache.get(k);
    if (hit && Date.now() - hit.at < 15 * 60_000) list = hit.value;
    else {
      list = aggregateTier(await matchesForPatch(patch), patch, scope);
      cache.set(k, { at: Date.now(), value: list });
    }
  }
  return {
    patch,
    patches,
    scope,
    scopes: (Object.keys(SCOPES) as Scope[]).map((id) => ({ id, label: SCOPES[id].label })),
    enough: !!list && list.matches >= MIN_MATCHES_TO_SHOW,
    minMatches: MIN_MATCHES_TO_SHOW,
    list,
    collecting: collectorStatus().running,
    updatedAt: Date.now(),
  };
}

/** Skrót dla strony dla robotów: po 10 najlepszych championów na rolę, z polskimi nazwami. */
export async function tierPageData(): Promise<TierPageData | null> {
  try {
    const t = await getTier("all");
    if (!t.enough || !t.list) return t.patch ? { patch: t.patch, matches: t.list?.matches ?? 0, roles: [] } : null;
    const roles = (["T", "J", "M", "A", "S"] as const).map((r) => ({
      role: ROLE_LABEL[r],
      rows: t.list!.rows
        .filter((x) => x.role === r)
        .slice(0, 10)
        .map((x) => ({ name: CHAMP_BY_ID[x.id]?.name ?? x.id, tier: x.tier, winRate: x.winRate, pickRate: x.pickRate, banRate: x.banRate, games: x.games })),
    }));
    return { patch: t.list.patch, matches: t.list.matches, roles };
  } catch {
    return null;
  }
}
