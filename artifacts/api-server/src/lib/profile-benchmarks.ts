// Wartości odniesienia profilu gracza. Liczby pochodzą z prawdziwych meczów (patrz profile-benchmarks.generated.ts,
// które powstaje ze scripts/calibrate-profile.ts), a ten plik tylko udostępnia je silnikowi.
import type { DerivedMatch } from "./analysis-engine-v2";
import { BENCH_META, RANK_MODEL, ROLE_TARGETS, SKILLSHOT_TARGET, TIER_MEANS } from "./profile-benchmarks.generated";
import { RANK_VALIDATION } from "./profile-validation.generated";
import { rankFeatures } from "./rank-features";

export { BENCH_META, RANK_MODEL, RANK_VALIDATION, SKILLSHOT_TARGET };

export type BenchRole = keyof typeof ROLE_TARGETS;
export type BenchGroup = keyof (typeof TIER_MEANS)["TOP"];
export type RoleTargets = { -readonly [K in keyof (typeof ROLE_TARGETS)["TOP"]]: number };
export type TierMeans = { -readonly [K in keyof (typeof TIER_MEANS)["TOP"]["BRONZE"]]: number };

const ROLE_KEYS = Object.keys(ROLE_TARGETS) as BenchRole[];

/** Próbka obejmuje Brąz–Diament oraz Master+ (Master, Grandmaster, Challenger razem). Iron nie ma własnych danych. */
const GROUP_OF_TIER: Record<string, BenchGroup> = {
  IRON: "BRONZE",
  BRONZE: "BRONZE",
  SILVER: "SILVER",
  GOLD: "GOLD",
  PLATINUM: "PLATINUM",
  EMERALD: "EMERALD",
  DIAMOND: "DIAMOND",
  MASTER: "MASTER_PLUS",
  GRANDMASTER: "MASTER_PLUS",
  CHALLENGER: "MASTER_PLUS",
};

/** Zwraca grupę rangi z próbki albo null, jeśli ranga jest nieznana (np. brak rangi gracza). */
export function benchGroupForTier(tier: unknown): BenchGroup | null {
  return typeof tier === "string" ? (GROUP_OF_TIER[tier.toUpperCase()] ?? null) : null;
}

const avg = <T extends Record<string, number>>(items: T[]): T => {
  const out: Record<string, number> = {};
  for (const k of Object.keys(items[0]!)) out[k] = items.reduce((s, i) => s + i[k]!, 0) / items.length;
  return out as T;
};

/** Cele dla roli (górna ćwiartka graczy tej roli). Dla nieznanej roli: średnia z pięciu ról. */
export function targetsFor(role: string): RoleTargets {
  return role in ROLE_TARGETS ? ({ ...ROLE_TARGETS[role as BenchRole] } as RoleTargets) : avg(ROLE_KEYS.map((r) => ROLE_TARGETS[r] as RoleTargets));
}

/** Średnia z meczów dla roli i rangi. Dla nieznanej roli: średnia z pięciu ról. */
export function tierMeansFor(role: string, group: BenchGroup): TierMeans {
  return role in TIER_MEANS ? ({ ...TIER_MEANS[role as BenchRole][group] } as TierMeans) : avg(ROLE_KEYS.map((r) => TIER_MEANS[r][group] as TierMeans));
}

export interface RankEstimate {
  tier: string;
  /** ciągły indeks z modelu (1 = Brąz … 7 = Master+); po kalibracji skali, jeśli jest dostępna */
  index: number;
  games: number;
}

const TIER_BY_INDEX = ["IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND", "MASTER"] as const;

/**
 * Szacowanie rangi: model liniowy dopasowany do prawdziwych meczów, osobno dla każdej roli.
 * Każda gra dostaje własne przewidywanie z modelu swojej roli, a wynik to ich średnia.
 * Zwraca null, gdy żadna gra nie ma rozpoznanej roli.
 */
export function estimateRank(
  matches: Pick<DerivedMatch, "role" | "csPerMin" | "visionPerMin" | "kda" | "deathsPer10" | "kp" | "damageShare" | "goldPerMin" | "wardScorePer10" | "damagePerMin" | "source">[],
  options: { calibrate?: boolean } = {},
): RankEstimate | null {
  const preds: number[] = [];
  for (const m of matches) {
    const model = (RANK_MODEL.roles as Record<string, { mu: readonly number[]; sd: readonly number[]; coef: readonly number[]; intercept: number }>)[m.role];
    if (!model) continue;
    const x = rankFeatures(m);
    preds.push(model.intercept + x.reduce((t, v, j) => t + (model.coef[j]! * (v - model.mu[j]!)) / model.sd[j]!, 0));
  }
  if (preds.length === 0) return null;
  const raw = preds.reduce((s, p) => s + p, 0) / preds.length;
  // Średnia z 20 gier jest ściśnięta ku środkowi (regresja do średniej). Skalę poprawia prosta kalibracja dopasowana
  // na prawdziwych, pełnych profilach graczy spoza próbki uczącej (profile-validation.generated.ts).
  const cal = options.calibrate === false ? null : RANK_VALIDATION?.calibration;
  if (cal) {
    const index = Math.min(7, Math.max(1, cal.my + cal.k * (raw - cal.mx)));
    return { tier: TIER_BY_INDEX[Math.round(index)]!, index, games: preds.length };
  }
  const cuts = RANK_MODEL.cuts as readonly (readonly [number, string])[];
  const tier = (cuts.find(([min]) => raw >= min) ?? cuts[cuts.length - 1]!)[1];
  return { tier, index: raw, games: preds.length };
}
