// Wspólne elementy Strefy trenera.
import { useState, type ReactNode } from "react";
import { Link } from "wouter";
import { AlertTriangle, Loader2, Plus, RefreshCw, Sparkles, Trash2, UserRound } from "lucide-react";
import { CHAMP_BY_ID, ROLES, ROLE_LABEL, type Role } from "@workspace/draft-core";
import { ChampIcon } from "@/draft/components/ChampIcon";
import { RIOT_ID_RE, tierLabel, type DraftOrderProfile, type LoadState, type PlayerReport, type TeamProfile, type WsPlayer } from "./api";

export const champName = (id: string) => CHAMP_BY_ID[id]?.name ?? id;

export function Section({ eyebrow, title, children, actions, className = "" }: { eyebrow: string; title: string; children: ReactNode; actions?: ReactNode; className?: string }) {
  return (
    <section className={`section rise ${className}`}>
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div className="min-w-0">
          <div className="eyebrow">{eyebrow}</div>
          <h2 className="mb-3 mt-0.5 text-xl font-bold uppercase tracking-wide sm:text-2xl">{title}</h2>
        </div>
        {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
      </div>
      {children}
    </section>
  );
}

export function Notice({ tone = "info", children }: { tone?: "info" | "warn" | "bad"; children: ReactNode }) {
  const color = tone === "bad" ? "var(--bad)" : tone === "warn" ? "var(--warn)" : "var(--gold)";
  return (
    <div className="flex items-start gap-2 rounded-[10px] border px-3 py-2 text-sm" style={{ borderColor: `color-mix(in srgb, ${color} 45%, transparent)`, background: `color-mix(in srgb, ${color} 10%, transparent)` }}>
      <AlertTriangle size={16} className="mt-0.5 shrink-0" style={{ color }} aria-hidden />
      <div className="min-w-0">{children}</div>
    </div>
  );
}

export function LoginNotice({ what }: { what: string }) {
  return (
    <Notice>
      {what} wymaga zalogowania, bo pobiera dane z API Riot Games dla wielu kont naraz.{" "}
      <Link href="/auth" className="font-bold text-gold underline">
        Zaloguj się
      </Link>{" "}
      — zapiszemy też skład i plany na twoim koncie.
    </Notice>
  );
}

export function FormDots({ form }: { form: ("W" | "L")[] }) {
  if (!form.length) return <span className="text-xs text-subtle">brak gier</span>;
  return (
    <span className="inline-flex gap-[3px]" aria-label={`Ostatnie gry: ${form.map((f) => (f === "W" ? "wygrana" : "porażka")).join(", ")}`}>
      {form.map((f, i) => (
        <span key={i} className="h-2.5 w-2.5 rounded-full" style={{ background: f === "W" ? "var(--good)" : "var(--red)" }} title={f === "W" ? "Wygrana" : "Porażka"} />
      ))}
    </span>
  );
}

export function RoleSelect({ value, onChange, label }: { value: Role | null; onChange: (r: Role | null) => void; label: string }) {
  return (
    <select
      aria-label={label}
      value={value ?? ""}
      onChange={(e) => onChange((e.target.value || null) as Role | null)}
      className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold"
    >
      <option value="">Rola?</option>
      {ROLES.map((r) => (
        <option key={r} value={r}>
          {ROLE_LABEL[r]}
        </option>
      ))}
    </select>
  );
}

/** Lista Riot ID z rolami (skład albo rywal). */
export function PlayersEditor({ players, onChange, max = 10, placeholder = "Nazwa#TAG" }: { players: WsPlayer[]; onChange: (p: WsPlayer[]) => void; max?: number; placeholder?: string }) {
  const [draft, setDraft] = useState("");
  const [role, setRole] = useState<Role | null>(null);
  const [err, setErr] = useState<string | null>(null);
  const add = () => {
    const id = draft.trim().replace(/\s*#\s*/, "#");
    if (!RIOT_ID_RE.test(id)) return setErr("Wpisz Riot ID w formacie Nazwa#TAG.");
    if (players.some((p) => p.riotId.toLowerCase() === id.toLowerCase())) return setErr("Ten gracz już jest na liście.");
    if (players.length >= max) return setErr(`Maksymalnie ${max} graczy.`);
    const used = new Set(players.map((p) => p.role));
    onChange([...players, { riotId: id, role: role ?? ROLES.find((r) => !used.has(r)) ?? null }]);
    setDraft("");
    setRole(null);
    setErr(null);
  };
  return (
    <div className="flex flex-col gap-2">
      {players.map((p, i) => (
        <div key={p.riotId} className="flex items-center gap-2">
          <RoleSelect label={`Rola gracza ${p.riotId}`} value={p.role} onChange={(r) => onChange(players.map((x, j) => (j === i ? { ...x, role: r } : x)))} />
          <span className="min-w-0 flex-1 truncate font-label text-base font-bold">{p.riotId}</span>
          <button className="btn !p-2" aria-label={`Usuń ${p.riotId}`} onClick={() => onChange(players.filter((_, j) => j !== i))}>
            <Trash2 size={14} />
          </button>
        </div>
      ))}
      {players.length < max && (
        <form
          className="flex flex-wrap items-center gap-2"
          onSubmit={(e) => {
            e.preventDefault();
            add();
          }}
        >
          <RoleSelect label="Rola nowego gracza" value={role} onChange={setRole} />
          <input
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            placeholder={placeholder}
            aria-label="Riot ID gracza"
            className="min-w-0 flex-1 rounded-[8px] border border-line bg-ink/60 px-3 py-2 text-base outline-none focus:border-gold"
            autoComplete="off"
          />
          <button type="submit" className="btn">
            <Plus size={15} /> Dodaj
          </button>
        </form>
      )}
      {err && <p className="text-sm text-bad">{err}</p>}
    </div>
  );
}

function Stat({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="min-w-0">
      <div className="eyebrow !text-[0.62rem]">{label}</div>
      <div className="num font-label text-base font-bold">{value}</div>
    </div>
  );
}

export function ChampLine({ id, games, wins, sub, highlight }: { id: string; games: number; wins: number; sub?: string; highlight?: boolean }) {
  const wr = games ? Math.round((wins / games) * 100) : 0;
  return (
    <div className={`flex min-w-0 items-center gap-2 rounded-[8px] p-1 ${highlight ? "bg-gold-soft" : ""}`} title={`${champName(id)}: ${games} gier, ${wr}% wygranych`}>
      <ChampIcon id={id} size={30} />
      <div className="min-w-0 leading-tight">
        <div className="truncate text-sm font-semibold">{champName(id)}</div>
        <div className="num text-[0.72rem] text-subtle">
          {games} {games === 1 ? "gra" : games < 5 ? "gry" : "gier"} · <span style={{ color: wr >= 55 ? "var(--good)" : wr < 45 ? "var(--bad)" : undefined }}>{wr}%</span>
          {sub ? ` · ${sub}` : ""}
        </div>
      </div>
    </div>
  );
}

/** Karta gracza z raportem albo stanem wczytywania. */
export function PlayerCard({ player, state, onRetry }: { player: WsPlayer; state: LoadState | undefined; onRetry?: () => void }) {
  const head = (
    <div className="flex items-center gap-2">
      <span className="grid h-8 w-8 shrink-0 place-items-center rounded-full border border-line bg-panel-2 font-label text-xs font-bold text-gold">{player.role ? ROLE_LABEL[player.role].slice(0, 3) : <UserRound size={14} />}</span>
      <div className="min-w-0">
        <div className="truncate font-label text-lg font-bold leading-tight">{player.riotId}</div>
        {state?.status === "done" && <div className="text-xs text-subtle">{tierLabel(state.report.ranks.find((r) => r.queue === "solo") ?? state.report.ranks[0])}</div>}
      </div>
    </div>
  );
  if (!state || state.status === "idle")
    return (
      <div className="section !p-3">
        {head}
        <p className="mt-2 text-sm text-subtle">Nie wczytano jeszcze statystyk.</p>
      </div>
    );
  if (state.status === "loading")
    return (
      <div className="section !p-3">
        {head}
        <p className="mt-2 flex items-center gap-2 text-sm text-subtle">
          <Loader2 size={14} className="animate-spin" /> Pobieram ostatnie gry rankingowe…
        </p>
      </div>
    );
  if (state.status === "error")
    return (
      <div className="section !p-3">
        {head}
        <p className="mt-2 text-sm text-bad">{state.error}</p>
        {onRetry && (
          <button className="btn mt-2 !py-1.5 !text-xs" onClick={onRetry}>
            <RefreshCw size={13} /> Spróbuj ponownie
          </button>
        )}
      </div>
    );
  const r = state.report;
  const offRole = player.role && r.mainRole && r.mainRole !== player.role;
  return (
    <div className="section !p-3">
      {head}
      <div className="mt-3 grid grid-cols-3 gap-x-3 gap-y-2 sm:grid-cols-6">
        <Stat label="Gry" value={r.games} />
        <Stat label="Wygrane" value={`${r.winRate}%`} />
        <Stat label="KDA" value={r.kda} />
        <Stat label="CS/min" value={r.csPerMin} />
        <Stat label="KP" value={`${r.killParticipation}%`} />
        <Stat label="Obr./min" value={r.damagePerMin} />
      </div>
      <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-subtle">
        <span className="flex items-center gap-1.5">
          Forma <FormDots form={r.form} />
        </span>
        {r.mainRole && (
          <span>
            Najczęściej: <strong className="text-text">{ROLE_LABEL[r.mainRole]}</strong> ({r.roles[r.mainRole]}/{r.games})
          </span>
        )}
      </div>
      {offRole && (
        <p className="mt-2 text-xs text-warn">
          W składzie jako {ROLE_LABEL[player.role!]}, a ostatnio gra głównie {ROLE_LABEL[r.mainRole!]}.
        </p>
      )}
      {r.champions.length > 0 && (
        <div className="mt-3 grid grid-cols-2 gap-1 sm:grid-cols-3">
          {r.champions.slice(0, 6).map((c) => (
            <ChampLine key={c.id} id={c.id} games={c.games} wins={c.wins} sub={`KDA ${c.kda}`} highlight={r.newPicks.includes(c.id)} />
          ))}
        </div>
      )}
      {r.newPicks.length > 0 && (
        <p className="mt-2 flex items-center gap-1.5 text-xs text-gold">
          <Sparkles size={13} /> Nowe picki (ostatnie 14 dni, mało maestrii): {r.newPicks.map(champName).join(", ")}
        </p>
      )}
      {r.sampleNote && <p className="mt-2 text-xs text-subtle">{r.sampleNote}</p>}
    </div>
  );
}

export function SourceNote({ source }: { source?: { name: string; url: string; license: string } }) {
  return (
    <p className="mt-3 text-xs text-subtle">
      Dane meczów zawodowych:{" "}
      <a href={source?.url ?? "https://lol.fandom.com"} target="_blank" rel="noreferrer" className="underline">
        {source?.name ?? "Leaguepedia"}
      </a>{" "}
      (licencja {source?.license ?? "CC BY-SA 3.0"}). Wyniki liczymy sami z tych danych.
    </p>
  );
}

const dateFmt = new Intl.DateTimeFormat("pl-PL", { day: "numeric", month: "short" });

/** Profil drużyny zawodowej: picki według ról, bany, ostatnie gry. */
export function ProTeamView({ profile, onBan }: { profile: TeamProfile; onBan?: (id: string) => void }) {
  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap gap-x-5 gap-y-1 text-sm">
        <span>
          <strong className="num">{profile.games}</strong> gier, <strong className="num">{profile.wins}</strong> wygranych ({profile.games ? Math.round((profile.wins / profile.games) * 100) : 0}%)
        </span>
        <span className="text-blue">Niebiescy: {profile.blue.wins}/{profile.blue.games}</span>
        <span className="text-red">Czerwoni: {profile.red.wins}/{profile.red.games}</span>
      </div>
      <div className="grid gap-3 sm:grid-cols-5">
        {ROLES.map((r) => (
          <div key={r} className="min-w-0">
            <div className="eyebrow mb-1">{ROLE_LABEL[r]}</div>
            {profile.picksByRole[r].slice(0, 4).map((c) => (
              <ChampLine key={c.id} id={c.id} games={c.games} wins={c.wins} />
            ))}
          </div>
        ))}
      </div>
      {profile.draftOrder && <DraftOrderView d={profile.draftOrder} onBan={onBan} />}
      <div className="grid gap-3 sm:grid-cols-2">
        <BanList title="Banują przeciwko nim" hint="Czego boją się rywale" items={profile.bansAgainst} onBan={onBan} />
        <BanList title="Sami banują" hint="Czego nie chcą widzieć po drugiej stronie" items={profile.bansBy} onBan={onBan} />
      </div>
      <div>
        <div className="eyebrow mb-1.5">Ostatnie gry</div>
        <div className="flex flex-col gap-1.5">
          {profile.recent.slice(0, 6).map((g, i) => (
            <div key={i} className="flex flex-wrap items-center gap-2 rounded-[8px] border border-line px-2 py-1.5 text-sm">
              <span className="num w-14 shrink-0 text-xs text-subtle">{g.date ? dateFmt.format(g.date) : "—"}</span>
              <span className="w-4 shrink-0 font-bold" style={{ color: g.win ? "var(--good)" : g.win === false ? "var(--red)" : undefined }}>
                {g.win ? "W" : g.win === false ? "P" : "?"}
              </span>
              <span className="min-w-0 flex-1 truncate">
                vs <strong>{g.opponent}</strong> <span className="text-xs" style={{ color: `var(--${g.side})` }}>({g.side === "blue" ? "niebiescy" : "czerwoni"})</span>
              </span>
              <span className="flex gap-0.5">
                {g.picks.map((id) => (
                  <ChampIcon key={id} id={id} size={22} />
                ))}
              </span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

const SLOT_HINT = ["1. pick", "2. pick", "3. pick", "4. pick", "5. pick (ostatni)"];

/** Kolejność draftu drużyny pro: co pokazują wcześnie, co chowają na koniec, jak rozkładają role i bany. */
export function DraftOrderView({ d, onBan }: { d: DraftOrderProfile; onBan?: (id: string) => void }) {
  return (
    <div className="rounded-[10px] border border-line p-3">
      <div className="eyebrow">Kolejność draftu · {d.games} gier</div>
      <p className="mb-3 text-xs text-subtle">
        Picki 1–3 padają w pierwszej fazie, zanim rywal pokaże skład — to postacie, których drużyna się nie boi odsłonić. Picki 4–5 to zwykle counterpicki i to, co chowa na koniec.
      </p>
      <div className="grid gap-3 sm:grid-cols-2">
        <BanList title="Pierwszy pick po niebieskiej" hint="Co biorą od razu (B1)" items={d.firstPicks} onBan={onBan} />
        <BanList title="Otwarcie po czerwonej" hint="Dwa pierwsze picki (R1–R2)" items={d.redOpeners} onBan={onBan} />
        <BanList title="Wcześnie (picki 1–3)" hint="Bez obaw o counter" items={d.earlyPicks} onBan={onBan} />
        <BanList title="Późno (picki 4–5)" hint="Counterpicki i ukryte postacie" items={d.latePicks} onBan={onBan} />
        <BanList title="Bany w 1. fazie" hint="Co wyrzucają od razu" items={d.bansPhase1} onBan={onBan} />
        <BanList title="Bany w 2. fazie" hint="Celowane pod wasz skład" items={d.bansPhase2} onBan={onBan} />
      </div>
      <div className="mt-3">
        <div className="eyebrow mb-1">Która rola na którym picku</div>
        <div className="grid gap-1.5 sm:grid-cols-5">
          {d.roleBySlot.map((slot, i) => {
            const sorted = Object.entries(slot).sort((a, b) => b[1] - a[1]);
            return (
              <div key={i} className="rounded-[8px] border border-line px-2 py-1.5 text-xs">
                <div className="font-bold text-text">{SLOT_HINT[i]}</div>
                {sorted.slice(0, 2).map(([r, v]) => (
                  <div key={r} className="num text-subtle">
                    {ROLE_LABEL[r as Role]} {Math.round(v)}%
                  </div>
                ))}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}

function BanList({ title, hint, items, onBan }: { title: string; hint: string; items: { id: string; n: number }[]; onBan?: (id: string) => void }) {
  return (
    <div>
      <div className="eyebrow">{title}</div>
      <p className="mb-1.5 text-xs text-subtle">{hint}</p>
      <div className="flex flex-wrap gap-1.5">
        {items.slice(0, 8).map((b) => (
          <button
            key={b.id}
            className="flex items-center gap-1.5 rounded-[8px] border border-line px-1.5 py-1 text-xs hover:border-gold disabled:cursor-default"
            onClick={() => onBan?.(b.id)}
            disabled={!onBan}
            title={onBan ? `Dodaj ${champName(b.id)} do planu banów` : champName(b.id)}
          >
            <ChampIcon id={b.id} size={22} /> <span className="num">{b.n}×</span>
          </button>
        ))}
        {!items.length && <span className="text-xs text-subtle">Brak danych.</span>}
      </div>
    </div>
  );
}
