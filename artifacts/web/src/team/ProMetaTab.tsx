// Zakładka „Meta pro”: obecność, picki, bany i win rate championów w ligach zawodowych (Leaguepedia).
import { useEffect, useMemo, useState } from "react";
import { Loader2 } from "lucide-react";
import { ROLES, ROLE_LABEL, type Role } from "@workspace/draft-core";
import { ChampIcon } from "@/draft/components/ChampIcon";
import { fetchMeta, fetchProTeam, fetchProTeams, type MetaReport, type TeamProfile, type TeamStatus } from "./api";
import { Notice, ProTeamView, Section, SourceNote, champName } from "./ui";

type SortKey = "presence" | "picks" | "bans" | "winRate";
const SORTS: { id: SortKey; label: string }[] = [
  { id: "presence", label: "Obecność" },
  { id: "picks", label: "Picki" },
  { id: "bans", label: "Bany" },
  { id: "winRate", label: "Win rate" },
];

const dateFmt = new Intl.DateTimeFormat("pl-PL", { day: "numeric", month: "short", year: "numeric" });

function readPref<T extends string>(k: string, fallback: T, allowed: readonly T[]): T {
  try {
    const v = localStorage.getItem(k) as T | null;
    return v && allowed.includes(v) ? v : fallback;
  } catch {
    return fallback;
  }
}

export function ProMetaTab({ status, onScoutTeam }: { status: TeamStatus; onScoutTeam: (league: string, team: string) => void }) {
  const leagueIds = status.leagues.map((l) => l.id);
  const [league, setLeague] = useState(() => readPref("nd-team-league", "lec", leagueIds));
  const [days, setDays] = useState(180);
  const [patch, setPatch] = useState("");
  const [role, setRole] = useState<Role | "all">("all");
  const [sort, setSort] = useState<SortKey>("presence");
  const [data, setData] = useState<MetaReport | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [teams, setTeams] = useState<{ name: string; games: number }[]>([]);
  const [team, setTeam] = useState<string | null>(null);
  const [profile, setProfile] = useState<TeamProfile | null>(null);

  useEffect(() => {
    try {
      localStorage.setItem("nd-team-league", league);
    } catch {
      /* trudno */
    }
  }, [league]);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    setError(null);
    fetchMeta(league, days, patch).then(
      (r) => {
        if (!alive) return;
        setData(r);
        setLoading(false);
      },
      (e: Error) => {
        if (!alive) return;
        setError(e.message);
        setLoading(false);
      },
    );
    return () => {
      alive = false;
    };
  }, [league, days, patch]);

  useEffect(() => {
    let alive = true;
    setTeam(null);
    setProfile(null);
    fetchProTeams(league, days).then((r) => alive && setTeams(r.teams), () => alive && setTeams([]));
    return () => {
      alive = false;
    };
  }, [league, days]);

  useEffect(() => {
    if (!team) return setProfile(null);
    let alive = true;
    fetchProTeam(league, days, team).then((p) => alive && setProfile(p), () => alive && setProfile(null));
    return () => {
      alive = false;
    };
  }, [league, days, team]);

  const rows = useMemo(() => {
    if (!data) return [];
    const list = role === "all" ? data.champions : data.champions.filter((c) => (c.roles[role] ?? 0) > 0);
    // win rate z 1–2 gier nic nie mówi — przy sortowaniu po nim wymagamy 5 picków
    const base = sort === "winRate" ? list.filter((c) => c.picks >= 5) : list;
    return [...base].sort((a, b) => b[sort] - a[sort] || b.presence - a.presence).slice(0, 60);
  }, [data, role, sort]);

  const leagueLabel = status.leagues.find((l) => l.id === league)?.label ?? league;

  return (
    <div className="flex flex-col gap-4">
      <Section eyebrow="Ligi zawodowe" title={`Meta ${leagueLabel}`}>
        <div className="flex flex-wrap gap-2">
          <select aria-label="Liga" value={league} onChange={(e) => (setLeague(e.target.value), setPatch(""))} className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold">
            {status.leagues.map((l) => (
              <option key={l.id} value={l.id}>
                {l.label} — {l.region}
              </option>
            ))}
          </select>
          <select aria-label="Okres" value={days} onChange={(e) => (setDays(Number(e.target.value)), setPatch(""))} className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold">
            {status.days.map((d) => (
              <option key={d} value={d}>
                Ostatnie {d} dni
              </option>
            ))}
          </select>
          <select aria-label="Patch" value={patch} onChange={(e) => setPatch(e.target.value)} className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold">
            <option value="">Wszystkie patche</option>
            {(data?.allPatches ?? []).map((p) => (
              <option key={p} value={p}>
                Patch {p}
              </option>
            ))}
          </select>
        </div>

        {loading && !data && (
          <p className="mt-3 flex items-center gap-2 text-sm text-subtle">
            <Loader2 size={14} className="animate-spin" /> Wczytuję mecze z Leaguepedii…
          </p>
        )}
        {error && <div className="mt-3"><Notice tone="bad">{error}</Notice></div>}

        {data && (
          <>
            <p className="mt-3 text-sm text-subtle">
              {data.games ? (
                <>
                  <strong className="num text-text">{data.games}</strong> gier
                  {data.from && data.to ? ` (${dateFmt.format(data.from)} – ${dateFmt.format(data.to)})` : ""}, niebiescy wygrali{" "}
                  <strong className="num text-text">{data.blueWinRate}%</strong>.{data.games < 40 && " Mała próbka — win rate traktuj ostrożnie."}
                </>
              ) : (
                "W tym okresie liga nie rozegrała meczów (przerwa między sezonami). Wybierz dłuższy okres."
              )}
            </p>

            <div className="mt-3 flex flex-wrap items-center gap-1.5">
              {(["all", ...ROLES] as const).map((r) => (
                <button key={r} onClick={() => setRole(r)} className={`btn !px-3 !py-1.5 !text-xs ${role === r ? "!border-gold !text-gold" : ""}`}>
                  {r === "all" ? "Wszystkie role" : ROLE_LABEL[r]}
                </button>
              ))}
              <span className="ml-auto flex items-center gap-1.5">
                <span className="eyebrow">Sortuj</span>
                <select aria-label="Sortowanie" value={sort} onChange={(e) => setSort(e.target.value as SortKey)} className="rounded-[8px] border border-line bg-ink/60 px-2 py-1.5 text-xs outline-none focus:border-gold">
                  {SORTS.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.label}
                    </option>
                  ))}
                </select>
              </span>
            </div>

            {data.games > 0 && (
              <div className="mt-3 overflow-x-auto">
                <table className="w-full min-w-[520px] text-sm">
                  <thead>
                    <tr className="text-left">
                      {["Champion", "Obecność", "Picki", "Bany", "Win rate", "Role"].map((h) => (
                        <th key={h} className="eyebrow pb-2 pr-3 font-bold">
                          {h}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((c) => (
                      <tr key={c.id} className="border-t border-line">
                        <td className="py-1.5 pr-3">
                          <span className="flex items-center gap-2">
                            <ChampIcon id={c.id} size={28} />
                            <span className="font-semibold">{champName(c.id)}</span>
                          </span>
                        </td>
                        <td className="num pr-3">
                          <span className="flex items-center gap-2">
                            <span className="h-1.5 w-14 overflow-hidden rounded-full bg-panel-2" aria-hidden>
                              <span className="block h-full bg-gold" style={{ width: `${c.presence}%` }} />
                            </span>
                            {c.presence}%
                          </span>
                        </td>
                        <td className="num pr-3">{c.picks}</td>
                        <td className="num pr-3">{c.bans}</td>
                        <td className="num pr-3" style={{ color: c.picks >= 5 ? (c.winRate >= 55 ? "var(--good)" : c.winRate < 45 ? "var(--bad)" : undefined) : "var(--muted)" }} title={c.picks < 5 ? "Mniej niż 5 gier — niewiarygodne" : undefined}>
                          {c.picks ? `${c.winRate}%` : "—"}
                        </td>
                        <td className="pr-3 text-xs text-subtle">
                          {Object.entries(c.roles)
                            .sort((a, b) => b[1] - a[1])
                            .map(([r, n]) => `${ROLE_LABEL[r as Role]} ${n}`)
                            .join(", ") || "—"}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {sort === "winRate" && <p className="mt-2 text-xs text-subtle">Przy sortowaniu po win rate pokazujemy championów z co najmniej 5 pickami.</p>}
              </div>
            )}
            <SourceNote source={data.source} />
          </>
        )}
      </Section>

      {teams.length > 0 && (
        <Section eyebrow={`Drużyny ${leagueLabel}`} title="Profil drużyny">
          <div className="flex flex-wrap gap-1.5">
            {teams.map((t) => (
              <button key={t.name} onClick={() => setTeam(t.name === team ? null : t.name)} className={`btn !px-2 !py-1 !text-xs ${t.name === team ? "!border-gold !text-gold" : ""}`}>
                {t.name} <span className="text-subtle">{t.games}</span>
              </button>
            ))}
          </div>
          {profile && (
            <div className="mt-4">
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-label text-xl font-bold">{profile.team}</h3>
                <button className="btn btn-gold !py-1.5 !text-xs" onClick={() => onScoutTeam(league, profile.team)}>
                  Dodaj jako rywala
                </button>
              </div>
              <ProTeamView profile={profile} />
            </div>
          )}
        </Section>
      )}
    </div>
  );
}
