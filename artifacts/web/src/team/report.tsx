// Raport przed meczem: budowanie z danych scoutingu, widok (także do druku) i zapis jako link.
import type { ReactNode } from "react";
import { Ban, Sparkles, Star } from "lucide-react";
import { ROLES, ROLE_LABEL, type Role } from "@workspace/draft-core";
import { ChampIcon } from "@/draft/components/ChampIcon";
import { call, tierLabel, type LoadState, type Opponent, type TeamProfile } from "./api";
import { FormDots, champName } from "./ui";

export interface MatchReport {
  version: 1;
  createdAt: number;
  team: string;
  opponent: string;
  notes: string;
  banPlan: string[];
  priorityPicks: string[];
  players: { riotId: string; role: Role | null; rank: string; games: number; winRate: number; form: ("W" | "L")[]; top: { id: string; games: number; wins: number }[]; newPicks: string[] }[];
  suggestions: { id: string; why: string }[];
  pro: {
    league: string;
    team: string;
    games: number;
    wins: number;
    picksByRole: Record<Role, { id: string; games: number; wins: number }[]>;
    bansAgainst: { id: string; n: number }[];
    draft: { games: number; firstPicks: { id: string; n: number }[]; redOpeners: { id: string; n: number }[]; latePicks: { id: string; n: number }[]; bansPhase2: { id: string; n: number }[]; lastPickRole: string } | null;
  } | null;
}

const counted = (l: { id: string; n: number }[], k: number) => l.slice(0, k).map(({ id, n }) => ({ id, n }));

export function buildReport(args: {
  team: string;
  opp: Opponent;
  players: Record<string, LoadState>;
  suggestions: { id: string; reasons: { player: string; games: number; winRate: number }[] }[];
  pro: TeamProfile | null;
  leagueLabel: string;
}): MatchReport {
  const { opp, pro } = args;
  const lastSlot = pro?.draftOrder?.roleBySlot[4];
  const lastRole = lastSlot ? Object.entries(lastSlot).sort((a, b) => b[1] - a[1])[0] : undefined;
  return {
    version: 1,
    createdAt: Date.now(),
    team: args.team.slice(0, 60),
    opponent: opp.name.slice(0, 60),
    notes: opp.notes.slice(0, 4000),
    banPlan: opp.banPlan.slice(0, 10),
    priorityPicks: (opp.priorityPicks ?? []).slice(0, 15),
    players: opp.players.flatMap((p) => {
      const s = args.players[p.riotId];
      if (s?.status !== "done") return [];
      const r = s.report;
      return [{
        riotId: p.riotId,
        role: p.role,
        rank: tierLabel(r.ranks.find((x) => x.queue === "solo") ?? r.ranks[0]),
        games: r.games,
        winRate: r.winRate,
        form: r.form.slice(0, 10),
        top: r.champions.slice(0, 6).map(({ id, games, wins }) => ({ id, games, wins })),
        newPicks: r.newPicks.slice(0, 10),
      }];
    }),
    suggestions: args.suggestions.slice(0, 10).map((s) => ({ id: s.id, why: s.reasons.map((r) => `${r.player}: ${r.games} gier, ${r.winRate}%`).join(" · ").slice(0, 200) })),
    pro: pro
      ? {
          league: args.leagueLabel.slice(0, 30),
          team: pro.team.slice(0, 80),
          games: pro.games,
          wins: pro.wins,
          picksByRole: Object.fromEntries(ROLES.map((r) => [r, pro.picksByRole[r].slice(0, 4)])) as Record<Role, { id: string; games: number; wins: number }[]>,
          bansAgainst: counted(pro.bansAgainst, 8),
          draft: pro.draftOrder
            ? {
                games: pro.draftOrder.games,
                firstPicks: counted(pro.draftOrder.firstPicks, 6),
                redOpeners: counted(pro.draftOrder.redOpeners, 6),
                latePicks: counted(pro.draftOrder.latePicks, 6),
                bansPhase2: counted(pro.draftOrder.bansPhase2, 6),
                lastPickRole: lastRole ? `${ROLE_LABEL[lastRole[0] as Role]} (${Math.round(lastRole[1])}%)` : "",
              }
            : null,
        }
      : null,
  };
}

export const shareReport = (r: MatchReport) => call<{ token: string }>("/api/team/reports", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(r) });
export const loadSharedReport = (token: string) => call<MatchReport>(`/api/team/reports/${encodeURIComponent(token)}`);

const dateFmt = new Intl.DateTimeFormat("pl-PL", { day: "numeric", month: "long", year: "numeric", hour: "2-digit", minute: "2-digit" });

function Icons({ list, size = 30, label }: { list: { id: string; n?: number }[] | string[]; size?: number; label?: (x: { id: string; n?: number }) => string }) {
  const items = (list as (string | { id: string; n?: number })[]).map((x) => (typeof x === "string" ? { id: x } : x));
  if (!items.length) return <p className="text-sm text-subtle">—</p>;
  return (
    <div className="flex flex-wrap gap-2">
      {items.map((x) => (
        <span key={x.id} className="flex items-center gap-1.5 rounded-[8px] border border-line py-0.5 pl-0.5 pr-2 text-xs">
          <ChampIcon id={x.id} size={size} />
          <span>
            <span className="block font-semibold">{champName(x.id)}</span>
            {(label || x.n !== undefined) && <span className="num block text-subtle">{label ? label(x) : `${x.n}×`}</span>}
          </span>
        </span>
      ))}
    </div>
  );
}

function Block({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="report-block break-inside-avoid">
      <h2 className="mb-2 font-label text-lg font-bold uppercase tracking-wide">{title}</h2>
      {children}
    </section>
  );
}

/** Raport — ten sam widok w Strefie trenera, pod linkiem i na wydruku. */
export function MatchReportView({ r }: { r: MatchReport }) {
  return (
    <article className="report-sheet flex flex-col gap-5">
      <header>
        <div className="eyebrow !text-gold">Raport przed meczem · {dateFmt.format(r.createdAt)}</div>
        <h1 className="font-display text-4xl font-extrabold uppercase leading-none tracking-wide sm:text-5xl">
          {r.team} <span className="text-subtle">vs</span> <span className="text-gold">{r.opponent}</span>
        </h1>
      </header>

      <div className="grid gap-5 sm:grid-cols-2">
        <Block title="Nasze bany">
          <div className="flex items-center gap-1.5 text-xs text-subtle">
            <Ban size={13} /> w kolejności priorytetu
          </div>
          <div className="mt-2">
            <Icons list={r.banPlan} />
          </div>
        </Block>
        <Block title="Nasze priorytety">
          <div className="flex items-center gap-1.5 text-xs text-subtle">
            <Star size={13} /> bierzemy, jeśli zostaną
          </div>
          <div className="mt-2">
            <Icons list={r.priorityPicks} />
          </div>
        </Block>
      </div>

      {r.pro && (
        <Block title={`${r.pro.team} w meczach ligowych (${r.pro.league})`}>
          <p className="mb-3 text-sm text-subtle">
            {r.pro.games} gier, {r.pro.wins} wygranych. {r.pro.draft?.lastPickRole && <>Ostatni pick najczęściej: <strong className="text-text">{r.pro.draft.lastPickRole}</strong>.</>}
          </p>
          <div className="grid gap-3 sm:grid-cols-5">
            {ROLES.map((role) => (
              <div key={role}>
                <div className="eyebrow mb-1">{ROLE_LABEL[role]}</div>
                <Icons list={(r.pro!.picksByRole[role] ?? []).map((c) => ({ id: c.id, n: c.games }))} size={26} label={(x) => `${x.n} gier`} />
              </div>
            ))}
          </div>
          {r.pro.draft && (
            <div className="mt-4 grid gap-4 sm:grid-cols-2">
              <div>
                <div className="eyebrow mb-1">Pierwszy pick po niebieskiej</div>
                <Icons list={r.pro.draft.firstPicks} size={26} />
              </div>
              <div>
                <div className="eyebrow mb-1">Otwarcie po czerwonej (R1–R2)</div>
                <Icons list={r.pro.draft.redOpeners} size={26} />
              </div>
              <div>
                <div className="eyebrow mb-1">Chowają na koniec (picki 4–5)</div>
                <Icons list={r.pro.draft.latePicks} size={26} />
              </div>
              <div>
                <div className="eyebrow mb-1">Banują w 2. fazie</div>
                <Icons list={r.pro.draft.bansPhase2} size={26} />
              </div>
            </div>
          )}
          <div className="mt-4">
            <div className="eyebrow mb-1">Rywale banują przeciwko nim</div>
            <Icons list={r.pro.bansAgainst} size={26} />
          </div>
        </Block>
      )}

      {r.players.length > 0 && (
        <Block title="Zawodnicy rywala (solo queue)">
          <div className="grid gap-3 sm:grid-cols-2">
            {r.players.map((p) => (
              <div key={p.riotId} className="break-inside-avoid rounded-[10px] border border-line p-3">
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <span className="font-label text-base font-bold">
                    {p.role ? `${ROLE_LABEL[p.role]} · ` : ""}
                    {p.riotId}
                  </span>
                  <span className="text-xs text-subtle">{p.rank}</span>
                </div>
                <div className="mt-1 flex items-center gap-2 text-xs text-subtle">
                  {p.games} gier, {p.winRate}% <FormDots form={p.form} />
                </div>
                <div className="mt-2">
                  <Icons list={p.top.map((c) => ({ id: c.id, n: c.games }))} size={26} label={(x) => `${x.n} gier · ${Math.round(((p.top.find((c) => c.id === x.id)?.wins ?? 0) / Math.max(x.n ?? 1, 1)) * 100)}%`} />
                </div>
                {p.newPicks.length > 0 && (
                  <p className="mt-2 flex items-center gap-1.5 text-xs text-gold">
                    <Sparkles size={12} /> Nowe: {p.newPicks.map(champName).join(", ")}
                  </p>
                )}
              </div>
            ))}
          </div>
        </Block>
      )}

      {r.suggestions.length > 0 && (
        <Block title="Kogo jeszcze warto banować">
          <ul className="flex flex-col gap-1.5">
            {r.suggestions.map((s) => (
              <li key={s.id} className="flex items-center gap-2 text-sm">
                <ChampIcon id={s.id} size={24} />
                <strong>{champName(s.id)}</strong>
                <span className="text-xs text-subtle">{s.why}</span>
              </li>
            ))}
          </ul>
        </Block>
      )}

      {r.notes && (
        <Block title="Notatki">
          <p className="whitespace-pre-wrap text-sm">{r.notes}</p>
        </Block>
      )}

      <footer className="text-xs text-subtle">
        Statystyki solo queue z API Riot Games{r.pro ? ", mecze ligowe z Leaguepedii (CC BY-SA 3.0)" : ""}. Przygotowano w Nexus Draft — Strefa trenera.
      </footer>
    </article>
  );
}
