// Skrócony mecz: tylko to, czego potrzebuje Strefa trenera, dla wszystkich 10 graczy.
import { CHAMP_ID_BY_KEY } from "@workspace/draft-core";

export type RoleCode = "T" | "J" | "M" | "A" | "S";

const ROLE_OF: Record<string, RoleCode> = { TOP: "T", JUNGLE: "J", MIDDLE: "M", BOTTOM: "A", UTILITY: "S" };

export interface CompactParticipant {
  puuid: string;
  teamId: number;
  /** ID championa z draft-core (np. "KSante"); pusty, gdy postać jest nieznana */
  champ: string;
  role: RoleCode | null;
  win: boolean;
  kills: number;
  deaths: number;
  assists: number;
  cs: number;
  damage: number;
  gold: number;
  vision: number;
}

export interface CompactMatch {
  id: string;
  queueId: number;
  /** koniec gry, ms */
  end: number;
  /** długość gry, s */
  duration: number;
  /** ostatni patch, np. "16.23" */
  patch: string;
  remake: boolean;
  participants: CompactParticipant[];
}

const num = (v: unknown) => (Number.isFinite(Number(v)) ? Number(v) : 0);

export function compactMatch(id: string, raw: any): CompactMatch | null {
  const info = raw?.info;
  if (!info || !Array.isArray(info.participants)) return null;
  const duration = num(info.gameDuration);
  return {
    id,
    queueId: num(info.queueId),
    end: num(info.gameEndTimestamp) || num(info.gameCreation) + duration * 1000,
    duration,
    patch: String(info.gameVersion ?? "").split(".").slice(0, 2).join("."),
    remake: duration < 300 || info.participants.some((p: any) => p.gameEndedInEarlySurrender),
    participants: info.participants.map((p: any) => ({
      puuid: String(p.puuid ?? ""),
      teamId: num(p.teamId),
      champ: CHAMP_ID_BY_KEY[num(p.championId)] ?? "",
      role: ROLE_OF[String(p.teamPosition || p.individualPosition || "")] ?? null,
      win: Boolean(p.win),
      kills: num(p.kills),
      deaths: num(p.deaths),
      assists: num(p.assists),
      cs: num(p.totalMinionsKilled) + num(p.neutralMinionsKilled),
      damage: num(p.totalDamageDealtToChampions),
      gold: num(p.goldEarned),
      vision: num(p.visionScore),
    })),
  };
}
