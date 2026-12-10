// Tier lista: GET /api/tier?scope=all|high|low&patch=16.23 (publiczne).
import { Router } from "express";
import { SCOPES, type Scope } from "../tier/aggregate";
import { getTier } from "../tier/service";
import { collectorStatus } from "../tier/collector";

const router = Router();

router.get("/", async (req, res) => {
  const scope = (Object.keys(SCOPES) as Scope[]).includes(req.query.scope as Scope) ? (req.query.scope as Scope) : "all";
  const patch = typeof req.query.patch === "string" && /^\d{1,2}\.\d{1,2}$/.test(req.query.patch) ? req.query.patch : undefined;
  try {
    res.set("Cache-Control", "public, max-age=300");
    res.json(await getTier(scope, patch));
  } catch (e) {
    req.log?.error?.({ err: e }, "tier list");
    res.status(503).json({ error: "Tier lista jest chwilowo niedostępna." });
  }
});

/** Stan zbierania (bez danych graczy) — do sprawdzenia, czy kolektor działa. */
router.get("/status", (_req, res) => {
  const s = collectorStatus();
  res.json({ running: s.running, startedAt: s.startedAt, requests: s.requests, saved: s.saved, skipped: s.skipped, errors: s.errors, paused: !!s.pausedUntil, rpm: s.rpm, platforms: s.platforms });
});

export default router;
