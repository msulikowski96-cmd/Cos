// Udostępniane raporty przed meczem: zamrożona kopia (snapshot) pod losowym, niezgadywalnym adresem.
// Każdy z linkiem może go obejrzeć bez logowania, więc zapisujemy tylko to, co trener sam umieścił w raporcie.
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { z } from "zod";
import { dbMode, pool } from "@workspace/db";

const champ = z.string().max(40);
const counted = z.object({ id: champ, n: z.number().int().min(0).max(10_000) });
const short = (n: number) => z.string().max(n);

export const reportSchema = z.object({
  version: z.literal(1),
  createdAt: z.number(),
  team: short(60),
  opponent: short(60),
  notes: short(4000),
  banPlan: z.array(champ).max(10),
  priorityPicks: z.array(champ).max(15),
  players: z
    .array(
      z.object({
        riotId: short(45),
        role: z.enum(["T", "J", "M", "A", "S"]).nullable(),
        rank: short(40),
        games: z.number().int().min(0).max(100),
        winRate: z.number().min(0).max(100),
        form: z.array(z.enum(["W", "L"])).max(10),
        top: z.array(z.object({ id: champ, games: z.number().int().min(0).max(100), wins: z.number().int().min(0).max(100) })).max(6),
        newPicks: z.array(champ).max(10),
      }),
    )
    .max(10),
  suggestions: z.array(z.object({ id: champ, why: short(200) })).max(10),
  pro: z
    .object({
      league: short(30),
      team: short(80),
      games: z.number().int().min(0).max(5000),
      wins: z.number().int().min(0).max(5000),
      picksByRole: z.record(z.enum(["T", "J", "M", "A", "S"]), z.array(z.object({ id: champ, games: z.number().int(), wins: z.number().int() })).max(4)),
      bansAgainst: z.array(counted).max(8),
      draft: z
        .object({
          games: z.number().int(),
          firstPicks: z.array(counted).max(6),
          redOpeners: z.array(counted).max(6),
          latePicks: z.array(counted).max(6),
          bansPhase2: z.array(counted).max(6),
          lastPickRole: short(20),
        })
        .nullable(),
    })
    .nullable(),
});

export type MatchReport = z.infer<typeof reportSchema>;

export class ReportError extends Error {
  constructor(message: string, readonly status = 400) {
    super(message);
  }
}

const MAX_PER_USER = 50;
const FILE = path.resolve(process.cwd(), ".local", "team-reports.json");
type FileEntry = { userId: number; data: MatchReport; createdAt: string };

const readFile = (): Record<string, FileEntry> => {
  try {
    return fs.existsSync(FILE) ? JSON.parse(fs.readFileSync(FILE, "utf8")) : {};
  } catch {
    return {};
  }
};

let tableReady: Promise<void> | null = null;
function ensureTable(): Promise<void> {
  tableReady ??= pool
    .query(`CREATE TABLE IF NOT EXISTS "team_reports" (
      "token" TEXT PRIMARY KEY,
      "user_id" INTEGER NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
      "data" JSONB NOT NULL,
      "created_at" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
    );
    CREATE INDEX IF NOT EXISTS "team_reports_user_idx" ON "team_reports" ("user_id", "created_at")`)
    .then(() => undefined)
    .catch((e: unknown) => {
      tableReady = null;
      throw e;
    });
  return tableReady!;
}

export const TOKEN_RE = /^[A-Za-z0-9_-]{22}$/;

export async function createReport(userId: number, input: unknown): Promise<{ token: string }> {
  const parsed = reportSchema.safeParse(input);
  if (!parsed.success) {
    const issue = parsed.error.issues[0];
    throw new ReportError(`Nieprawidłowy raport (${issue?.path.join(".") || "?"}: ${issue?.message ?? "błąd"}).`);
  }
  if (JSON.stringify(parsed.data).length > 80_000) throw new ReportError("Raport jest za duży.", 413);
  const token = crypto.randomBytes(16).toString("base64url");
  if (dbMode === "postgres") {
    await ensureTable();
    await pool.query(`INSERT INTO "team_reports" ("token", "user_id", "data") VALUES ($1, $2, $3::jsonb)`, [token, userId, JSON.stringify(parsed.data)]);
    // najstarsze raporty ponad limit usuwamy — linki do nich przestaną działać
    await pool.query(
      `DELETE FROM "team_reports" WHERE "user_id" = $1 AND "token" NOT IN (
        SELECT "token" FROM "team_reports" WHERE "user_id" = $1 ORDER BY "created_at" DESC LIMIT ${MAX_PER_USER})`,
      [userId],
    );
    return { token };
  }
  const all = readFile();
  all[token] = { userId, data: parsed.data, createdAt: new Date().toISOString() };
  const mine = Object.entries(all).filter(([, v]) => v.userId === userId).sort((a, b) => b[1].createdAt.localeCompare(a[1].createdAt));
  for (const [t] of mine.slice(MAX_PER_USER)) delete all[t];
  fs.mkdirSync(path.dirname(FILE), { recursive: true });
  fs.writeFileSync(FILE, JSON.stringify(all));
  return { token };
}

export async function getReport(token: string): Promise<MatchReport | null> {
  if (!TOKEN_RE.test(token)) return null;
  if (dbMode === "postgres") {
    await ensureTable();
    const r = await pool.query(`SELECT "data" FROM "team_reports" WHERE "token" = $1`, [token]);
    return (r.rows[0]?.data as MatchReport | undefined) ?? null;
  }
  return readFile()[token]?.data ?? null;
}
