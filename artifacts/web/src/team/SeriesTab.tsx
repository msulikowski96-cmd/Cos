// Zakładka „Draft serii”: Bo1/Bo3/Bo5 z fearless draft, plan banów rywala pod ręką i analiza każdej gry.
import { useCallback, useMemo, useState } from "react";
import { ArrowLeftRight, Ban, Eraser, Plus, RotateCcw, Trophy } from "lucide-react";
import {
  analyzeDraft,
  emptyDraft,
  encodeDraft,
  fearlessBlocked,
  fearlessConflicts,
  nextOurSide,
  seriesOver,
  seriesScore,
  type Draft,
  type FearlessMode,
  type SeriesGame,
} from "@workspace/draft-core";
import { DraftBoard, type SlotRef } from "@/draft/components/DraftBoard";
import { ChampionPicker } from "@/draft/components/ChampionPicker";
import { ChampIcon } from "@/draft/components/ChampIcon";
import { newSeries, type Series, type Workspace } from "./api";
import { Notice, Section, champName } from "./ui";

interface Props {
  ws: Workspace;
  update: (fn: (w: Workspace) => void) => void;
}

const FEARLESS: { id: FearlessMode; label: string; hint: string }[] = [
  { id: "hard", label: "Fearless", hint: "Champion wybrany w serii odpada dla obu drużyn (zasada LEC i LCK)." },
  { id: "soft", label: "Fearless drużynowy", hint: "Każda drużyna nie może powtórzyć tylko własnych picków." },
  { id: "off", label: "Bez fearless", hint: "Zwykły draft w każdej grze." },
];

const pct = (x: number) => Math.round(x * 100);

export function SeriesTab({ ws, update }: Props) {
  if (!ws.series) {
    return (
      <Section eyebrow="Seria" title="Planer draftu">
        <p className="mb-3 text-sm text-subtle">
          Rozpisz całą serię: każdą grę po kolei, ze stroną, banami i wynikiem. W trybie fearless championy z wcześniejszych gier są automatycznie niedostępne, a plan banów wybranego rywala masz pod ręką.
        </p>
        <button className="btn btn-gold" onClick={() => update((w) => void (w.series = newSeries(w.opponents[0]?.id ?? null)))}>
          <Plus size={15} /> Zacznij serię
        </button>
      </Section>
    );
  }
  return <SeriesView ws={ws} series={ws.series} update={update} />;
}

function SeriesView({ ws, series, update }: Props & { series: Series }) {
  const [gameIdx, setGameIdx] = useState(0);
  const [picking, setPicking] = useState<SlotRef | null>(null);
  const closePicker = useCallback(() => setPicking(null), []);

  const edit = (fn: (s: Series) => void) =>
    update((w) => {
      if (!w.series) w.series = newSeries();
      fn(w.series);
    });

  const games = series.games as SeriesGame[];
  const idx = Math.min(gameIdx, games.length - 1);
  const game = games[idx]!;
  const opp = ws.opponents.find((o) => o.id === series.opponentId) ?? null;
  const score = seriesScore(games);
  const over = seriesOver(games, series.format);
  const conflicts = fearlessConflicts(games, series.fearless);
  const result = analyzeDraft(game.draft);
  const ourWin = game.ourSide === "blue" ? result.blueWin : 1 - result.blueWin;

  const blocked = useMemo(() => (picking ? fearlessBlocked(games, idx, picking.side, series.fearless) : undefined), [picking, games, idx, series.fearless]);
  // wszystko, co odpadło w serii (do podglądu)
  const usedSoFar = useMemo(
    () => ({
      ours: [...fearlessBlocked(games, idx, game.ourSide, series.fearless).keys()],
      theirs: [...fearlessBlocked(games, idx, game.ourSide === "blue" ? "red" : "blue", series.fearless).keys()],
    }),
    [games, idx, game.ourSide, series.fearless],
  );

  const setSlot = (ref: SlotRef, id: string | null) =>
    edit((s) => {
      const d = s.games[idx]!.draft;
      const arr = ref.kind === "pick" ? d[ref.side] : ref.side === "blue" ? d.blueBans : d.redBans;
      arr[ref.index] = id;
    });

  const addGame = () => {
    edit((s) => {
      const prev = s.games[s.games.length - 1]!;
      s.games.push({ ourSide: nextOurSide(prev), draft: emptyDraft(), result: null });
    });
    setGameIdx(games.length);
  };

  // nasze bany z planu: wstaw w wolne sloty banów po naszej stronie
  const applyBanPlan = () =>
    edit((s) => {
      const g = s.games[idx]!;
      const bans = g.ourSide === "blue" ? g.draft.blueBans : g.draft.redBans;
      const blockedNow = fearlessBlocked(s.games as SeriesGame[], idx, g.ourSide === "blue" ? "red" : "blue", s.fearless);
      const taken = new Set([...g.draft.blue, ...g.draft.red, ...g.draft.blueBans, ...g.draft.redBans].filter(Boolean));
      // ban championa, który rywal i tak nie może wybrać (fearless), to zmarnowany ban
      const queue = (opp?.banPlan ?? []).filter((id) => !taken.has(id) && !blockedNow.has(id));
      for (let i = 0; i < 5 && queue.length; i++) if (!bans[i]) bans[i] = queue.shift()!;
    });

  const maxGames = series.format;

  return (
    <div className="flex flex-col gap-4">
      <Section
        eyebrow="Seria"
        title={opp ? `vs ${opp.name}` : "Planer draftu"}
        actions={
          <button className="btn" onClick={() => confirm("Zacząć nową serię? Obecna zostanie usunięta.") && (update((w) => void (w.series = newSeries(w.series?.opponentId ?? null))), setGameIdx(0))}>
            <RotateCcw size={15} /> Nowa seria
          </button>
        }
      >
        <div className="grid gap-3 sm:grid-cols-3">
          <label className="flex flex-col gap-1">
            <span className="eyebrow">Rywal</span>
            <select value={series.opponentId ?? ""} onChange={(e) => edit((s) => void (s.opponentId = e.target.value || null))} className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold">
              <option value="">— bez rywala —</option>
              {ws.opponents.map((o) => (
                <option key={o.id} value={o.id}>
                  {o.name}
                </option>
              ))}
            </select>
          </label>
          <div className="flex flex-col gap-1">
            <span className="eyebrow">Format</span>
            <div className="flex gap-1.5" role="radiogroup" aria-label="Format serii">
              {([1, 3, 5] as const).map((f) => (
                <button
                  key={f}
                  role="radio"
                  aria-checked={series.format === f}
                  disabled={games.length > f}
                  onClick={() => edit((s) => void (s.format = f))}
                  className={`btn flex-1 !px-2 !py-1.5 !text-xs ${series.format === f ? "!border-gold !text-gold" : ""}`}
                >
                  Bo{f}
                </button>
              ))}
            </div>
          </div>
          <label className="flex flex-col gap-1">
            <span className="eyebrow">Zasady</span>
            <select value={series.fearless} onChange={(e) => edit((s) => void (s.fearless = e.target.value as FearlessMode))} className="rounded-[8px] border border-line bg-ink/60 px-2 py-2 text-sm outline-none focus:border-gold">
              {FEARLESS.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.label}
                </option>
              ))}
            </select>
          </label>
        </div>
        <p className="mt-2 text-xs text-subtle">{FEARLESS.find((f) => f.id === series.fearless)?.hint}</p>

        <div className="mt-4 flex flex-wrap items-center gap-2">
          <span className="font-display text-3xl font-extrabold">
            <span className="text-good">{score.wins}</span>
            <span className="text-subtle"> : </span>
            <span className="text-red">{score.losses}</span>
          </span>
          <div className="flex flex-wrap gap-1.5">
            {games.map((g, i) => (
              <button key={i} onClick={() => setGameIdx(i)} className={`btn !px-3 !py-1.5 !text-xs ${i === idx ? "!border-gold !text-gold" : ""}`}>
                Gra {i + 1}
                {g.result && <span style={{ color: g.result === "win" ? "var(--good)" : "var(--red)" }}>{g.result === "win" ? " W" : " P"}</span>}
              </button>
            ))}
            {games.length < maxGames && !over && (
              <button className="btn !px-3 !py-1.5 !text-xs" onClick={addGame}>
                <Plus size={13} /> Gra {games.length + 1}
              </button>
            )}
          </div>
          {over && (
            <span className="flex items-center gap-1.5 font-label text-sm font-bold uppercase tracking-wider text-gold">
              <Trophy size={15} /> {score.wins > score.losses ? "Seria wygrana" : "Seria przegrana"}
            </span>
          )}
        </div>
      </Section>

      {conflicts.length > 0 && (
        <Notice tone="warn">
          Te picki łamią zasady fearless (pewnie zmieniła się wcześniejsza gra):{" "}
          {conflicts.map((c) => `Gra ${c.game + 1}: ${champName(c.id)} (${c.reason})`).join("; ")}.
        </Notice>
      )}

      <Section eyebrow={`Gra ${idx + 1}`} title={`Gramy po ${game.ourSide === "blue" ? "niebieskiej" : "czerwonej"} stronie`}>
        <div className="mb-3 flex flex-wrap gap-2">
          <button className="btn" onClick={() => edit((s) => void (s.games[idx]!.ourSide = s.games[idx]!.ourSide === "blue" ? "red" : "blue"))}>
            <ArrowLeftRight size={15} /> Zmień stronę
          </button>
          {opp && opp.banPlan.length > 0 && (
            <button className="btn" onClick={applyBanPlan}>
              <Ban size={15} /> Wstaw nasze bany z planu
            </button>
          )}
          <button className="btn" onClick={() => edit((s) => void (s.games[idx]!.draft = emptyDraft()))}>
            <Eraser size={15} /> Wyczyść grę
          </button>
          <span className="ml-auto flex items-center gap-1.5" role="radiogroup" aria-label="Wynik gry">
            <span className="eyebrow">Wynik</span>
            {(["win", "loss"] as const).map((r) => (
              <button
                key={r}
                role="radio"
                aria-checked={game.result === r}
                onClick={() => edit((s) => void (s.games[idx]!.result = s.games[idx]!.result === r ? null : r))}
                className="btn !px-3 !py-1.5 !text-xs"
                style={game.result === r ? { borderColor: r === "win" ? "var(--good)" : "var(--red)", color: r === "win" ? "var(--good)" : "var(--red)" } : undefined}
              >
                {r === "win" ? "Wygrana" : "Porażka"}
              </button>
            ))}
          </span>
        </div>

        <DraftBoard draft={game.draft} blue={result.blue} red={result.red} mySide={game.ourSide} onOpen={setPicking} onClear={(ref) => setSlot(ref, null)} />

        {result.blue.count > 0 && result.red.count > 0 && (
          <p className="mt-3 text-sm">
            Szansa z samego draftu dla nas: <strong className="num" style={{ color: ourWin >= 0.5 ? "var(--good)" : "var(--red)" }}>{pct(ourWin)}%</strong>{" "}
            <span className="text-subtle">— pełna analiza tego draftu w </span>
            <a className="text-gold underline" href={`/draft#${encodeDraftSafe(game.draft)}`} target="_blank" rel="noreferrer">
              analizatorze draftu
            </a>
            .
          </p>
        )}
      </Section>

      <div className="grid gap-4 lg:grid-cols-2">
        {series.fearless !== "off" && idx > 0 && (
          <Section eyebrow="Fearless" title="Już niedostępne">
            <UsedList label={series.fearless === "hard" ? "Dla obu drużyn" : "Dla nas"} ids={usedSoFar.ours} />
            {series.fearless === "soft" && <UsedList label="Dla rywala" ids={usedSoFar.theirs} />}
          </Section>
        )}
        {opp && (
          <Section eyebrow="Ze scoutingu" title={`Plan na ${opp.name}`}>
            <UsedList label="Plan banów" ids={opp.banPlan} empty="Brak — dodaj bany w zakładce Scouting." />
            <UsedList label="Nasze priorytety" ids={opp.priorityPicks ?? []} empty="Brak." />
            {opp.notes && <p className="mt-2 whitespace-pre-wrap text-sm text-subtle">{opp.notes}</p>}
          </Section>
        )}
      </div>

      {picking && (
        <ChampionPicker
          draft={game.draft}
          target={picking}
          blocked={blocked}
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

function UsedList({ label, ids, empty = "Nic." }: { label: string; ids: string[]; empty?: string }) {
  return (
    <div className="mb-2">
      <div className="eyebrow mb-1">{label}</div>
      {ids.length ? (
        <div className="flex flex-wrap gap-1">
          {ids.map((id) => (
            <span key={id} title={champName(id)}>
              <ChampIcon id={id} size={28} />
            </span>
          ))}
        </div>
      ) : (
        <p className="text-xs text-subtle">{empty}</p>
      )}
    </div>
  );
}

// link do analizatora: draft w adresie, jak przy „Udostępnij”
function encodeDraftSafe(d: Draft): string {
  try {
    return encodeDraft(d);
  } catch {
    return "";
  }
}
