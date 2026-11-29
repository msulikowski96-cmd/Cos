import type { Article } from "../types";
import { STATS } from "../data/stats.generated";
import { fmt, GROUP_LABEL, GROUPS, int, methodSection, pct, table } from "../data/format";

const d = STATS.duration;
const blue = d.blueSide;
const blueLow = (blue.rate ?? 0) - (blue.ci ?? 0);
const blueHigh = (blue.rate ?? 0) + (blue.ci ?? 0);

export const article: Article = {
  slug: "dlugosc-meczow-i-strona-mapy",
  title: "Jak długo trwają mecze rankingowe i czy strona mapy ma znaczenie?",
  seoTitle: "Długość meczów i strona mapy w rankedach LoL",
  description: `Ile trwa mecz rankingowy w każdej randze i czy niebieska strona wygrywa częściej? Dane z ${STATS.meta.matches} meczów EUW, z opisem ograniczeń próbki.`,
  category: "Dane",
  updated: STATS.meta.generatedAt,
  lead:
    "Dwa pytania wracają co chwilę: ile właściwie trwa typowy mecz i czy lepiej grać po niebieskiej stronie. Mamy dane do obu, ale na drugie odpowiedź jest ostrożna: wynik wygląda na korzyść niebieskich, lecz przy naszej wielkości próbki to dokładnie granica tego, co da się odróżnić od przypadku.",
  body: `
## Najważniejsze wnioski

- **Mediana długości meczu to ${fmt(d.overall.median, 1)} minuty**, a środkowe 50% meczów trwa od ${fmt(d.overall.p25, 1)} do ${fmt(d.overall.p75, 1)} minuty.
- **W Master+ mecze są krótsze** (mediana ${fmt(d.byGroup.MASTER_PLUS.median, 1)} min) niż w Brązie (${fmt(d.byGroup.BRONZE.median, 1)} min).
- **Niebiescy wygrali ${pct(blue.rate)} meczów** (przedział ufności ${fmt(blueLow)}–${fmt(blueHigh)}%). Dolna granica ledwo przekracza 50%, więc to wynik na granicy istotności: sugeruje możliwą przewagę niebieskiej strony, ale nie rozstrzyga sprawy.

## Ile trwa mecz

${table(
  ["Czas trwania", "Udział meczów", "Margines (±p.p.)", "Meczów"],
  d.buckets.map((b) => [b.label, pct(b.share), fmt(b.ci), int(b.n)]),
)}

Większość gier mieści się między 25 a 35 minutą. Bardzo krótkie mecze (do 20 minut) i bardzo długie (powyżej 40 minut) to po kilka procent wszystkich gier. Remaki i przerwane gry wyłączyliśmy z próbki.

## Długość meczu według rangi

${table(
  ["Ranga", "Meczów w próbce", "Mediana (min)", "Środkowe 50% (min)"],
  GROUPS.map((g) => [GROUP_LABEL[g], d.byGroup[g].n, fmt(d.byGroup[g].median, 1), `${fmt(d.byGroup[g].p25, 1)}–${fmt(d.byGroup[g].p75, 1)}`]),
)}

Ogólny kierunek jest taki, że wyższe rangi kończą gry szybciej. Różnica między Brązem a Master+ to około ${fmt(d.byGroup.BRONZE.median - d.byGroup.MASTER_PLUS.median, 1)} minuty. Pamiętaj jednak, że w niższych rangach mamy mało meczów (${d.byGroup.BRONZE.n} w Brązie), więc dokładną wartość trzeba traktować ostrożnie.

Dlaczego tak może być? Nasze dane tego nie rozstrzygają. Prawdopodobne wyjaśnienia to szybsze zamykanie gier po zdobyciu przewagi albo częstsze poddawanie się w wyższych rangach, ale to hipotezy, a nie wyniki pomiaru.

## Czy niebieska strona wygrywa częściej?

W naszej próbce niebiescy wygrali ${pct(blue.rate)} z ${blue.n} meczów. To więcej niż połowa, ale przy takiej liczbie meczów margines błędu wynosi ±${fmt(blue.ci)} punktu procentowego, czyli prawdziwa wartość może leżeć gdzieś między ${fmt(blueLow)}% a ${fmt(blueHigh)}%. Dolna granica jest tuż nad 50%, więc nie możemy ani potwierdzić przewagi niebieskich, ani jej wykluczyć. Ta próbka jest zbyt mała na rozstrzygnięcie i przy kolejnej wynik może wrócić bliżej 50%.

${table(
  ["Ranga", "Wygrane niebieskich", "Margines (±p.p.)", "Meczów"],
  GROUPS.map((g) => [GROUP_LABEL[g], pct(d.blueSideByGroup[g].rate, 0), fmt(d.blueSideByGroup[g].ci, 0), d.blueSideByGroup[g].n]),
)}

Wyniki w poszczególnych rangach skaczą od ${pct(Math.min(...GROUPS.map((g) => d.blueSideByGroup[g].rate ?? 0)), 0)} do ${pct(Math.max(...GROUPS.map((g) => d.blueSideByGroup[g].rate ?? 0)), 0)}, ale przy kilkudziesięciu meczach w grupie taki rozrzut mieści się w tym, czego można się spodziewać po samej losowości. Żadnej z tych różnic nie interpretujemy.

### Co by trzeba było zrobić, żeby odpowiedzieć

Żeby wykryć realną przewagę strony mapy rzędu kilku punktów procentowych, potrzeba tysięcy meczów, a nie kilkuset. Dlatego nie piszemy „niebieska strona jest silniejsza” ani „strona nie ma znaczenia”. Mówimy tylko, że na tej próbce nie umiemy tego stwierdzić.

## Co z tego wynika dla ciebie

1. **Planuj grę na około ${fmt(d.overall.median, 0)} minut, ale bądź gotowy na odchylenia.** Co czwarty mecz kończy się przed ${fmt(d.overall.p25, 1)} min, a co czwarty trwa dłużej niż ${fmt(d.overall.p75, 1)} min, więc plan gry powinien obejmować wszystkie fazy. Jak je rozpoznać, wyjaśniamy w artykule [Power spiki i krzywa siły](/poradnik/power-spiki-krzywa-sily).
2. **Nie planuj gry pod stronę mapy.** Nasze dane nie pozwalają wiarygodnie zmierzyć ewentualnej przewagi żadnej ze stron, a draft i plan gry to rzeczy, które możesz realnie kontrolować. Więcej o tym w tekście [Jak wygrać draft](/poradnik/jak-wygrac-draft).
3. **Sprawdź swoje własne gry.** W profilu gracza sekcja „Długość meczu” pokazuje, jak wypadasz w krótkich, średnich i długich grach, a to znacznie bardziej użyteczne niż średnia dla całego serwera.
${methodSection(
  "- **Strona mapy:** wynik niebieskich w całej próbce liczymy z wagami rang, a w tabeli rang bez wag, bo każda ranga jest osobną, małą próbką.\n",
)}`,
  related: ["power-spiki-krzywa-sily", "jak-wygrac-draft", "obiekty-a-wygrana-dane"],
  cta: { href: "/", label: "Sprawdź swoje mecze w profilu" },
};
