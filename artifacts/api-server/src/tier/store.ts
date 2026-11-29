// Mecze do tier listy: PostgreSQL (tabela "tier_matches") albo — bez bazy — pamięć z kopią w pliku (tylko development).
// Trzymamy tylko ostatnie patche; skrócony mecz to ~300 bajtów.
import fs from "node:fs";
import path from "node:path";
import { dbMode, pool } from "@workspace/db";
import { patchCounts, type TierMatch } from "./aggregate";

const KEEP_PATCHES = 3;
const LOCAL_FILE = path.resolve(process.cwd(), ".local", "tier-matches.json");
const LOCAL_MAX = 20_000;

let local: TierMatch[] | null = null;
function localList(): TierMatch[] {
  if (local) return local;
  try {
    local = fs.existsSync(LOCAL_FILE) ? (JSON.parse(fs.readFileSync(LOCAL_FILE, "utf8")) as TierMatch[]) : [];
  } catch {
    local = [];
  }
  return local;
}
let flushTimer: ReturnType<typeof setTimeout> | null = null;
function flushLocal() {
  if (flushTimer) return;
  flushTimer = setTimeout(() => {
    flushTimer = null;
    try {
      fs.mkdirSync(path.dirname(LOCAL_FILE), { recursive: true });
      fs.writeFileSync(LOCAL_FILE, JSON.stringify(localList()));
    } catch {
      /* system plików tylko do odczytu — trudno */
    }
  }, 5000);
  flushTimer.unref?.();
}

let tableReady: Promise<void> | null = null;
function ensureTable(): Promise<void> {
  tableReady ??= pool
    .query(`CREATE TABLE IF NOT EXISTS "tier_matches" (
      "match_id" TEXT PRIMARY KEY,
      "patch" TEXT NOT NULL,
      "rank_group" TEXT NOT NULL,
      "game_end" BIGINT NOT NULL,
      "data" JSONB NOT NULL
    );
    CREATE INDEX IF NOT EXISTS "tier_matches_patch_idx" ON "tier_matches" ("patch")`)
    .then(() => undefined)
    .catch((e: unknown) => {
      tableReady = null;
      throw e;
    });
  return tableReady!;
}

export async function knownIds(ids: string[]): Promise<Set<string>> {
  if (!ids.length) return new Set();
  if (dbMode === "postgres") {
    await ensureTable();
    const r = await pool.query(`SELECT "match_id" FROM "tier_matches" WHERE "match_id" = ANY($1)`, [ids]);
    return new Set(r.rows.map((x: { match_id: string }) => x.match_id));
  }
  const all = new Set(localList().map((m) => m.id));
  return new Set(ids.filter((id) => all.has(id)));
}

export async function saveMatch(m: TierMatch): Promise<void> {
  if (dbMode === "postgres") {
    await ensureTable();
    await pool.query(
      `INSERT INTO "tier_matches" ("match_id", "patch", "rank_group", "game_end", "data") VALUES ($1, $2, $3, $4, $5::jsonb) ON CONFLICT DO NOTHING`,
      [m.id, m.patch, m.group, m.end, JSON.stringify({ p: m.p, bans: m.bans })],
    );
    return;
  }
  const list = localList();
  if (list.some((x) => x.id === m.id)) return;
  list.push(m);
  if (list.length > LOCAL_MAX) list.splice(0, list.length - LOCAL_MAX);
  flushLocal();
}

export async function counts(): Promise<{ patch: string; matches: number }[]> {
  if (dbMode === "postgres") {
    await ensureTable();
    const r = await pool.query(`SELECT "patch", COUNT(*)::int AS n FROM "tier_matches" GROUP BY "patch"`);
    return patchCounts([]).concat(r.rows.map((x: { patch: string; n: number }) => ({ patch: x.patch, matches: x.n }))).sort((a, b) => b.patch.localeCompare(a.patch, undefined, { numeric: true }));
  }
  return patchCounts(localList());
}

export async function matchesForPatch(patch: string): Promise<TierMatch[]> {
  if (dbMode === "postgres") {
    await ensureTable();
    const r = await pool.query(`SELECT "match_id", "patch", "rank_group", "game_end", "data" FROM "tier_matches" WHERE "patch" = $1`, [patch]);
    return r.rows.map((x: { match_id: string; patch: string; rank_group: TierMatch["group"]; game_end: string; data: { p: TierMatch["p"]; bans: string[] } }) => ({
      id: x.match_id,
      patch: x.patch,
      group: x.rank_group,
      end: Number(x.game_end),
      p: x.data.p,
      bans: x.data.bans,
    }));
  }
  return localList().filter((m) => m.patch === patch);
}

/** Usuwa mecze ze starszych patchy niż KEEP_PATCHES najnowszych. */
export async function prune(): Promise<void> {
  const keep = (await counts()).slice(0, KEEP_PATCHES).map((c) => c.patch);
  if (!keep.length) return;
  if (dbMode === "postgres") {
    await pool.query(`DELETE FROM "tier_matches" WHERE NOT ("patch" = ANY($1))`, [keep]);
    return;
  }
  local = localList().filter((m) => keep.includes(m.patch));
  flushLocal();
}
