// Klient Strefy trenera: typy odpowiedzi serwera, pobieranie i zapis przestrzeni (konto albo pamięć przeglądarki).
import { useCallback, useEffect, useRef, useState } from "react";
import { emptyDraft, type Draft, type FearlessMode, type GameResult, type Role, type Side } from "@workspace/draft-core";

export interface TeamStatus {
  riot: boolean;
  loggedIn: boolean;
  leagues: { id: string; label: string; region: string }[];
  days: number[];
  regions: { id: string; label: string }[];
}

export interface ChampionLine {
  id: string;
  games: number;
  wins: number;
  winRate: number;
  kda: number;
  csPerMin: number;
  role: Role | null;
  lastPlayed: number;
  masteryPoints: number | null;
}

export interface PlayerReport {
  account: { gameName: string; tagLine: string };
  region: string;
  ranks: { queue: "solo" | "flex"; tier: string; division: string; lp: number; wins: number; losses: number }[];
  games: number;
  wins: number;
  winRate: number;
  roles: Record<Role, number>;
  mainRole: Role | null;
  form: ("W" | "L")[];
  kda: number;
  csPerMin: number;
  damagePerMin: number;
  killParticipation: number;
  visionPerMin: number;
  champions: ChampionLine[];
  newPicks: string[];
  masteryTop: { id: string; points: number; level: number; lastPlayed: number }[];
  lastGameAt: number | null;
  sampleNote: string;
}

export interface Source {
  name: string;
  url: string;
  license: string;
}

export interface ChampionMeta {
  id: string;
  picks: number;
  bans: number;
  wins: number;
  presence: number;
  winRate: number;
  blueWinRate: number | null;
  redWinRate: number | null;
  roles: Partial<Record<Role, number>>;
}

export interface MetaReport {
  games: number;
  from: number | null;
  to: number | null;
  patches: string[];
  allPatches: string[];
  blueWinRate: number;
  champions: ChampionMeta[];
  source: Source;
}

export interface DraftOrderProfile {
  games: number;
  firstPicks: { id: string; n: number; wins: number }[];
  redOpeners: { id: string; n: number }[];
  earlyPicks: { id: string; n: number }[];
  latePicks: { id: string; n: number }[];
  roleBySlot: Partial<Record<Role, number>>[];
  bansPhase1: { id: string; n: number }[];
  bansPhase2: { id: string; n: number }[];
}

export interface TeamProfile {
  team: string;
  games: number;
  wins: number;
  blue: { games: number; wins: number };
  red: { games: number; wins: number };
  picksByRole: Record<Role, { id: string; games: number; wins: number }[]>;
  bansBy: { id: string; n: number }[];
  bansAgainst: { id: string; n: number }[];
  recent: { date: number; tournament: string; opponent: string; side: Side; win: boolean | null; picks: string[]; bans: string[]; opponentPicks: string[] }[];
  draftOrder: DraftOrderProfile | null;
  source: Source;
}

export interface WsPlayer {
  riotId: string;
  role: Role | null;
  name?: string;
}

export interface Opponent {
  id: string;
  name: string;
  region: string;
  players: WsPlayer[];
  proTeam?: { league: string; name: string } | null;
  banPlan: string[];
  priorityPicks?: string[];
  notes: string;
}

export interface Series {
  opponentId: string | null;
  format: 1 | 3 | 5;
  fearless: FearlessMode;
  games: { ourSide: Side; draft: Draft; result: GameResult }[];
}

export interface Workspace {
  version: 1;
  roster: { name: string; region: string; players: WsPlayer[] };
  opponents: Opponent[];
  series: Series | null;
}

export const emptyWorkspace = (): Workspace => ({ version: 1, roster: { name: "Moja drużyna", region: "euw1", players: [] }, opponents: [], series: null });
export const newSeries = (opponentId: string | null = null): Series => ({ opponentId, format: 3, fearless: "hard", games: [{ ourSide: "blue", draft: emptyDraft(), result: null }] });

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
  }
}

export async function call<T>(url: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, { credentials: "include", ...init });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new ApiError(data.error ?? data.message ?? `Błąd serwera (${res.status}).`, res.status);
  return data as T;
}

export function useTeamStatus() {
  const [status, setStatus] = useState<TeamStatus | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    call<TeamStatus>("/api/team/status").then(setStatus, (e: Error) => setError(e.message));
  }, []);
  return { status, error };
}

export const fetchPlayer = (region: string, riotId: string, games = 20) =>
  call<PlayerReport>(`/api/team/player?region=${encodeURIComponent(region)}&riotId=${encodeURIComponent(riotId)}&games=${games}`);

export const fetchMeta = (league: string, days: number, patch = "") =>
  call<MetaReport>(`/api/team/pro/meta?league=${league}&days=${days}${patch ? `&patch=${encodeURIComponent(patch)}` : ""}`);

export const fetchProTeams = (league: string, days: number) => call<{ teams: { name: string; games: number }[] }>(`/api/team/pro/teams?league=${league}&days=${days}`);

export const fetchProTeam = (league: string, days: number, team: string) =>
  call<TeamProfile>(`/api/team/pro/team?league=${league}&days=${days}&team=${encodeURIComponent(team)}`);

/** Raporty graczy trzymane w pamięci strony, żeby przełączanie zakładek nie pobierało ich od nowa. */
const reportCache = new Map<string, { at: number; report: PlayerReport }>();
const reportKey = (region: string, riotId: string) => `${region}:${riotId.toLowerCase()}`;
export function cachedReport(region: string, riotId: string): PlayerReport | null {
  const hit = reportCache.get(reportKey(region, riotId));
  return hit && Date.now() - hit.at < 15 * 60_000 ? hit.report : null;
}

export type LoadState = { status: "idle" } | { status: "loading" } | { status: "done"; report: PlayerReport } | { status: "error"; error: string };

/**
 * Wczytuje graczy po kolei (serwer i tak ma budżet zapytań do Riot), z wynikiem dla każdego osobno.
 * Zwraca stan według Riot ID.
 */
export function usePlayerReports(region: string, players: WsPlayer[]) {
  const [state, setState] = useState<Record<string, LoadState>>({});
  const running = useRef(false);
  // lista zmienia tożsamość przy każdej edycji przestrzeni — liczy się tylko zestaw Riot ID
  const idsKey = players.map((p) => p.riotId).join("|");
  const ids = useRef(players.map((p) => p.riotId));
  ids.current = players.map((p) => p.riotId);

  const loadAll = useCallback(
    async (force = false) => {
      if (running.current) return;
      running.current = true;
      try {
        for (const k of ids.current) {
          const cached = !force && cachedReport(region, k);
          if (cached) {
            setState((s) => ({ ...s, [k]: { status: "done", report: cached } }));
            continue;
          }
          setState((s) => ({ ...s, [k]: { status: "loading" } }));
          try {
            const report = await fetchPlayer(region, k);
            reportCache.set(reportKey(region, k), { at: Date.now(), report });
            setState((s) => ({ ...s, [k]: { status: "done", report } }));
          } catch (e) {
            setState((s) => ({ ...s, [k]: { status: "error", error: (e as Error).message } }));
            if ((e as ApiError).status === 401) break;
          }
        }
      } finally {
        running.current = false;
      }
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [region, idsKey],
  );

  // pokaż od razu to, co jest już w pamięci; zachowaj stany graczy, którzy nadal są na liście
  useEffect(() => {
    setState((prev) => {
      const next: Record<string, LoadState> = {};
      for (const k of ids.current) {
        const c = cachedReport(region, k);
        next[k] = c ? { status: "done", report: c } : (prev[k] ?? { status: "idle" });
      }
      return next;
    });
  }, [region, idsKey]);

  return { state, loadAll };
}

const LOCAL_KEY = "nd-team-workspace";

function readLocal(): Workspace {
  try {
    const raw = localStorage.getItem(LOCAL_KEY);
    if (raw) {
      const ws = JSON.parse(raw);
      if (ws?.version === 1) return { ...emptyWorkspace(), ...ws };
    }
  } catch {
    /* brak pamięci przeglądarki */
  }
  return emptyWorkspace();
}

function writeLocal(ws: Workspace) {
  try {
    localStorage.setItem(LOCAL_KEY, JSON.stringify(ws));
  } catch {
    /* trudno */
  }
}

export type SaveState = "idle" | "saving" | "saved" | "error";

/**
 * Przestrzeń trenera. Zalogowany: zapis na koncie (z opóźnieniem 1,2 s po ostatniej zmianie).
 * Bez logowania: tylko w tej przeglądarce.
 */
export function useWorkspace(loggedIn: boolean | null) {
  const [ws, setWs] = useState<Workspace>(readLocal);
  const [ready, setReady] = useState(false);
  const [save, setSave] = useState<SaveState>("idle");
  const [saveError, setSaveError] = useState<string | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const dirty = useRef(false);

  useEffect(() => {
    if (loggedIn === null) return;
    if (!loggedIn) {
      setReady(true);
      return;
    }
    let alive = true;
    call<{ data: Workspace; updatedAt: string | null }>("/api/team/workspace")
      .then(({ data, updatedAt }) => {
        if (!alive) return;
        // pierwsze wejście po zalogowaniu: przenieś to, co było zapisane w przeglądarce
        const local = readLocal();
        const localHasData = local.roster.players.length > 0 || local.opponents.length > 0 || local.series;
        if (!updatedAt && localHasData) {
          setWs(local);
          dirty.current = true;
        } else setWs(data);
        setReady(true);
      })
      .catch((e: Error) => {
        if (!alive) return;
        setSaveError(`Nie udało się wczytać zapisanych danych: ${e.message}`);
        setReady(true);
      });
    return () => {
      alive = false;
    };
  }, [loggedIn]);

  useEffect(() => {
    if (!ready) return;
    writeLocal(ws);
    if (!loggedIn || !dirty.current) return;
    if (timer.current) clearTimeout(timer.current);
    timer.current = setTimeout(async () => {
      setSave("saving");
      try {
        await call("/api/team/workspace", { method: "PUT", headers: { "content-type": "application/json" }, body: JSON.stringify(ws) });
        dirty.current = false;
        setSave("saved");
        setSaveError(null);
      } catch (e) {
        setSave("error");
        setSaveError((e as Error).message);
      }
    }, 1200);
    return () => {
      if (timer.current) clearTimeout(timer.current);
    };
  }, [ws, ready, loggedIn]);

  // Zamknięcie lub ukrycie karty przed upływem opóźnienia: wysyłamy zaległe zmiany od razu.
  const latest = useRef(ws);
  latest.current = ws;
  useEffect(() => {
    if (!loggedIn) return;
    const flush = () => {
      if (!dirty.current || !ready) return;
      dirty.current = false;
      fetch("/api/team/workspace", {
        method: "PUT",
        credentials: "include",
        keepalive: true,
        headers: { "content-type": "application/json" },
        body: JSON.stringify(latest.current),
      }).catch(() => {
        dirty.current = true;
      });
    };
    const onVisibility = () => document.visibilityState === "hidden" && flush();
    window.addEventListener("pagehide", flush);
    document.addEventListener("visibilitychange", onVisibility);
    return () => {
      window.removeEventListener("pagehide", flush);
      document.removeEventListener("visibilitychange", onVisibility);
    };
  }, [loggedIn, ready]);

  const update = useCallback((fn: (draft: Workspace) => void) => {
    dirty.current = true;
    setWs((prev) => {
      const next = structuredClone(prev);
      fn(next);
      return next;
    });
  }, []);

  return { ws, update, ready, save, saveError };
}

export const RIOT_ID_RE = /^[^#]{1,32}#[^#]{1,8}$/;

export const tierLabel = (r: PlayerReport["ranks"][number] | undefined) =>
  r ? `${r.tier.charAt(0)}${r.tier.slice(1).toLowerCase()}${r.division ? ` ${r.division}` : ""} · ${r.lp} LP` : "Bez rangi";

export const uid = () => Math.random().toString(36).slice(2, 10);
