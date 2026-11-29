import type { MatchDataV2 } from "./analysis-engine-v2";

export function finiteNumber(value: unknown, fallback = 0): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

/**
 * Zamienia mecz z API Riot (match-v5) na dane jednego gracza dla silnika analizy.
 * Zwraca null dla trybów, których nie analizujemy (Arena), i gdy gracza nie ma w meczu.
 * Ten sam kod służy trasie /analysis i skryptowi kalibracji, więc oba liczą z identycznych danych.
 */
export function toMatchDataV2(matchData: any, puuid: string, matchId: string): MatchDataV2 | null {
  if (matchData.info?.gameMode === "CHERRY") return null;
  const participant = matchData.info?.participants?.find((item: any) => item.puuid === puuid);
  if (!participant) return null;

  const gameDuration = finiteNumber(matchData.info?.gameDuration);
  const teamParticipants = matchData.info.participants.filter((item: any) => item.teamId === participant.teamId);
  const afkTeammate = teamParticipants.some((item: any) => item.puuid !== puuid && finiteNumber(item.timePlayed, gameDuration) < gameDuration * 0.5);
  const wasAfk = finiteNumber(participant.timePlayed, gameDuration) < gameDuration * 0.5;
  const teamPosition = participant.teamPosition || participant.individualPosition || "";

  return {
    matchId,
    gameMode: String(matchData.info?.gameMode ?? ""),
    gameDuration,
    gameEndTimestamp: finiteNumber(matchData.info?.gameEndTimestamp),
    win: Boolean(participant.win),
    championName: String(participant.championName ?? "Unknown"),
    kills: finiteNumber(participant.kills),
    deaths: finiteNumber(participant.deaths),
    assists: finiteNumber(participant.assists),
    totalDamageDealt: finiteNumber(participant.totalDamageDealtToChampions),
    goldEarned: finiteNumber(participant.goldEarned),
    cs: finiteNumber(participant.totalMinionsKilled) + finiteNumber(participant.neutralMinionsKilled),
    visionScore: finiteNumber(participant.visionScore),
    teamKills: teamParticipants.reduce((sum: number, item: any) => sum + finiteNumber(item.kills), 0),
    teamDamageDealt: teamParticipants.reduce((sum: number, item: any) => sum + finiteNumber(item.totalDamageDealtToChampions), 0),
    doubleKills: finiteNumber(participant.doubleKills),
    tripleKills: finiteNumber(participant.tripleKills),
    quadraKills: finiteNumber(participant.quadraKills),
    pentaKills: finiteNumber(participant.pentaKills),
    wardsPlaced: finiteNumber(participant.wardsPlaced),
    wardsKilled: finiteNumber(participant.wardsKilled),
    controlWardsPlaced: finiteNumber(participant.detectorWardsPlaced),
    damageTaken: finiteNumber(participant.totalDamageTaken),
    selfMitigatedDamage: finiteNumber(participant.damageSelfMitigated),
    soloKills: finiteNumber(participant.challenges?.soloKills),
    turretKills: finiteNumber(participant.turretKills),
    firstBloodKill: Boolean(participant.firstBloodKill),
    firstBloodAssist: Boolean(participant.firstBloodAssist),
    objectivesStolen: finiteNumber(participant.objectivesStolen),
    teamPosition: String(teamPosition),
    physicalDamage: finiteNumber(participant.physicalDamageDealtToChampions),
    magicDamage: finiteNumber(participant.magicDamageDealtToChampions),
    trueDamage: finiteNumber(participant.trueDamageDealtToChampions),
    timeSpentDead: finiteNumber(participant.totalTimeSpentDead),
    longestTimeAlive: finiteNumber(participant.longestTimeSpentLiving),
    dragonKills: finiteNumber(participant.challenges?.dragonKills),
    inhibitorKills: finiteNumber(participant.inhibitorKills),
    bountyGold: participant.bountyLevel ? finiteNumber(participant.bountyLevel) * 150 : finiteNumber(participant.challenges?.bountyGold),
    maxCsAdvantage: finiteNumber(participant.challenges?.maxCsAdvantageOnLaneOpponent),
    // Riot nazywa to pole skillshotsHit; poprzednio czytane „skillshotsLanded” nie istnieje, więc trafienia zawsze wychodziły 0.
    skillshotsLanded: finiteNumber(participant.challenges?.skillshotsHit),
    skillshotsDodged: finiteNumber(participant.challenges?.skillshotsDodged),
    teamDamagePct: participant.challenges?.teamDamagePercentage ? finiteNumber(participant.challenges.teamDamagePercentage) * 100 : 0,
    enemyMissedCS: finiteNumber(participant.challenges?.enemyMissedCS),
    goldPerMinute: finiteNumber(participant.challenges?.goldPerMinute, gameDuration > 0 ? finiteNumber(participant.goldEarned) / gameDuration * 60 : 0),
    teamTurretKills: teamParticipants.reduce((sum: number, item: any) => sum + finiteNumber(item.turretKills), 0),
    teamObjectivesStolen: teamParticipants.reduce((sum: number, item: any) => sum + finiteNumber(item.objectivesStolen), 0),
    hadAfkTeammate: afkTeammate,
    wasAfk,
  };
}
