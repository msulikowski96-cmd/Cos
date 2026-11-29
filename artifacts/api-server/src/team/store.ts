// Zapis przestrzeni trenera: jeden dokument JSON na konto (skład, rywale, plany banów, seria draftu).
// W produkcji tabela "team_workspaces" w PostgreSQL, lokalnie plik .local/team-workspaces.json.
import fs from "node:fs";
import path from "node:path";
import { z } from "zod";
import { dbMode, pool } from "@workspace/db";

const riotId = z.string().trim().min(3).max(45).regex(/^[^#]{1,32}#[^#]{1,8}$/, "Riot ID w formacie Nazwa#TAG");
const role = z.enum(["T", "J", "M", "A", "S"]).nullable();
const champ = z.string().max(40);
const slots = z.array(champ.nullable()).length(5);
const player = z.object({ riotId, role, name: z.string().max(40).optional() });
const region = z.string().max(6);

const draft = z.object({ blue: slots, red: slots, blueBans: slots, redBans: slots });

export const workspaceSchema = z.object({
  version: z.literal(1),
  roster: z.object({ name: z.string().max(60), region, players: z.array(player).max(10) }),
  opponents: z
    .array(
      z.object({
        id: z.string().max(40),
        name: z.string().max(60),
        region,
        players: z.array(player).max(10),
        proTeam: z.object({ league: z.string().max(20), name: z.string().max(80) }).nullable().optional(),
        banPlan: z.array(champ).max(10),
        priorityPicks: z.array(champ).max(15).optional(),
        notes: z.string().max(4000),
      }),
    )
    .max(20),
  series: z
    .object({
      opponentId: z.string().max(40).nullable(),
      format: z.union([z.literal(1), z.literal(3), z.literal(5)]),
      fearless: z.enum(["off", "hard", "soft"]),
      games: z.array(z.object({ ourSide: z.enum(["blue", "red"]), draft, result: z.enum(["win", "loss"]).nullable() })).min(1).max(5),
    })
    .nullable(),
});

export type Workspace = z.infer<typeof workspaceSchema>;

export const emptyWorkspace = (): Workspace => ({ version: 1, roster: { name: "Moja drużyna", region: "euw1", players: [] }, opponents: [], series: null });

// globalny parser JSON przyjmuje do 100 KB
const MAX_BYTES = 90_000;
const FILE = path.resolve(process.cwd(), ".local", "team-workspaces.json");

type FileEntry = { data: unknown; updatedAt: string };

function readFile(): Record<string, FileEntry> {
  try {
    return fs.existsSync(FILE) ? JSON.parse(fs.readFileSync(FILE, "utf8")) : {};
  } catch {
    return {};
  }
}

let tableReady: Promise<void> | null = null;
function ensureTable(): Promise<void> {
  tableReady ??= pool
    .query(`CREATE TABLE IF NOT EXISTS "team_workspaces" (
      "user_id" INTEGER PRIMARY KEY REFERENCES "users"("id") ON DELETE CASCADE,
      "data" JSONB NOT NULL,
      "updated_at" TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
    )`)
    .then(() => undefined)
    .catch((e: unknown) => {
      tableReady = null;
      throw e;
    });
  return tableReady!;
}

export async function loadWorkspace(userId: number): Promise<{ data: Workspace; updatedAt: string | null }> {
  if (dbMode === "postgres") {
    await ensureTable();
    const r = await pool.query(`SELECT "data", "updated_at" FROM "team_workspaces" WHERE "user_id" = $1`, [userId]);
    const row = r.rows[0];
    if (!row) return { data: emptyWorkspace(), updatedAt: null };
    const parsed = workspaceSchema.safeParse(row.data);
    return { data: parsed.success ? parsed.data : emptyWorkspace(), updatedAt: new Date(row.updated_at).toISOString() };
  }
  const entry = readFile()[String(userId)];
  const parsed = workspaceSchema.safeParse(entry?.data);
  return { data: parsed.success ? parsed.data : emptyWorkspace(), updatedAt: parsed.success ? entry!.updatedAt : null };
}

export class WorkspaceError extends Error {
  constructor(message: string, readonly status = 400) {
    super(message);
  }
}

export async function saveWorkspace(userId: number, input: unknown): Promise<{ updatedAt: string }> {
  const parsed = workspaceSchema.safeParse(input);
  if (!parsed.success) {
    const issue = parsed.error.issues[0];
    throw new WorkspaceError(`Nieprawidłowe dane (${issue?.path.join(".") || "?"}: ${issue?.message ?? "błąd"}).`);
  }
  const json = JSON.stringify(parsed.data);
  if (json.length > MAX_BYTES) throw new WorkspaceError("Za dużo danych do zapisania — usuń część rywali albo notatek.", 413);
  if (dbMode === "postgres") {
    await ensureTable();
    const r = await pool.query(
      `INSERT INTO "team_workspaces" ("user_id", "data", "updated_at") VALUES ($1, $2::jsonb, NOW())
       ON CONFLICT ("user_id") DO UPDATE SET "data" = EXCLUDED."data", "updated_at" = NOW()
       RETURNING "updated_at"`,
      [userId, json],
    );
    return { updatedAt: new Date(r.rows[0].updated_at).toISOString() };
  }
  const all = readFile();
  const updatedAt = new Date().toISOString();
  all[String(userId)] = { data: parsed.data, updatedAt };
  fs.mkdirSync(path.dirname(FILE), { recursive: true });
  fs.writeFileSync(FILE, JSON.stringify(all));
  return { updatedAt };
}
