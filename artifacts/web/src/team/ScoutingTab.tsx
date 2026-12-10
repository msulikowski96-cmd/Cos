// Zakładka „Scouting”: rywale (konta solo queue i/lub drużyna z ligi pro), propozycje banów i plan na mecz.
import { useEffect, useMemo, useState } from "react";
import { Ban, Check, Download, FileText, Link2, Loader2, Plus, Printer, Search, Trash2, X } from "lucide-react";
import { emptyDraft, suggestBans } from "@workspace/draft-core";
import { ChampIcon } from "@/draft/components/ChampIcon";
import { ChampionPicker } from "@/draft/components/ChampionPicker";
import { fetchProTeam, fetchProTeams, usePlayerReports, uid, type Opponent, type TeamProfile, type TeamStatus, type Workspace } from "./api";
import { LoginNotice, Notice, PlayerCard, PlayersEditor, ProTeamView, Section, SourceNote, champName } from "./ui";
import { MatchReportView, buildReport, shareReport, type MatchReport } from "./report";

interface Props {
  ws: Workspace;
  update: (fn: (w: Workspace) => void) => void;
  status: TeamStatus;
  selectedId: string | null;
  onSelect: (id: string | null) => void;
  onOpenSeries: (opponentId: string) => void;
}

export function ScoutingTab({ ws, update, status, selectedId, onSelect, onOpenSeries }: Props) {
  const opp = ws.opponents.find((o) => o.id === selectedId) ?? ws.opponents[0] ?? null;
  const edit = (fn: (o: Opponent) => void) =>
    update((w) => {
      const o = w.opponents.find((x) => x.id === opp?.id);
      if (o) fn(o);
    });

  const add = () => {
    const id = uid();
    update((w) => void w.opponents.push({ id, name: `Rywal ${w.opponents.length + 1}`, region: w.roster.region, players: [], proTeam: null, banPlan: [], priorityPicks: [], notes: "" }));
    onSelect(id);
  };

  return (
    <div className="flex flex-col gap-4">
      <Section
        eyebrow="Rywale"
        title="Scouting"
        actions={
          <button className="btn" onClick={add} disabled={ws.opponents.length >= 20}>
            <Plus size={15} /> Nowy rywal
          </button>
        }
      >
        {ws.opponents.length === 0 ? (
          <p className="text-sm text-subtle">
            Dodaj rywala: wpisz konta jego zawodników (solo queue) albo wybierz drużynę z ligi zawodowej. Dostaniesz pule championów, nowe picki i propozycje banów, które od razu trafią do planu na mecz.
          </p>
        ) : (
          <div className="flex flex-wrap gap-1.5">
            {ws.opponents.map((o) => (
              <button key={o.id} onClick={() => onSelect(o.id)} className={`btn !px-3 !py-1.5 !text-xs ${o.id === opp?.id ? "!border-gold !text-gold" : ""}`}>
                {o.name}
              </button>
            ))}
          </div>
        )}
      </Section>

      {opp && <OpponentView key={opp.id} teamName={ws.roster.name} opp={opp} edit={edit} status={status} onDelete={() => { update((w) => void (w.opponents = w.opponents.filter((o) => o.id !== opp.id))); onSelect(null); }} onOpenSeries={() => onOpenSeries(opp.id)} />}
    </div>
  );
}

function OpponentView({ teamName, opp, edit, status, onDelete, onOpenSeries }: { teamName: string; opp: Opponent; edit: (fn: (o: Opponent) => void) => void; status: TeamStatus; onDelete: () => void; onOpenSeries: () => void }) {
  const [report, setReport] = useState<MatchReport | null>(null);
  const { state, loadAll } = usePlayerReports(opp.region, opp.players);
  const loadingAny = Object.values(state).some((s) => s.status === "loading");
  const [pro, setPro] = useState<{ loading: boolean; profile: TeamProfile | null; error: string | null }>({ loading: false, profile: null, error: null });
  const [picker, setPicker] = useState<"ban" | "pick" | null>(null);

  // profil drużyny pro wczytujemy od razu, bo to publiczne dane z cache serwera
  useEffect(() => {
    if (!opp.proTeam) return setPro({ loading: false, profile: null, error: null });
    let alive = true;
    setPro({ loading: true, profile: null, error: null });
    fetchProTeam(opp.proTeam.league, 180, opp.proTeam.name).then(
      (profile) => alive && setPro({ loading: false, profile, error: null }),
      (e: Error) => alive && setPro({ loading: false, profile: null, error: e.message }),
    );
    return () => {
      alive = false;
    };
  }, [opp.proTeam?.league, opp.proTeam?.name]);

  const suggestions = useMemo(() => {
    const players = opp.players
      .map((p) => ({ p, s: state[p.riotId] }))
      .filter((x) => x.s?.status === "done")
      .map(({ p, s }) => ({ name: p.riotId.split("#")[0]!, champions: s!.status === "done" ? s!.report.champions : [] }));
    return suggestBans(players, { limit: 10, exclude: opp.banPlan });
  }, [opp.players, opp.banPlan, state]);

  const addBan = (id: string) => edit((o) => void (!o.banPlan.includes(id) && o.banPlan.length < 10 && o.banPlan.push(id)));
  const addPick = (id: string) => edit((o) => { o.priorityPicks ??= []; if (!o.priorityPicks.includes(id) && o.priorityPicks.length < 15) o.priorityPicks.push(id); });

  // ChampionPicker pracuje na drafcie — podajemy plan jako „bany”, żeby wybrane były wyszarzone
  const pickerDraft = useMemo(() => {
    const d = emptyDraft();
    const list = picker === "pick" ? (opp.priorityPicks ?? []) : opp.banPlan;
    list.slice(0, 5).forEach((id, i) => (d.blueBans[i] = id));
    list.slice(5, 10).forEach((id, i) => (d.redBans[i] = id));
    return d;
  }, [picker, opp.banPlan, opp.priorityPicks]);

  return (
    <>
      <Section
        eyebrow="Rywal"
        title={opp.name || "Bez nazwy"}
        actions={
          <>
            <button
              className="btn"
              onClick={() =>
                setReport(
                  buildReport({
                    team: teamName,
                    opp,
                    players: state,
                    suggestions,
                    pro: pro.profile,
                    leagueLabel: status.leagues.find((l) => l.id === opp.proTeam?.league)?.label ?? "",
                  }),
                )
              }
            >
              <FileText size={15} /> Raport przed meczem
            </button>
            <button className="btn btn-gold" onClick={onOpenSeries}>
              Draft serii z tym rywalem
            </button>
            <button className="btn !p-2" aria-label="Usuń rywala" onClick={() => confirm(`Usunąć rywala „${opp.name}”?`) && onDelete()}>
              <Trash2 size={15} />
            </button>
          </>
        }
      >
        <div className="mb-3 flex flex-wrap gap-2">
          <input
            value={opp.name}
            onChange={(e) => edit((o) => void (o.name = e.target.value.slice(0, 60)))}
            aria-label="Nazwa rywala"
            className="min-w-0 flex-1 rounded-[8px] border border-line bg-ink/60 px-3 py-2 font-label text-lg font-bold outline-none focus:border-gold"
          />
          <select
            aria-label="Serwer rywala"
            value={opp.region}
            onChange={(e) => edit((o) => void (o.region = e.target.value))}
            className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold"
          >
            {status.regions.map((r) => (
              <option key={r.id} value={r.id}>
                {r.label}
              </option>
            ))}
          </select>
        </div>

        <div className="grid gap-4 lg:grid-cols-2">
          <div>
            <div className="eyebrow mb-1.5">Konta zawodników (solo queue)</div>
            <PlayersEditor players={opp.players} onChange={(players) => edit((o) => void (o.players = players))} />
            <div className="mt-2 flex flex-wrap items-center gap-2">
              <button className="btn" disabled={!status.loggedIn || !status.riot || !opp.players.length || loadingAny} onClick={() => loadAll(false)}>
                {loadingAny ? <Loader2 size={15} className="animate-spin" /> : <Download size={15} />} Wczytaj pule
              </button>
            </div>
            {!status.loggedIn && <div className="mt-2"><LoginNotice what="Scouting kont solo queue" /></div>}
          </div>
          <ProTeamPicker status={status} value={opp.proTeam ?? null} onChange={(proTeam) => edit((o) => void (o.proTeam = proTeam))} />
        </div>
      </Section>

      <Section eyebrow="Plan na mecz" title="Bany i priorytety">
        <div className="grid gap-4 lg:grid-cols-2">
          <div>
            <div className="eyebrow mb-1.5">Plan banów ({opp.banPlan.length}/10)</div>
            <ChampList ids={opp.banPlan} onRemove={(id) => edit((o) => void (o.banPlan = o.banPlan.filter((x) => x !== id)))} onAdd={() => setPicker("ban")} addLabel="Dodaj ban" max={10} />
            <div className="eyebrow mb-1.5 mt-4">Nasze priorytetowe picki ({(opp.priorityPicks ?? []).length}/15)</div>
            <ChampList ids={opp.priorityPicks ?? []} onRemove={(id) => edit((o) => void (o.priorityPicks = (o.priorityPicks ?? []).filter((x) => x !== id)))} onAdd={() => setPicker("pick")} addLabel="Dodaj pick" max={15} />
          </div>
          <div>
            <div className="eyebrow mb-1.5">Propozycje banów z solo queue</div>
            {suggestions.length ? (
              <div className="flex flex-col gap-1.5">
                {suggestions.map((s) => (
                  <div key={s.id} className="flex items-center gap-2 rounded-[8px] border border-line px-2 py-1.5">
                    <ChampIcon id={s.id} size={30} />
                    <div className="min-w-0 flex-1 leading-tight">
                      <div className="truncate text-sm font-semibold">{champName(s.id)}</div>
                      <div className="truncate text-xs text-subtle">{s.reasons.map((r) => `${r.player}: ${r.games} gier, ${r.winRate}%`).join(" · ")}</div>
                    </div>
                    <button className="btn !px-2 !py-1 !text-xs" onClick={() => addBan(s.id)} disabled={opp.banPlan.length >= 10}>
                      <Ban size={13} /> Banuj
                    </button>
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-sm text-subtle">Wczytaj pule zawodników rywala, a pokażemy, kogo grają najwięcej i najskuteczniej ostatnio.</p>
            )}
          </div>
        </div>
        <label className="mt-4 block">
          <span className="eyebrow">Notatki</span>
          <textarea
            value={opp.notes}
            onChange={(e) => edit((o) => void (o.notes = e.target.value.slice(0, 4000)))}
            rows={4}
            placeholder="Np. jungler zaczyna zawsze od dołu, support roamuje po 6 poziomie…"
            className="mt-1 w-full rounded-[8px] border border-line bg-ink/60 px-3 py-2 text-sm outline-none focus:border-gold"
          />
        </label>
      </Section>

      {opp.players.length > 0 && (
        <div className="grid gap-3 lg:grid-cols-2">
          {opp.players.map((p) => (
            <PlayerCard key={p.riotId} player={p} state={state[p.riotId]} onRetry={() => loadAll(true)} />
          ))}
        </div>
      )}

      {opp.proTeam && (
        <Section eyebrow={`Mecze zawodowe · ${status.leagues.find((l) => l.id === opp.proTeam!.league)?.label ?? ""} · ostatnie 180 dni`} title={opp.proTeam.name}>
          {pro.loading && <p className="flex items-center gap-2 text-sm text-subtle"><Loader2 size={14} className="animate-spin" /> Wczytuję mecze z Leaguepedii…</p>}
          {pro.error && <Notice tone="bad">{pro.error}</Notice>}
          {pro.profile && <ProTeamView profile={pro.profile} onBan={addBan} />}
          <SourceNote source={pro.profile?.source} />
        </Section>
      )}

      {report && <ReportOverlay report={report} loggedIn={status.loggedIn} onClose={() => setReport(null)} />}

      {picker && (
        <ChampionPicker
          draft={pickerDraft}
          target={{ side: "blue", kind: "ban", index: 0 }}
          title={picker === "ban" ? `Plan banów: ${opp.name}` : "Nasze priorytetowe picki"}
          onClose={() => setPicker(null)}
          onPick={(id) => {
            if (picker === "ban") addBan(id);
            else addPick(id);
            setPicker(null);
          }}
        />
      )}
    </>
  );
}

function ChampList({ ids, onRemove, onAdd, addLabel, max }: { ids: string[]; onRemove: (id: string) => void; onAdd: () => void; addLabel: string; max: number }) {
  return (
    <div className="flex flex-wrap gap-1.5">
      {ids.map((id) => (
        <span key={id} className="flex items-center gap-1 rounded-[8px] border border-line py-0.5 pl-0.5 pr-1 text-xs">
          <ChampIcon id={id} size={26} />
          <span className="max-w-[7rem] truncate">{champName(id)}</span>
          <button className="rounded p-0.5 hover:text-bad" aria-label={`Usuń ${champName(id)}`} onClick={() => onRemove(id)}>
            <X size={12} />
          </button>
        </span>
      ))}
      {ids.length < max && (
        <button className="btn !px-2 !py-1 !text-xs" onClick={onAdd}>
          <Plus size={13} /> {addLabel}
        </button>
      )}
    </div>
  );
}

function ProTeamPicker({ status, value, onChange }: { status: TeamStatus; value: { league: string; name: string } | null; onChange: (v: { league: string; name: string } | null) => void }) {
  const [league, setLeague] = useState(value?.league ?? "rl");
  const [teams, setTeams] = useState<{ name: string; games: number }[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [q, setQ] = useState("");
  useEffect(() => {
    let alive = true;
    setTeams(null);
    setError(null);
    fetchProTeams(league, 180).then(
      (r) => alive && setTeams(r.teams),
      (e: Error) => alive && setError(e.message),
    );
    return () => {
      alive = false;
    };
  }, [league]);
  const list = (teams ?? []).filter((t) => t.name.toLowerCase().includes(q.toLowerCase()));
  return (
    <div>
      <div className="eyebrow mb-1.5">Drużyna z ligi zawodowej (opcjonalnie)</div>
      {value ? (
        <div className="flex items-center gap-2">
          <span className="min-w-0 flex-1 truncate font-label text-base font-bold">
            {value.name} <span className="text-xs text-subtle">· {status.leagues.find((l) => l.id === value.league)?.label}</span>
          </span>
          <button className="btn !py-1.5 !text-xs" onClick={() => onChange(null)}>
            Zmień
          </button>
        </div>
      ) : (
        <>
          <div className="flex flex-wrap gap-2">
            <select aria-label="Liga" value={league} onChange={(e) => setLeague(e.target.value)} className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold">
              {status.leagues.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.label} — {l.region}
                </option>
              ))}
            </select>
            <label className="flex min-w-0 flex-1 items-center gap-2 rounded-[8px] border border-line bg-ink/60 px-2 py-2 focus-within:border-gold">
              <Search size={14} className="text-subtle" aria-hidden />
              <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Szukaj drużyny" aria-label="Szukaj drużyny" className="w-full bg-transparent text-sm outline-none" />
            </label>
          </div>
          <div className="mt-2 flex max-h-44 flex-wrap gap-1.5 overflow-y-auto">
            {error && <p className="text-sm text-bad">{error}</p>}
            {!teams && !error && <p className="flex items-center gap-2 text-sm text-subtle"><Loader2 size={14} className="animate-spin" /> Wczytuję drużyny…</p>}
            {teams && !list.length && <p className="text-sm text-subtle">Brak drużyn z meczami w ostatnich 180 dniach.</p>}
            {list.map((t) => (
              <button key={t.name} className="btn !px-2 !py-1 !text-xs" onClick={() => onChange({ league, name: t.name })}>
                {t.name} <span className="text-subtle">{t.games}</span>
              </button>
            ))}
          </div>
        </>
      )}
    </div>
  );
}

/** Podgląd raportu na pełnym ekranie: druk (także do PDF) i link dla zawodników. */
function ReportOverlay({ report, loggedIn, onClose }: { report: MatchReport; loggedIn: boolean; onClose: () => void }) {
  const [link, setLink] = useState<{ state: "idle" | "saving" | "done" | "error"; url?: string; error?: string }>({ state: "idle" });
  const [copied, setCopied] = useState(false);
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", onKey);
    document.body.classList.add("report-open");
    return () => {
      window.removeEventListener("keydown", onKey);
      document.body.classList.remove("report-open");
    };
  }, [onClose]);
  const share = async () => {
    setLink({ state: "saving" });
    try {
      const { token } = await shareReport(report);
      setLink({ state: "done", url: `${location.origin}/raport/${token}` });
    } catch (e) {
      setLink({ state: "error", error: (e as Error).message });
    }
  };
  const copy = async (url: string) => {
    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      window.prompt?.("Skopiuj link do raportu:", url);
    }
  };
  return (
    <div className="report-print fixed inset-0 z-50 overflow-y-auto bg-ink" role="dialog" aria-modal="true" aria-label="Raport przed meczem">
      <div className="gutter mx-auto max-w-4xl py-4">
        <div className="no-print mb-4 flex flex-wrap items-center gap-2">
          <button className="btn btn-gold" onClick={() => window.print()}>
            <Printer size={15} /> Drukuj / PDF
          </button>
          {loggedIn && link.state !== "done" && (
            <button className="btn" onClick={share} disabled={link.state === "saving"}>
              {link.state === "saving" ? <Loader2 size={15} className="animate-spin" /> : <Link2 size={15} />} Link dla zawodników
            </button>
          )}
          {link.state === "done" && link.url && (
            <button className="btn" onClick={() => copy(link.url!)}>
              {copied ? <Check size={15} /> : <Link2 size={15} />} {copied ? "Skopiowano" : "Kopiuj link"}
            </button>
          )}
          <button className="btn ml-auto !p-2" onClick={onClose} aria-label="Zamknij raport">
            <X size={16} />
          </button>
          {link.state === "done" && <p className="w-full break-all text-xs text-subtle">{link.url} — każdy z tym linkiem zobaczy raport (bez logowania). Raport to kopia z tej chwili; po zmianach w scoutingu utwórz nowy.</p>}
          {link.state === "error" && <p className="w-full text-sm text-bad">{link.error}</p>}
          {!loggedIn && <p className="w-full text-xs text-subtle">Zaloguj się, żeby wysłać raport linkiem.</p>}
        </div>
        <MatchReportView r={report} />
      </div>
    </div>
  );
}
