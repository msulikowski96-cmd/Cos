import { Router, type IRouter } from "express";
import { GetSummonerAnalysisResponse } from "@workspace/api-zod";
import { riotFetch, handleRiotError } from "../lib/riot-fetch";
import { cache } from "../lib/cache";
import { riotLimit } from "../middlewares/rateLimit";
import { computeIndependentAnalysisV2, type MatchDataV2 } from "../lib/analysis-engine-v2";
import { finiteNumber, toMatchDataV2 } from "../lib/match-data-v2";
import { benchGroupForTier } from "../lib/profile-benchmarks";

const router: IRouter = Router();
router.use(riotLimit);

const ENGINE_VERSION = "2.2-calibrated";

const REGION_TO_CLUSTER: Record<string, string> = {
  NA1: "americas", BR1: "americas", LA1: "americas", LA2: "americas",
  KR: "asia", JP1: "asia",
  EUW1: "europe", EUN1: "europe", TR1: "europe", RU: "europe",
  OC1: "sea", PH2: "sea", SG2: "sea", TH2: "sea", TW2: "sea", VN2: "sea",
};

router.get("/:puuid/analysis", async (req, res) => {
  const { puuid } = req.params;
  const { region, count, tier } = req.query as { region?: string; count?: string; tier?: string };

  if (!region) {
    res.status(400).json({ error: "bad_request", message: "region is required" });
    return;
  }

  const requestedCount = finiteNumber(count, 20);
  const matchCount = Math.max(1, Math.min(Math.floor(requestedCount), 20));
  const normalizedRegion = region.toUpperCase();
  // Rzeczywista ranga gracza (z listy rankingowej) ustawia, z kim porównujemy; nieznane wartości ignorujemy.
  const knownTier = benchGroupForTier(tier) ? String(tier).toUpperCase() : undefined;
  const cacheKey = `analysis:${ENGINE_VERSION}:${normalizedRegion}:${puuid}:${matchCount}:${knownTier ?? "-"}`;
  const cached = cache.get(cacheKey);
  if (cached) {
    res.json(cached);
    return;
  }

  const cluster = REGION_TO_CLUSTER[normalizedRegion] ?? "europe";

  try {
    const matchListUrl = `https://${cluster}.api.riotgames.com/lol/match/v5/matches/by-puuid/${puuid}/ids?count=${matchCount}`;
    const matchListRes = await riotFetch(matchListUrl);
    const matchIds = (await matchListRes.json()) as string[];
    const matchDataArr: MatchDataV2[] = [];

    for (const matchId of matchIds) {
      try {
        const matchUrl = `https://${cluster}.api.riotgames.com/lol/match/v5/matches/${matchId}`;
        const matchRes = await riotFetch(matchUrl);
        const matchData = (await matchRes.json()) as any;
        const mapped = toMatchDataV2(matchData, puuid, matchId);
        if (mapped) matchDataArr.push(mapped);
      } catch (error) {
        req.log?.warn?.({ error, matchId }, "Skipping match that could not be analyzed by V2");
      }
    }

    const analysis = computeIndependentAnalysisV2(matchDataArr, { tier: knownTier });
    const validated = GetSummonerAnalysisResponse.parse(analysis);
    const response = {
      ...validated,
      algorithmVersion: analysis.algorithmVersion,
      scoreConfidence: analysis.scoreConfidence,
      scoreBreakdown: analysis.scoreBreakdown,
      roleInsights: analysis.roleInsights,
      benchmarkTier: analysis.benchmarkTier,
      benchmarkSource: analysis.benchmarkSource,
    };

    cache.set(cacheKey, response, 120);
    res.json(response);
  } catch (err: any) {
    req.log.error({ err }, "Independent analysis V2 error");
    handleRiotError(err, res);
  }
});

export default router;
