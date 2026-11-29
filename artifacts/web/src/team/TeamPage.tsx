// Strefa trenera: skład, scouting rywali, draft serii z fearless i meta lig zawodowych.
import { useEffect, useState } from "react";
import { BarChart3, Check, CloudOff, Loader2, Shield, Swords, Users } from "lucide-react";
import { useAuth } from "@/hooks/useAuth";
import { useTeamStatus, useWorkspace, uid } from "./api";
import { RosterTab } from "./RosterTab";
import { ScoutingTab } from "./ScoutingTab";
import { SeriesTab } from "./SeriesTab";
import { ProMetaTab } from "./ProMetaTab";
import { Notice } from "./ui";

type Tab = "sklad" | "scouting" | "seria" | "meta";
const TABS: { id: Tab; label: string; Icon: typeof Users }[] = [
  { id: "sklad", label: "Skład", Icon: Users },
  { id: "scouting", label: "Scouting", Icon: Shield },
  { id: "seria", label: "Draft serii", Icon: Swords },
  { id: "meta", label: "Meta pro", Icon: BarChart3 },
];

const tabFromHash = (): Tab => {
  const h = location.hash.replace("#", "") as Tab;
  return TABS.some((t) => t.id === h) ? h : "sklad";
};

export default function TeamPage() {
  const { user, loading: authLoading } = useAuth();
  const { status, error } = useTeamStatus();
  const loggedIn = authLoading ? null : !!user;
  const { ws, update, ready, save, saveError } = useWorkspace(loggedIn);
  const [tab, setTab] = useState<Tab>(tabFromHash);
  const [opponentId, setOpponentId] = useState<string | null>(null);

  useEffect(() => {
    if (location.hash !== `#${tab}`) history.replaceState(null, "", `#${tab}`);
  }, [tab]);
  useEffect(() => {
    const onHash = () => setTab(tabFromHash());
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, []);

  useEffect(() => {
    document.title = "Strefa trenera LoL: skład, scouting, draft | Nexus Draft";
  }, []);

  const st = status ? { ...status, loggedIn: !!user } : null;

  return (
    <div className="nd gutter mx-auto flex min-h-full max-w-6xl flex-col gap-4 pb-10 pt-4 sm:gap-5 sm:pt-6">
      <header className="flex flex-wrap items-end justify-between gap-x-6 gap-y-3">
        <div>
          <div className="eyebrow !text-gold">Dla trenerów i analityków drużyn</div>
          <h1 className="font-display text-[2.6rem] font-extrabold uppercase leading-[0.9] tracking-wide sm:text-6xl">
            Strefa <span className="text-gold">trenera</span>
          </h1>
          <p className="mt-2 max-w-[62ch] text-sm text-subtle">
            Forma i pule championów twoich zawodników, scouting rywala z solo queue i z meczów ligowych, draft całej serii z zasadą fearless oraz meta lig zawodowych.
          </p>
        </div>
        <SaveBadge loggedIn={!!user} save={save} ready={ready} />
      </header>

      <nav className="flex gap-1.5 overflow-x-auto pb-1" aria-label="Sekcje strefy trenera">
        {TABS.map(({ id, label, Icon }) => (
          <button key={id} onClick={() => setTab(id)} aria-current={tab === id ? "page" : undefined} className={`btn shrink-0 ${tab === id ? "!border-gold !bg-gold-soft !text-gold" : ""}`}>
            <Icon size={15} /> {label}
          </button>
        ))}
      </nav>

      {saveError && <Notice tone="warn">{saveError}</Notice>}
      {error && <Notice tone="bad">Nie udało się połączyć z serwerem: {error}</Notice>}
      {!st || !ready ? (
        <p className="flex items-center gap-2 text-sm text-subtle">
          <Loader2 size={15} className="animate-spin" /> Wczytuję…
        </p>
      ) : (
        <>
          {tab === "sklad" && <RosterTab ws={ws} update={update} status={st} />}
          {tab === "scouting" && (
            <ScoutingTab
              ws={ws}
              update={update}
              status={st}
              selectedId={opponentId}
              onSelect={setOpponentId}
              onOpenSeries={(id) => {
                update((w) => {
                  if (!w.series) w.series = { opponentId: id, format: 3, fearless: "hard", games: [{ ourSide: "blue", draft: { blue: [null, null, null, null, null], red: [null, null, null, null, null], blueBans: [null, null, null, null, null], redBans: [null, null, null, null, null] }, result: null }] };
                  else w.series.opponentId = id;
                });
                setTab("seria");
              }}
            />
          )}
          {tab === "seria" && <SeriesTab ws={ws} update={update} />}
          {tab === "meta" && (
            <ProMetaTab
              status={st}
              onScoutTeam={(league, name) => {
                const existing = ws.opponents.find((o) => o.proTeam?.name === name && o.proTeam.league === league);
                const id = existing?.id ?? uid();
                if (!existing) update((w) => void w.opponents.push({ id, name, region: w.roster.region, players: [], proTeam: { league, name }, banPlan: [], priorityPicks: [], notes: "" }));
                setOpponentId(id);
                setTab("scouting");
              }}
            />
          )}
        </>
      )}
    </div>
  );
}

function SaveBadge({ loggedIn, save, ready }: { loggedIn: boolean; save: string; ready: boolean }) {
  if (!ready) return null;
  if (!loggedIn)
    return (
      <span className="flex items-center gap-1.5 text-xs text-subtle" title="Bez logowania dane zostają tylko w tej przeglądarce">
        <CloudOff size={14} /> Zapis tylko w tej przeglądarce
      </span>
    );
  return (
    <span className="flex items-center gap-1.5 text-xs text-subtle">
      {save === "saving" ? <Loader2 size={14} className="animate-spin" /> : <Check size={14} className={save === "error" ? "text-bad" : "text-good"} />}
      {save === "saving" ? "Zapisuję…" : save === "error" ? "Błąd zapisu" : "Zapisane na koncie"}
    </span>
  );
}
