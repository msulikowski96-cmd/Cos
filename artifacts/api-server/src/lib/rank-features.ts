// Cechy gry, z których szacujemy rangę. Ta sama funkcja służy silnikowi i skryptowi kalibracji,
// więc model jest uczony i stosowany na identycznych liczbach.
export const RANK_FEATURES = [
  "csPerMin",
  "visionPerMin",
  "controlWards",
  "logKda",
  "deathsPer10",
  "killParticipation",
  "damageShare",
  "goldPerMin",
  "wardScorePer10",
  "damagePerMin",
] as const;

export interface RankFeatureInput {
  csPerMin: number;
  visionPerMin: number;
  kda: number;
  deathsPer10: number;
  kp: number;
  damageShare: number;
  goldPerMin: number;
  wardScorePer10: number;
  damagePerMin: number;
  source: { controlWardsPlaced: number };
}

export function rankFeatures(d: RankFeatureInput): number[] {
  return [d.csPerMin, d.visionPerMin, d.source.controlWardsPlaced, Math.log1p(d.kda), d.deathsPer10, d.kp, d.damageShare, d.goldPerMin, d.wardScorePer10, d.damagePerMin];
}
