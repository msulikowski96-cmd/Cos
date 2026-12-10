// Kalkulator buildu: czary, runy i przedmioty pod konkretny skład wroga. Składy wybiera się jak w analizatorze draftu;
// profil drużyny wroga liczymy od razu (bez AI), a build od AI serwer sprawdza z danymi bieżącego patcha.
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link } from "wouter";
import { AlertTriangle, Check, Clipboard, Eraser, Loader2, Shield, Sparkles, Swords, Target, Trophy, Zap } from "lucide-react";
import { OPTIMIZER, renderMarkup } from "@workspace/content";
import { CHAMP_BY_ID, ROLES, ROLE_LABEL, analyzeDraft, decodeDraft, emptyDraft, enemyProfile, type Draft, type Role } from "@workspace/draft-core";
import { DraftBoard, type SlotRef } from "@/draft/components/DraftBoard";
import { ChampionPicker } from "@/draft/components/ChampionPicker";
import { ChampIcon } from "@/draft/components/ChampIcon";
import { DamageBar } from "@/draft/components/Charts";
import { useAuth } from "@/hooks/useAuth";
import { usePageTitle } from "@/lib/usePageTitle";

interface ItemOut {
  id: string;
  name: string;
  en: string;
  icon: string;
  gold: number;
  reason: string;
}
interface RuneOut {
  name: string;
  en: string;
  icon: string;
}
interface Result {
  myChampion: string;
  lane: string;
  laneOpponent: string | null;
  patch: string;
  summary: string;
  summoners: { reason: string };
  runes: { reason: string };
  matchup_tips: string[];
  spike_timing: string;
  win_condition: string;
  details: {
    patch: string;
    boots: ItemOut | null;
    core: ItemOut[];
    situational: ItemOut[];
    runes: {
      primary: { name: string; icon: string; keystone: RuneOut | null; runes: RuneOut[] } | null;
      secondary: { name: string; icon: string; runes: RuneOut[] } | null;
      shards: string[];
    };
    summoners: RuneOut[];
    dropped: string[];
  };
  warnings: string[];
}

/** Adres z analizatora draftu: #d-…(20 slotów)&rola=M&strona=red */
function readHash(): { draft: Draft; role: Role } | null {
  const [d, ...params] = location.hash.replace(/^#/, "").split("&");
  const draft = d ? decodeDraft(d) : null;
  if (!draft) return null;
  const q = new URLSearchParams(params.join("&"));
  const role = (ROLES as string[]).includes(q.get("rola") ?? "") ? (q.get("rola") as Role) : "M";
  // „moja drużyna” to zawsze lewa (niebieska) kolumna
  if (q.get("strona") === "red") [draft.blue, draft.red, draft.blueBans, draft.redBans] = [draft.red, draft.blue, draft.redBans, draft.blueBans];
  return { draft, role };
}

const gold = (n: number) => n.toLocaleString("pl-PL");

export default function OptimizerPage() {
  usePageTitle(`${OPTIMIZER.title} LoL`);
  const info = useMemo(() => renderMarkup(OPTIMIZER.body).html, []);
  const { user, usage, refresh } = useAuth();
  const initial = useMemo(readHash, []);
  const [draft, setDraft] = useState<Draft>(initial?.draft ?? emptyDraft());
  const [role, setRole] = useState<Role>(initial?.role ?? "M");
  const [picking, setPicking] = useState<SlotRef | null>(null);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<Result | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);
  const resultRef = useRef<HTMLDivElement>(null);

  const roleIdx = ROLES.indexOf(role);
  const me = draft.blue[roleIdx] ?? null;
  const analysis = useMemo(() => analyzeDraft(draft), [draft]);
  const profile = useMemo(() => enemyProfile(draft.red), [draft.red]);
  const enemyCount = draft.red.filter(Boolean).length;
  // admin nie ma dziennego limitu (serwer go pomija)
  const left = usage && !user?.isAdmin ? usage.optimizer.limit - usage.optimizer.used : null;
  const canGenerate = !!user && !!me && enemyCount > 0 && !loading && left !== 0;

  const setSlot = (ref: SlotRef, id: string | null) => {
    setDraft((prev) => {
      const next = structuredClone(prev);
      const arr = ref.kind === "pick" ? next[ref.side] : ref.side === "blue" ? next.blueBans : next.redBans;
      arr[ref.index] = id;
      return next;
    });
    setResult(null);
  };
  const closePicker = useCallback(() => setPicking(null), []);

  async function generate() {
    if (!canGenerate || !me) return;
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      const res = await fetch("/api/coach/optimizer", {
        method: "POST",
        credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ champion: me, role, allyIds: draft.blue.filter((c, i) => c && i !== roleIdx), enemyIds: draft.red }),
      });
      const body = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(body?.message ?? `Błąd serwera (${res.status}).`);
      setResult(body as Result);
      setTimeout(() => resultRef.current?.scrollIntoView({ behavior: "smooth", block: "start" }), 100);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
      refresh().catch(() => {});
    }
  }

  const copyBuild = async () => {
    if (!result) return;
    const d = result.details;
    const text = [
      `${CHAMP_BY_ID[me ?? ""]?.name ?? result.myChampion} (${ROLE_LABEL[role]}) — patch ${d.patch}`,
      `Czary: ${d.summoners.map((s) => s.name).join(" + ")}`,
      `Runy: ${d.runes.primary?.keystone?.name ?? "?"} (${d.runes.primary?.name}) — ${d.runes.primary?.runes.map((r) => r.name).join(", ")}; ${d.runes.secondary?.name}: ${d.runes.secondary?.runes.map((r) => r.name).join(", ")}`,
      `Build: ${[d.boots?.name, ...d.core.map((i) => i.name)].filter(Boolean).join(" → ")}`,
      d.situational.length ? `Sytuacyjnie: ${d.situational.map((i) => i.name).join(", ")}` : "",
    ]
      .filter(Boolean)
      .join("\n");
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      window.prompt?.("Skopiuj build:", text);
    }
  };

  useEffect(() => {
    if (initial) history.replaceState(null, "", location.pathname);
  }, [initial]);

  return (
    <div className="nd gutter mx-auto flex min-h-full max-w-6xl flex-col gap-4 pb-10 pt-4 sm:gap-5 sm:pt-6">
      <header>
        <div className="eyebrow !text-gold">Czary, runy i przedmioty pod skład wroga</div>
        <h1 className="font-display text-[2.6rem] font-extrabold uppercase leading-[0.9] tracking-wide sm:text-6xl">
          Optymalizator <span className="text-gold">buildu i run</span>
        </h1>
        <p className="mt-2 max-w-[62ch] text-sm text-subtle">{OPTIMIZER.lead}</p>
      </header>

      <section className="section">
        <div className="flex flex-wrap items-center gap-2">
          <span className="eyebrow">Twoja rola</span>
          {ROLES.map((r) => (
            <button key={r} onClick={() => (setRole(r), setResult(null))} aria-pressed={role === r} className={`btn !px-3 !py-1.5 !text-xs ${role === r ? "!border-gold !bg-gold-soft !text-gold" : ""}`}>
              {ROLE_LABEL[r]}
            </button>
          ))}
          <button className="btn ml-auto !px-3 !py-1.5 !text-xs" onClick={() => (setDraft(emptyDraft()), setResult(null), setError(null))}>
            <Eraser size={14} /> Wyczyść
          </button>
        </div>
        <p className="mt-2 text-xs text-subtle">
          Kliknij slot <strong className="text-text">{ROLE_LABEL[role]}</strong> po lewej, żeby wybrać swojego championa, i dodaj wrogów po prawej (im więcej, tym trafniejszy build). Sojusznicy są opcjonalni. Skład możesz też przenieść z{" "}
          <Link href="/draft" className="text-gold underline">
            analizatora draftu
          </Link>
          .
        </p>
      </section>

      <DraftBoard draft={draft} blue={analysis.blue} red={analysis.red} mySide="blue" myChampion={me} onOpen={setPicking} onClear={(ref) => setSlot(ref, null)} />

      {enemyCount > 0 && (
        <section className="section">
          <div className="eyebrow">Bez AI, z ocen championów</div>
          <h2 className="mb-3 mt-0.5 text-xl font-bold uppercase tracking-wide">Czego potrzebujesz przeciw tej drużynie</h2>
          <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)]">
            <div className="flex flex-col gap-2">
              <DamageBar team={analysis.red} color="var(--red)" label="Obrażenia wroga" />
              <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-subtle">
                <span>
                  Kontrola tłumu: <strong className="num text-text">{profile.cc}</strong>/15
                </span>
                <span>
                  Poke: <strong className="num text-text">{profile.poke}</strong>/15
                </span>
              </div>
            </div>
            <div className="flex flex-col gap-2">
              {profile.needs.length ? (
                profile.needs.map((n) => (
                  <div key={n.id} className="rounded-[10px] border border-line px-3 py-2">
                    <div className="font-label text-sm font-bold uppercase tracking-wide text-gold">{n.title}</div>
                    <p className="text-sm text-subtle">{n.text}</p>
                  </div>
                ))
              ) : (
                <p className="text-sm text-subtle">Dodaj co najmniej dwóch wrogów, żeby zobaczyć, czego potrzebujesz.</p>
              )}
            </div>
          </div>
        </section>
      )}

      <div className="flex flex-col items-center gap-2">
        <button onClick={generate} disabled={!canGenerate} className="btn btn-gold !px-8 !py-3 !text-base">
          {loading ? <Loader2 size={18} className="animate-spin" /> : <Sparkles size={18} />}
          {loading ? "Układam build… (ok. 20–40 s)" : "Ułóż build z AI"}
        </button>
        {!user ? (
          <p className="text-sm text-subtle">
            Build z AI wymaga konta (limit dzienny).{" "}
            <Link href="/auth" className="font-bold text-gold underline">
              Zaloguj się
            </Link>
            . Analiza wroga powyżej działa bez logowania.
          </p>
        ) : !me ? (
          <p className="text-sm text-subtle">Wybierz swojego championa w slocie {ROLE_LABEL[role]}.</p>
        ) : !enemyCount ? (
          <p className="text-sm text-subtle">Dodaj co najmniej jednego wroga.</p>
        ) : left === 0 ? (
          <p className="text-sm text-warn">Wykorzystałeś dzisiejszy limit buildów z AI. Limit odnawia się o północy UTC.</p>
        ) : left !== null ? (
          <p className="text-xs text-subtle">Pozostało dziś: {left} z {usage!.optimizer.limit}. Nieudana próba się nie liczy.</p>
        ) : null}
      </div>

      {error && (
        <div className="flex items-start gap-2 rounded-[10px] border px-3 py-2 text-sm" style={{ borderColor: "color-mix(in srgb, var(--bad) 45%, transparent)" }}>
          <AlertTriangle size={16} className="mt-0.5 shrink-0 text-bad" /> {error}
        </div>
      )}

      <div ref={resultRef}>{result && <BuildResult r={result} me={me} onCopy={copyBuild} copied={copied} />}</div>

      <section className="prose-custom mx-auto mt-6 w-full max-w-3xl border-t border-line pt-8" aria-label="O optymalizatorze" dangerouslySetInnerHTML={{ __html: info }} />

      {picking && (
        <ChampionPicker
          draft={draft}
          target={picking}
          title={picking.kind === "pick" && picking.side === "blue" && picking.index === roleIdx ? `Twój champion · ${ROLE_LABEL[role]}` : undefined}
          onClose={closePicker}
          onPick={(id) => {
            setSlot(picking, id);
            setPicking(null);
          }}
        />
      )}
    </div>
  );
}

function Card({ icon, title, children, className = "" }: { icon: React.ReactNode; title: string; children: React.ReactNode; className?: string }) {
  return (
    <section className={`section ${className}`}>
      <h3 className="mb-3 flex items-center gap-2 text-lg font-bold uppercase tracking-wide">
        <span className="text-gold">{icon}</span> {title}
      </h3>
      {children}
    </section>
  );
}

function Icon({ src, alt, size = 40, round }: { src: string; alt: string; size?: number; round?: boolean }) {
  return <img src={src} alt={alt} width={size} height={size} loading="lazy" className={`shrink-0 border border-line ${round ? "rounded-full" : "rounded-[8px]"}`} style={{ width: size, height: size }} onError={(e) => (e.currentTarget.style.visibility = "hidden")} />;
}

function ItemRow({ item, n }: { item: ItemOut; n?: number }) {
  return (
    <div className="flex items-start gap-2.5 rounded-[10px] border border-line p-2">
      <div className="relative">
        <Icon src={item.icon} alt={item.name} size={44} />
        {n !== undefined && <span className="absolute -left-1.5 -top-1.5 grid h-5 w-5 place-items-center rounded-full bg-gold font-label text-xs font-bold text-ink">{n}</span>}
      </div>
      <div className="min-w-0 leading-snug">
        <div className="font-semibold">
          {item.name} <span className="num text-xs text-subtle">{gold(item.gold)} złota</span>
        </div>
        {item.name !== item.en && <div className="text-[0.7rem] text-subtle">{item.en}</div>}
        {item.reason && <p className="mt-0.5 text-xs text-subtle">{item.reason}</p>}
      </div>
    </div>
  );
}

function BuildResult({ r, me, onCopy, copied }: { r: Result; me: string | null; onCopy: () => void; copied: boolean }) {
  const d = r.details;
  return (
    <div className="rise flex flex-col gap-4">
      <section className="section">
        <div className="flex flex-wrap items-start gap-3">
          {me && <ChampIcon id={me} size={64} />}
          <div className="min-w-0 flex-1">
            <div className="eyebrow">
              Patch {d.patch}
              {r.laneOpponent ? ` · na linii przeciw ${r.laneOpponent}` : ""}
            </div>
            <h2 className="text-2xl font-bold uppercase tracking-wide">{CHAMP_BY_ID[me ?? ""]?.name ?? r.myChampion}</h2>
            <p className="mt-1 text-sm text-subtle">{r.summary}</p>
          </div>
          <button className="btn !py-1.5 !text-xs" onClick={onCopy}>
            {copied ? <Check size={14} /> : <Clipboard size={14} />} {copied ? "Skopiowano" : "Kopiuj build"}
          </button>
        </div>
        <div className="mt-3 grid gap-2 sm:grid-cols-2">
          <div className="rounded-[10px] border border-line px-3 py-2 text-sm">
            <div className="eyebrow mb-0.5 flex items-center gap-1.5 !text-gold">
              <Zap size={13} /> Kiedy jesteś najsilniejszy
            </div>
            {r.spike_timing}
          </div>
          <div className="rounded-[10px] border border-line px-3 py-2 text-sm">
            <div className="eyebrow mb-0.5 flex items-center gap-1.5 !text-good">
              <Trophy size={13} /> Jak wygrać
            </div>
            {r.win_condition}
          </div>
        </div>
      </section>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card icon={<Zap size={18} />} title="Czary przywoływacza">
          <div className="flex gap-4">
            {d.summoners.map((s) => (
              <div key={s.en} className="flex flex-col items-center gap-1 text-xs font-semibold">
                <Icon src={s.icon} alt={s.name} size={48} />
                {s.name}
              </div>
            ))}
          </div>
          {r.summoners?.reason && <p className="mt-3 text-sm text-subtle">{r.summoners.reason}</p>}
        </Card>

        <Card icon={<Shield size={18} />} title="Runy">
          {d.runes.primary && (
            <div className="mb-3">
              <div className="eyebrow mb-1.5 flex items-center gap-1.5">
                <Icon src={d.runes.primary.icon} alt="" size={18} round /> {d.runes.primary.name}
              </div>
              <div className="flex flex-wrap items-center gap-2">
                {d.runes.primary.keystone && (
                  <span className="flex items-center gap-1.5 rounded-[8px] border border-gold/60 bg-gold-soft py-0.5 pl-0.5 pr-2 text-sm font-bold">
                    <Icon src={d.runes.primary.keystone.icon} alt="" size={34} round /> {d.runes.primary.keystone.name}
                  </span>
                )}
                {d.runes.primary.runes.map((x) => (
                  <span key={x.en} className="flex items-center gap-1.5 rounded-[8px] border border-line py-0.5 pl-0.5 pr-2 text-xs">
                    <Icon src={x.icon} alt="" size={24} round /> {x.name}
                  </span>
                ))}
              </div>
            </div>
          )}
          {d.runes.secondary && (
            <div className="mb-3">
              <div className="eyebrow mb-1.5 flex items-center gap-1.5">
                <Icon src={d.runes.secondary.icon} alt="" size={18} round /> {d.runes.secondary.name}
              </div>
              <div className="flex flex-wrap gap-2">
                {d.runes.secondary.runes.map((x) => (
                  <span key={x.en} className="flex items-center gap-1.5 rounded-[8px] border border-line py-0.5 pl-0.5 pr-2 text-xs">
                    <Icon src={x.icon} alt="" size={24} round /> {x.name}
                  </span>
                ))}
              </div>
            </div>
          )}
          {d.runes.shards.length > 0 && <p className="text-xs text-subtle">Fragmenty: {d.runes.shards.join(" · ")}</p>}
          {r.runes?.reason && <p className="mt-2 text-sm text-subtle">{r.runes.reason}</p>}
        </Card>
      </div>

      <Card icon={<Swords size={18} />} title="Build w kolejności kupowania">
        <div className="grid gap-2 sm:grid-cols-2">
          {d.boots && <ItemRow item={d.boots} />}
          {d.core.map((it, i) => (
            <ItemRow key={it.id} item={it} n={i + 1} />
          ))}
        </div>
        {d.situational.length > 0 && (
          <>
            <div className="eyebrow mb-1.5 mt-4">Sytuacyjnie — zamień, gdy gra tego wymaga</div>
            <div className="grid gap-2 sm:grid-cols-2">
              {d.situational.map((it) => (
                <ItemRow key={it.id} item={it} />
              ))}
            </div>
          </>
        )}
        {d.dropped.length > 0 && (
          <p className="mt-3 text-xs text-subtle">
            Odrzuciliśmy propozycje AI, których nie ma w patchu {d.patch}: {d.dropped.join(", ")}.
          </p>
        )}
      </Card>

      {r.matchup_tips?.length > 0 && (
        <Card icon={<Target size={18} />} title="Wskazówki na ten mecz">
          <ul className="flex flex-col gap-2">
            {r.matchup_tips.map((t, i) => (
              <li key={i} className="flex gap-2 text-sm">
                <span className="font-bold text-gold">→</span> {t}
              </li>
            ))}
          </ul>
        </Card>
      )}
      <p className="text-center text-xs text-subtle">Przedmioty, runy i czary sprawdzamy z oficjalnymi danymi gry (Data Dragon) dla patcha {d.patch}. Uzasadnienia pisze model AI — traktuj je jako podpowiedź.</p>
    </div>
  );
}
