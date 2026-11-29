import type { Article } from "../types";
import { STATS } from "../data/stats.generated";
import { fmt, int, methodSection, pct, table } from "../data/format";

const o = STATS.objectives;
const dragons = STATS.dragonCount;
const barons = STATS.baronCount;
const dragonSteps = dragons.slice(1).map((d, i) => (d.rate ?? 0) - (dragons[i]!.rate ?? 0));

const firstRow = (label: string, x: { rate: number | null; ci: number | null; n: number }) => [label, pct(x.rate), `±${fmt(x.ci)}`, int(x.n)];

export const article: Article = {
  slug: "obiekty-a-wygrana-dane",
  title: "Smoki, Baron, wieże i pierwsza krew: co naprawdę wiąże się z wygraną",
  seoTitle: "Smoki, Baron i wieże a wygrana: dane z rankedów",
  description: `Jak często wygrywa drużyna, która pierwsza zabije smoka, zniszczy wieżę albo zdobędzie Barona? Dane z ${STATS.meta.matches} meczów rankingowych EUW z marginesem błędu.`,
  category: "Dane",
  updated: STATS.meta.generatedAt,
  lead:
    "Poradniki powtarzają, że trzeba brać smoki i Barona, ale rzadko mówią, ile to naprawdę daje. Policzyliśmy, jak często wygrywa drużyna, która pierwsza zdobyła dany obiekt, i jak zmienia się wynik wraz z liczbą smoków. Ważniejsze od samych liczb jest to, czego z nich nie wolno wyciągać.",
  body: `
## Najważniejsze wnioski

- **Liczba smoków to najczytelniejszy wzór:** drużyna bez smoka wygrywa ${pct(dragons[0].rate)} meczów, a drużyna z czterema lub więcej ${pct(dragons[4].rate)}.
- **Pierwsza wieża (${pct(o.tower.rate, 0)}) i pierwszy smok (${pct(o.dragon.rate, 0)})** wiążą się z wyraźną przewagą, ale przedziały błędu obu wyników się nakładają, więc nie rozstrzygniemy, który z nich jest „ważniejszy”.
- **Pierwsza krew daje niewielką przewagę** (${pct(o.champion.rate, 0)}), której nasza próbka nie potrafi wyraźnie odróżnić od przypadku: dolna granica przedziału błędu to ${fmt((o.champion.rate ?? 0) - (o.champion.ci ?? 0))}%.
- **Baron i inhibitor to w dużej mierze skutek wygrywania**, a nie tylko jego przyczyna. Opisujemy to niżej.

## Wygrana po zdobyciu pierwszego obiektu

W każdym wierszu liczymy drużyny, które jako pierwsze zdobyły dany obiekt, i odsetek z nich, który wygrał mecz. „Margines” to przedział ufności 95% z uwzględnieniem tego, że każda ranga liczy się tak samo.

${table(
  ["Pierwszy w meczu", "Wygrane", "Margines (p.p.)", "Drużyn"],
  (
    [
      ["Pierwsza krew", o.champion],
      ["Pierwszy Herold", o.herald],
      ["Pierwszy smok", o.dragon],
      ["Pierwsza wieża", o.tower],
      ["Pierwszy Baron", o.baron],
      ["Pierwszy inhibitor", o.inhibitor],
    ] as const
  )
    .slice()
    .sort((a, b) => (a[1].rate ?? 0) - (b[1].rate ?? 0))
    .map(([label, x]) => firstRow(label, x)),
)}

Tabela jest ułożona od najniższego do najwyższego odsetka wygranych. Na samym dole są Baron i inhibitor, czyli obiekty, które pojawiają się najpóźniej w meczu, i to nie przypadek: **drużyna, która niszczy inhibitor lub zabija Barona, zwykle już wygrywa**. Obiekt jest wtedy w dużej mierze skutkiem przewagi, choć sam ją też pogłębia (Baron daje wzmocnienie). Prawdziwą przyczynę można by zbadać tylko śledząc, co działo się w grze przed zdobyciem obiektu, czego ta próbka nie obejmuje.

## Liczba smoków: im więcej, tym lepiej

Tutaj zależność jest najwyraźniejsza, bo smoki zdobywa się w trakcie całej gry. W każdym wierszu liczymy drużyny, które zabiły daną liczbę smoków.

${table(
  ["Zabite smoki", "Wygrane", "Margines (p.p.)", "Drużyn"],
  dragons.map((d) => [d.label, pct(d.rate), `±${fmt(d.ci)}`, int(d.n)]),
)}

Drużyny z zerem smoków wygrywają zaledwie ${pct(dragons[0].rate, 0)} meczów, a każdy kolejny smok wiąże się ze wzrostem odsetka wygranych o ${fmt(Math.min(...dragonSteps), 0)}–${fmt(Math.max(...dragonSteps), 0)} punktów procentowych. Cztery smoki zwykle oznaczają też duszę smoka, czyli duże wzmocnienie na resztę gry (szczegóły zależą od aktualnego patcha), więc wzór może wynikać po części właśnie z niej.

## Baron: uwaga na małą próbkę

${table(
  ["Zabite Barony", "Wygrane", "Margines (p.p.)", "Drużyn"],
  barons.map((b) => [b.label, pct(b.rate), `±${fmt(b.ci)}`, int(b.n)]),
)}

Drużyny bez Barona wygrywają ${pct(barons[0].rate, 0)} meczów, z jednym ${pct(barons[1].rate, 0)}, a z dwoma lub więcej ${pct(barons[2].rate, 0)}. Wiersz „2+” ma mało drużyn (${barons[2].n}) i wygląda na niższy niż „1”, ale ta różnica mieści się w granicach błędu, więc jej nie interpretujemy.

## Co z tego wynika

1. **Smoki warto traktować poważnie od początku.** W naszych danych każdy kolejny smok wiąże się z wyraźnie wyższym odsetkiem wygranych, a ich liczba narasta przez całą grę, więc to obiekt, do którego drużyna może się zawczasu przygotować.
2. **Nie traktuj pierwszej krwi jako wyroku.** Nasza próbka nie pokazuje, że ma ona duże znaczenie. Gra się nie kończy po pierwszym zabójstwie.
3. **Baron i inhibitor to nagrody za wcześniejszą przewagę.** Najważniejsze pytanie brzmi nie „czy zabić Barona”, tylko „co musi się wydarzyć wcześniej, żeby to było bezpieczne”. O tym piszemy w artykule [Obiektywy i makro](/poradnik/obiektywy-i-makro).
4. **Planuj obiekty wokół okien siły.** Drużyna silniejsza wcześnie powinna zamienić przewagę na smoki i wieże, zanim przeciwnik wejdzie w swoje okno. Jak je rozpoznać, wyjaśniamy w tekście [Power spiki i krzywa siły](/poradnik/power-spiki-krzywa-sily).

Swoje wskaźniki obiektywów sprawdzisz w profilu gracza na [stronie głównej](/), w sekcji „Kontrola obiektywów”.
${methodSection()}`,
  related: ["obiektywy-i-makro", "power-spiki-krzywa-sily", "zgony-a-wygrana-dane"],
  cta: { href: "/", label: "Sprawdź swoje obiekty w profilu" },
};
