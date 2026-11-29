// Tier lista solo queue na bieżący patch z naszych własnych meczów (EUW, EUNE).
import { useEffect, useMemo, useState } from "react";
import { Link } from "wouter";
import { Info, Loader2 } from "lucide-react";
import { CHAMP_BY_ID, ROLES, ROLE_LABEL, type Role } from "@workspace/draft-core";
import { ChampIcon } from "@/draft/components/ChampIcon";

type Tier = "S" | "A" | "B" | "C" | "D";
type Scope = "all" | "high" | "low";

interface TierRow {
  id: string;
  role: Role;
  games: number;
  winRate: number;
  ciLow: number;
  ciHigh: number;
  pickRate: number;
  banRate: number;
  adjusted: number;
  tier: Tier;
}

interface TierResponse {
  patch: string | null;
  patches: { patch: string; matches: number }[];
  scope: Scope;
  scopes: { id: Scope; label: string }[];
  enough: boolean;
  minMatches: number;
  list: { patch: string; matches: number; minGames: number; rows: TierRow[] } | null;
  collecting: boolean;
}

const TIER_COLOR: Record<Tier, string> = { S: "#ff8a4c", A: "var(--gold)", B: "var(--good)", C: "var(--blue)", D: "var(--muted)" };
const fmt = (x: number) => x.toFixed(1).replace(".", ",");

export default function TierListPage() {
  const [scope, setScope] = useState<Scope>("all");
  const [patch, setPatch] = useState<string>("");
  const [role, setRole] = useState<Role>("T");
  const [data, setData] = useState<TierResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    fetch(`/api/tier?scope=${scope}${patch ? `&patch=${patch}` : ""}`)
      .then(async (r) => {
        const body = await r.json().catch(() => ({}));
        if (!r.ok) throw new Error(body.error ?? `Błąd serwera (${r.status}).`);
        return body as TierResponse;
      })
      .then(
        (d) => {
          if (!alive) return;
          setData(d);
          setError(null);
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
  }, [scope, patch]);

  useEffect(() => {
    document.title = data?.patch ? `Tier lista LoL patch ${data.patch} | Nexus Draft` : "Tier lista LoL | Nexus Draft";
  }, [data?.patch]);

  const rows = useMemo(() => (data?.list?.rows ?? []).filter((r) => r.role === role), [data, role]);
  const byTier = useMemo(() => {
    const m = new Map<Tier, TierRow[]>();
    for (const r of rows) m.set(r.tier, [...(m.get(r.tier) ?? []), r]);
    return m;
  }, [rows]);

  return (
    <div className="nd gutter mx-auto flex min-h-full max-w-6xl flex-col gap-4 pb-10 pt-4 sm:gap-5 sm:pt-6">
      <header>
        <div className="eyebrow !text-gold">Solo queue · EUW i EUNE · własne dane</div>
        <h1 className="font-display text-[2.6rem] font-extrabold uppercase leading-[0.9] tracking-wide sm:text-6xl">
          Tier lista{data?.patch ? <span className="text-gold"> {data.patch}</span> : null}
        </h1>
        <p className="mt-2 max-w-[66ch] text-sm text-subtle">
          Najsilniejsi championowie na każdej roli w bieżącym patchu, policzeni z meczów rankingowych, które sami zbieramy — po równo z każdej rangi.
          {data?.list ? ` Teraz w próbce: ${data.list.matches.toLocaleString("pl-PL")} meczów.` : ""}
        </p>
      </header>

      <div className="flex flex-wrap items-center gap-2">
        {(data?.scopes ?? [{ id: "all", label: "Wszystkie rangi" }]).map((s) => (
          <button key={s.id} onClick={() => setScope(s.id)} className={`btn !px-3 !py-1.5 !text-xs ${scope === s.id ? "!border-gold !text-gold" : ""}`}>
            {s.label}
          </button>
        ))}
        {data && data.patches.length > 1 && (
          <select aria-label="Patch" value={patch} onChange={(e) => setPatch(e.target.value)} className="ml-auto rounded-[8px] border border-line bg-ink/60 px-2 py-1.5 text-xs outline-none focus:border-gold">
            <option value="">Bieżący patch</option>
            {data.patches.map((p) => (
              <option key={p.patch} value={p.patch}>
                Patch {p.patch} ({p.matches.toLocaleString("pl-PL")} meczów)
              </option>
            ))}
          </select>
        )}
      </div>

      <nav className="flex gap-1.5 overflow-x-auto pb-1" aria-label="Rola">
        {ROLES.map((r) => (
          <button key={r} onClick={() => setRole(r)} aria-current={role === r ? "true" : undefined} className={`btn shrink-0 ${role === r ? "!border-gold !bg-gold-soft !text-gold" : ""}`}>
            {ROLE_LABEL[r]}
          </button>
        ))}
      </nav>

      {loading && !data && (
        <p className="flex items-center gap-2 text-sm text-subtle">
          <Loader2 size={15} className="animate-spin" /> Wczytuję…
        </p>
      )}
      {error && <p className="text-sm text-bad">{error}</p>}

      {data && !data.enough && (
        <section className="section">
          <h2 className="text-xl font-bold uppercase tracking-wide">Zbieramy dane z tego patcha</h2>
          <p className="mt-2 text-sm text-subtle">
            {data.list ? `Mamy ${data.list.matches} meczów z patcha ${data.list.patch}` : "Nie mamy jeszcze meczów"}, a listę pokazujemy od {data.minMatches}. Serwer pobiera nowe mecze przez cały czas{data.collecting ? "" : " (zbieranie jest teraz wyłączone)"} — zajrzyj za kilka godzin.
          </p>
        </section>
      )}

      {data?.enough && (
        <section className="section">
          <div className="flex flex-col gap-4">
            {(["S", "A", "B", "C", "D"] as Tier[]).map((t) => {
              const list = byTier.get(t) ?? [];
              if (!list.length) return null;
              return (
                <div key={t} className="flex flex-col gap-2 sm:flex-row sm:items-start">
                  <div className="grid h-12 w-12 shrink-0 place-items-center rounded-[10px] font-display text-3xl font-extrabold text-ink" style={{ background: TIER_COLOR[t] }} aria-label={`Tier ${t}`}>
                    {t}
                  </div>
                  <div className="grid flex-1 grid-cols-1 gap-1.5 sm:grid-cols-2 lg:grid-cols-3">
                    {list.map((r) => (
                      <div key={r.id} className="flex items-center gap-2 rounded-[10px] border border-line px-2 py-1.5">
                        <ChampIcon id={r.id} size={36} />
                        <div className="min-w-0 flex-1 leading-tight">
                          <div className="truncate font-semibold">{CHAMP_BY_ID[r.id]?.name ?? r.id}</div>
                          <div className="num text-[0.72rem] text-subtle" title={`95% przedział ufności: ${fmt(r.ciLow)}–${fmt(r.ciHigh)}%`}>
                            <span style={{ color: r.winRate >= 51 ? "var(--good)" : r.winRate < 49 ? "var(--bad)" : undefined }}>{fmt(r.winRate)}% WR</span> · pick {fmt(r.pickRate)}% · ban {fmt(r.banRate)}%
                          </div>
                        </div>
                        <span className="num text-[0.7rem] text-subtle">{r.games}</span>
                      </div>
                    ))}
                  </div>
                </div>
              );
            })}
            {!rows.length && <p className="text-sm text-subtle">Na tej roli żaden champion nie ma jeszcze {data.list?.minGames} gier.</p>}
          </div>
        </section>
      )}

      <section className="section text-sm text-subtle">
        <h2 className="mb-2 flex items-center gap-2 text-lg font-bold uppercase tracking-wide text-text">
          <Info size={16} /> Jak to liczymy
        </h2>
        <p>
          Serwer na bieżąco pobiera mecze rankingowe Solo/Duo z EUW i EUNE z oficjalnego API Riot Games, po równo z każdej rangi od Iron do Master+. Tier wynika z win rate wygładzonego w stronę 50%
          (dokładamy 150 wirtualnych gier z wynikiem 50%), więc rzadko grany champion nie trafi do S przez przypadek. Progi: S od 52,5%, A od 51%, B od 49,5%, C od 48%. Championów z mniej niż{" "}
          {data?.list?.minGames ?? 40} grami na roli nie pokazujemy. Po najechaniu na win rate widać 95-procentowy przedział ufności. Liczba po prawej to liczba gier.
        </p>
        <p className="mt-2">
          Tier lista mówi, kto wygrywa częściej w tym patchu, a nie kim musisz grać — champion, którego znasz, zwykle da ci więcej. Do drużyny przyda się też{" "}
          <Link href="/trener" className="text-gold underline">
            Strefa trenera
          </Link>{" "}
          z metą lig zawodowych.
        </p>
      </section>
    </div>
  );
}
