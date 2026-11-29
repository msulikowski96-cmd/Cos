import type { Article } from "../types";
import { STATS } from "../data/stats.generated";
import { fmt, GROUP_LABEL, GROUPS, int, methodSection, pooled, roleGroupTable, table, ROLE_LABEL } from "../data/format";

const v = STATS.byRoleGroup;
const NON_SUPPORT = ["TOP", "JUNGLE", "MIDDLE", "BOTTOM"] as const;

export const article: Article = {
  slug: "vision-score-normy-ranga",
  title: "Vision Score w League of Legends: normy według roli i rangi",
  seoTitle: "Vision Score w LoL: normy według roli i rangi",
  description: `Ile wizji zdobywają gracze w każdej randze? Vision Score na minutę, wardy i Control Wardy według roli, z ${STATS.meta.matches} meczów rankingowych EUW.`,
  category: "Dane",
  updated: STATS.meta.generatedAt,
  lead:
    "O wizji mówi się dużo, ale rzadko podaje się liczby. Sprawdziliśmy, ile Vision Score na minutę, wardów i Control Wardów mają gracze w prawdziwych meczach rankingowych z EUW. Wynik jest mniej oczywisty, niż mogłoby się wydawać: różnice między rangami widać prawie wyłącznie u supportów.",
  body: `
## Najważniejsze wnioski

- **Support to rola, w której wizja rośnie z rangą:** mediana Vision Score na minutę idzie od ${fmt(v.UTILITY.BRONZE.vsMin.median, 2)} w Brązie do ${fmt(v.UTILITY.MASTER_PLUS.vsMin.median, 2)} w Master+.
- **W pozostałych rolach nie widać wyraźnej zależności od rangi.** Mediany top, jungle, mid i ADC wahają się w wąskich przedziałach niezależnie od tego, czy ktoś gra w Brązie, czy w Master+.
- **Control Wardy kupują głównie supporty:** mediana to ${fmt(v.UTILITY.BRONZE.ctl.median, 0)} na grę w Brązie i ${fmt(v.UTILITY.MASTER_PLUS.ctl.median, 0)} w Master+. Gracze z górnej, środkowej i dolnej linii mają medianę równą zero we wszystkich rangach, a w jungli jest ona zerowa w niższych i równa ${fmt(v.JUNGLE.MASTER_PLUS.ctl.median, 0)} w najwyższych rangach.

## Vision Score na minutę według roli i rangi

Vision Score łączy postawione wardy, zniszczone wardy przeciwnika i czas, przez jaki twoja wizja dawała informacje. Żeby porównywać mecze różnej długości, dzielimy go przez czas gry w minutach. Tabela pokazuje medianę.

${roleGroupTable("vsMin", 2)}

Najwyraźniejszy wzór to support. Pozostałe role są niemal płaskie: nie ma tu trendu, który pozwoliłby powiedzieć, że wyższa ranga oznacza więcej wizji z top, mida czy ADC. Nie znaczy to, że wizja nie ma znaczenia, tylko że w tej próbce nie odróżnia ona rang u tych ról.

## Typowy zakres dla każdej roli

${table(
  ["Rola", "Mediana Vision Score/min", "Typowy zakres (środkowe 50%)", "Wpisów"],
  (["TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY"] as const).map((r) => [
    ROLE_LABEL[r],
    pooled(r, "vsMin", 2).median,
    pooled(r, "vsMin", 2).range,
    int(pooled(r, "vsMin", 2).n),
  ]),
)}

### Czy reguła „Vision Score równy długości gry” to norma?

Popularna rada mówi, żeby Vision Score był co najmniej równy długości gry w minutach, czyli około 1,0 na minutę. W naszej próbce mediana dla ról poza supportem to ${fmt(Math.min(...NON_SUPPORT.map((r) => STATS.byRole[r].vsMin.median)), 2)}–${fmt(Math.max(...NON_SUPPORT.map((r) => STATS.byRole[r].vsMin.median)), 2)} na minutę. Tylko w jungli górne 25% graczy przekracza 1,0 (${fmt(STATS.byRole.JUNGLE.vsMin.p75, 2)}); w top, midzie i na dole nawet górna ćwiartka ma wynik poniżej 1,0. To więc **cel ambitny, a nie typowy wynik**. Support ma ponad dwa razy więcej: mediana ${pooled("UTILITY", "vsMin", 2).median} na minutę.

## Wardy i Control Wardy supportów

Skoro to support odpowiada za większość wizji, sprawdziliśmy, jak ją zdobywa.

${table(
  ["Ranga", "Wardy na minutę", "Control Wardy kupione na grę"],
  GROUPS.map((g) => [GROUP_LABEL[g], fmt(v.UTILITY[g].wardMin.median, 2), fmt(v.UTILITY[g].ctl.median, 0)]),
)}

Liczba kupionych Control Wardów to najostrzejszy z naszych wskaźników: od ${fmt(v.UTILITY.BRONZE.ctl.median, 0)} w Brązie do ${fmt(v.UTILITY.MASTER_PLUS.ctl.median, 0)} w Master+. Przy medianie długości meczu ${fmt(STATS.duration.byGroup.MASTER_PLUS.median, 1)} minuty w Master+ daje to mniej więcej jednego Control Warda na każde ${fmt(STATS.duration.byGroup.MASTER_PLUS.median / v.UTILITY.MASTER_PLUS.ctl.median, 0)} min gry. W Brązie (mediana meczu ${fmt(STATS.duration.byGroup.BRONZE.median, 1)} minuty) wychodzi jeden na ${fmt(STATS.duration.byGroup.BRONZE.median / v.UTILITY.BRONZE.ctl.median, 0)} min.

## Co z tego wynika dla ciebie

1. **Jeśli grasz support, to tu masz najwięcej do zyskania.** Porównaj swój Vision Score na minutę z medianą swojej rangi. Częste kupowanie Control Wardów to zachowanie, które w naszych danych najwyraźniej odróżnia wyższe rangi od niższych.
2. **Jeśli grasz inną rolę, nie oczekuj od siebie wyniku supporta.** Wynik około ${fmt(STATS.byRole.MIDDLE.vsMin.median, 2)} na minutę jest dla mida typowy. Za to mediana Control Wardów równa zero oznacza, że kupienie choćby jednego na grę wyróżnia cię na tle co najmniej połowy graczy.
3. **Patrz na liczby w kontekście.** Jungler, który stawia mało wardów, ale dużo je niszczy, ma inny profil wizji niż support, który ich dużo stawia. Sam wynik nie mówi, jak dobrze wizja była użyta.

Swój Vision Score sprawdzisz w profilu na [stronie głównej](/). O tym, jak wizja wpisuje się w obiekty, piszemy w artykule [Obiektywy i makro](/poradnik/obiektywy-i-makro), a o pozostałych wskaźnikach w tekście [Jak czytać statystyki gracza](/poradnik/jak-czytac-statystyki).
${methodSection()}`,
  related: ["cs-na-minute-normy-ranga", "jak-czytac-statystyki", "obiektywy-i-makro"],
  cta: { href: "/", label: "Sprawdź swój Vision Score" },
};
