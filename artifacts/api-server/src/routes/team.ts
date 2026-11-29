// Strefa trenera: /api/team/*
//   GET  /status                — czy jest klucz Riot, ligi pro
//   GET  /player?region&riotId  — raport gracza z gier rankingowych (wymaga logowania)
//   GET  /pro/meta?league&days  — meta championów w lidze zawodowej (publiczne, dane z Leaguepedii)
//   GET  /pro/teams?league&days — drużyny ligi
//   GET  /pro/team?league&days&team — profil drużyny pro (picki według ról, bany, ostatnie gry)
//   GET/PUT /workspace          — zapisany skład, rywale, plany banów i seria (wymaga logowania)
//   POST /reports               — zapisz kopię raportu przed meczem i zwróć link (wymaga logowania)
//   GET  /reports/:token        — raport z linku (publiczny dla każdego z linkiem)
import { Router, type Request, type Response, type NextFunction } from "express";
import { requireAuth } from "../middlewares/auth";
import * as riot from "../team/riot";
import { summarizePlayer } from "../team/player";
import { LEAGUES, LeaguepediaError, leagueGames } from "../team/leaguepedia";
import { aggregateMeta, draftOrder, teamProfile, teamsIn } from "../team/pro-meta";
import { WorkspaceError, loadWorkspace, saveWorkspace } from "../team/store";
import { ReportError, createReport, getReport } from "../team/reports";

const router = Router();

function limit(max: number, windowMs: number) {
  const hits = new Map<string, number[]>();
  return (req: Request, res: Response, next: NextFunction) => {
    const who = req.user ? `u${req.user.uid}` : (req.ip ?? "?");
    const now = Date.now();
    const list = (hits.get(who) ?? []).filter((t) => now - t < windowMs);
    if (list.length >= max) return void res.status(429).json({ error: "Za dużo zapytań. Odczekaj chwilę i spróbuj ponownie." });
    list.push(now);
    hits.set(who, list);
    if (hits.size > 5000) hits.delete(hits.keys().next().value!);
    next();
  };
}

const GAMES_DEFAULT = 20;
const GAMES_MAX = 30;
const DAYS = [30, 90, 180, 365];
const parseDays = (v: unknown) => (DAYS.includes(Number(v)) ? Number(v) : 180);

router.get("/status", (req, res) => {
  res.json({
    riot: riot.teamRiotEnabled(),
    loggedIn: !!req.user,
    leagues: LEAGUES.map(({ id, label, region }) => ({ id, label, region })),
    days: DAYS,
    regions: Object.entries(riot.PLATFORMS).map(([id, p]) => ({ id, label: p.label })),
  });
});

router.get("/player", requireAuth, limit(40, 10 * 60_000), async (req, res) => {
  if (!riot.teamRiotEnabled()) return void res.status(503).json({ error: "Serwer nie ma ustawionego klucza RIOT_API_KEY." });
  const platform = String(req.query.region ?? "").toLowerCase();
  const [gameName, tagLine] = String(req.query.riotId ?? "").split("#").map((s) => s?.trim());
  const count = Math.min(Math.max(Number(req.query.games) || GAMES_DEFAULT, 5), GAMES_MAX);
  if (!riot.PLATFORMS[platform]) return void res.status(400).json({ error: "Nieznany region." });
  if (!gameName || !tagLine || gameName.length > 32 || tagLine.length > 8) return void res.status(400).json({ error: "Podaj Riot ID w formacie Nazwa#TAG." });
  try {
    const acc = await riot.account(platform, gameName, tagLine);
    const active = await riot.activePlatform(platform, acc.puuid);
    const [entries, masteryList, ids] = await Promise.all([
      riot.leagueEntries(active, acc.puuid).catch(() => []),
      riot.mastery(active, acc.puuid).catch(() => []),
      riot.rankedMatchIds(active, acc.puuid, count),
    ]);
    const matches = [];
    for (const id of ids) {
      // pojedynczy brakujący mecz nie psuje raportu
      const m = await riot.match(active, id).catch(() => null);
      if (m) matches.push(m);
    }
    res.json(summarizePlayer(acc.puuid, { gameName: acc.gameName, tagLine: acc.tagLine }, active, matches, masteryList, entries, ids.length));
  } catch (e) {
    const err = e as riot.RiotError;
    res.status(err.status ?? 500).json({ error: err.message ?? "Błąd API Riot." });
  }
});

async function games(req: Request, res: Response) {
  const league = String(req.query.league ?? "");
  if (!LEAGUES.some((l) => l.id === league)) {
    res.status(400).json({ error: "Nieznana liga." });
    return null;
  }
  try {
    return await leagueGames(league, parseDays(req.query.days));
  } catch (e) {
    res.status(e instanceof LeaguepediaError ? 502 : 500).json({ error: (e as Error).message || "Nie udało się pobrać danych z Leaguepedii." });
    return null;
  }
}

const SOURCE = { name: "Leaguepedia", url: "https://lol.fandom.com", license: "CC BY-SA 3.0" };

router.get("/pro/meta", limit(30, 60_000), async (req, res) => {
  const list = await games(req, res);
  if (!list) return;
  const patch = String(req.query.patch ?? "");
  const filtered = patch ? list.filter((g) => g.patch === patch) : list;
  res.set("Cache-Control", "public, max-age=900");
  res.json({ ...aggregateMeta(filtered), allPatches: aggregateMeta(list).patches, source: SOURCE });
});

router.get("/pro/teams", limit(30, 60_000), async (req, res) => {
  const list = await games(req, res);
  if (!list) return;
  res.set("Cache-Control", "public, max-age=900");
  res.json({ teams: teamsIn(list), source: SOURCE });
});

router.get("/pro/team", limit(30, 60_000), async (req, res) => {
  const list = await games(req, res);
  if (!list) return;
  const team = String(req.query.team ?? "").trim();
  if (!team || team.length > 80) return void res.status(400).json({ error: "Podaj nazwę drużyny." });
  const profile = teamProfile(list, team);
  if (!profile.games) return void res.status(404).json({ error: "Ta drużyna nie grała w wybranej lidze w tym okresie." });
  res.set("Cache-Control", "public, max-age=900");
  res.json({ ...profile, draftOrder: draftOrder(list, team), source: SOURCE });
});

router.get("/workspace", requireAuth, async (req, res) => {
  try {
    res.json(await loadWorkspace(req.user!.uid));
  } catch (e) {
    req.log?.error?.({ err: e }, "team workspace load");
    res.status(503).json({ error: "Nie udało się wczytać zapisanych danych. Spróbuj ponownie." });
  }
});

router.put("/workspace", requireAuth, limit(60, 60_000), async (req, res) => {
  try {
    res.json(await saveWorkspace(req.user!.uid, req.body));
  } catch (e) {
    if (e instanceof WorkspaceError) return void res.status(e.status).json({ error: e.message });
    req.log?.error?.({ err: e }, "team workspace save");
    res.status(503).json({ error: "Nie udało się zapisać. Spróbuj ponownie." });
  }
});

router.post("/reports", requireAuth, limit(20, 60 * 60_000), async (req, res) => {
  try {
    res.status(201).json(await createReport(req.user!.uid, req.body));
  } catch (e) {
    if (e instanceof ReportError) return void res.status(e.status).json({ error: e.message });
    req.log?.error?.({ err: e }, "team report create");
    res.status(503).json({ error: "Nie udało się zapisać raportu. Spróbuj ponownie." });
  }
});

router.get("/reports/:token", limit(120, 60_000), async (req, res) => {
  try {
    const report = await getReport(String(req.params.token));
    if (!report) return void res.status(404).json({ error: "Nie ma takiego raportu albo link wygasł." });
    res.set("X-Robots-Tag", "noindex");
    res.json(report);
  } catch (e) {
    req.log?.error?.({ err: e }, "team report get");
    res.status(503).json({ error: "Nie udało się wczytać raportu." });
  }
});

export default router;
