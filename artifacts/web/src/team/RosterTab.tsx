// Zakładka „Skład”: zawodnicy drużyny, ich forma i wspólna pula championów według ról.
import { useMemo } from "react";
import { Download, RefreshCw } from "lucide-react";
import { ROLES, ROLE_LABEL, type Role } from "@workspace/draft-core";
import { usePlayerReports, type TeamStatus, type Workspace } from "./api";
import { ChampLine, LoginNotice, Notice, PlayerCard, PlayersEditor, Section } from "./ui";

interface Props {
  ws: Workspace;
  update: (fn: (w: Workspace) => void) => void;
  status: TeamStatus;
}

export function RosterTab({ ws, update, status }: Props) {
  const { roster } = ws;
  const { state, loadAll } = usePlayerReports(roster.region, roster.players);
  const loadingAny = Object.values(state).some((s) => s.status === "loading");

  // Pula drużyny: dla każdej roli championy zawodnika z tej roli, od najczęściej granych.
  const pool = useMemo(() => {
    const out = {} as Record<Role, { id: string; games: number; wins: number; player: string }[]>;
    for (const r of ROLES) out[r] = [];
    for (const p of roster.players) {
      const s = state[p.riotId];
      if (s?.status !== "done" || !p.role) continue;
      for (const c of s.report.champions) if (!c.role || c.role === p.role) out[p.role].push({ id: c.id, games: c.games, wins: c.wins, player: p.riotId.split("#")[0]! });
    }
    for (const r of ROLES) out[r].sort((a, b) => b.games - a.games);
    return out;
  }, [roster.players, state]);

  const loaded = roster.players.filter((p) => state[p.riotId]?.status === "done").length;
  const missingRoles = ROLES.filter((r) => !roster.players.some((p) => p.role === r));
  const dupRoles = ROLES.filter((r) => roster.players.filter((p) => p.role === r).length > 1);

  return (
    <div className="flex flex-col gap-4">
      <Section eyebrow="Krok 1" title="Twoja drużyna">
        <div className="mb-3 flex flex-wrap items-center gap-2">
          <input
            value={roster.name}
            onChange={(e) => update((w) => void (w.roster.name = e.target.value.slice(0, 60)))}
            aria-label="Nazwa drużyny"
            className="min-w-0 flex-1 rounded-[8px] border border-line bg-ink/60 px-3 py-2 font-label text-lg font-bold outline-none focus:border-gold"
          />
          <select
            aria-label="Serwer drużyny"
            value={roster.region}
            onChange={(e) => update((w) => void (w.roster.region = e.target.value))}
            className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold"
          >
            {status.regions.map((r) => (
              <option key={r.id} value={r.id}>
                {r.label}
              </option>
            ))}
          </select>
        </div>
        <PlayersEditor players={roster.players} onChange={(players) => update((w) => void (w.roster.players = players))} />
        {(missingRoles.length > 0 || dupRoles.length > 0) && roster.players.length > 0 && (
          <p className="mt-2 text-xs text-subtle">
            {missingRoles.length > 0 && <>Brakuje roli: {missingRoles.map((r) => ROLE_LABEL[r]).join(", ")}. </>}
            {dupRoles.length > 0 && <>Kilku graczy na: {dupRoles.map((r) => ROLE_LABEL[r]).join(", ")} (rezerwowi — w porządku).</>}
          </p>
        )}
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <button className="btn btn-gold" disabled={!status.loggedIn || !status.riot || !roster.players.length || loadingAny} onClick={() => loadAll(false)}>
            <Download size={15} /> {loadingAny ? "Wczytuję…" : "Wczytaj statystyki"}
          </button>
          {loaded > 0 && (
            <button className="btn" disabled={loadingAny} onClick={() => loadAll(true)}>
              <RefreshCw size={15} /> Odśwież
            </button>
          )}
          <span className="text-xs text-subtle">Ostatnie 20 gier rankingowych każdego gracza. Pięciu graczy to zwykle kilkadziesiąt sekund.</span>
        </div>
        {!status.loggedIn && <div className="mt-3"><LoginNotice what="Wczytywanie statystyk zawodników" /></div>}
        {status.loggedIn && !status.riot && <div className="mt-3"><Notice tone="warn">Serwer nie ma teraz klucza API Riot, więc statystyki są niedostępne.</Notice></div>}
      </Section>

      {roster.players.length > 0 && (
        <div className="grid gap-3 lg:grid-cols-2">
          {roster.players.map((p) => (
            <PlayerCard key={p.riotId} player={p} state={state[p.riotId]} onRetry={() => loadAll(true)} />
          ))}
        </div>
      )}

      {loaded > 0 && (
        <Section eyebrow="Pula drużyny" title="Co możecie zagrać">
          <p className="mb-3 text-sm text-subtle">
            Championy z ostatnich gier rankingowych zawodnika przypisanego do roli. Mało gier na roli to sygnał, że pula jest wąska i łatwo ją zbanować.
          </p>
          <div className="grid gap-3 sm:grid-cols-5">
            {ROLES.map((r) => (
              <div key={r} className="min-w-0">
                <div className="eyebrow mb-1">{ROLE_LABEL[r]}</div>
                {pool[r].length ? (
                  pool[r].slice(0, 6).map((c) => <ChampLine key={c.player + c.id} id={c.id} games={c.games} wins={c.wins} />)
                ) : (
                  <p className="text-xs text-subtle">Brak gier na tej roli.</p>
                )}
                {pool[r].length > 0 && pool[r].length <= 2 && <p className="mt-1 text-xs text-warn">Wąska pula — 2 bany wystarczą.</p>}
              </div>
            ))}
          </div>
        </Section>
      )}
    </div>
  );
}
