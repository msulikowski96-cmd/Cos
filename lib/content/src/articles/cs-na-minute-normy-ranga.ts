import type { Article } from "../types";
import { STATS } from "../data/stats.generated";
import { fmt, int, methodSection, pooled, roleGroupTable, table, ROLE_LABEL, ROLES } from "../data/format";

const cs = STATS.byRoleGroup;
const gain = (role: "TOP" | "JUNGLE" | "MIDDLE" | "BOTTOM") => cs[role].MASTER_PLUS.csMin.median - cs[role].BRONZE.csMin.median;

export const article: Article = {
  slug: "cs-na-minute-normy-ranga",
  title: "CS na minutę w League of Legends: normy według roli i rangi",
  seoTitle: "CS na minutę w LoL: normy według roli i rangi",
  description: `Ile CS na minutę mają gracze w każdej randze? Mediany z ${STATS.meta.matches} meczów rankingowych z EUW według roli i rangi, CS po 10 minutach i metoda pomiaru.`,
  category: "Dane",
  updated: STATS.meta.generatedAt,
  lead:
    "Wszyscy radzą „farmić lepiej”, ale mało kto mówi, co to znaczy w liczbach. Zmierzyliśmy CS na minutę w prawdziwych meczach rankingowych z EUW i podajemy, jakie wartości są typowe w każdej roli i randze — razem z liczbą przypadków i ograniczeniami, żebyś wiedział, na ile tym liczbom ufać.",
  body: `
## Najważniejsze wnioski

- **Strzelec (ADC) rośnie najszybciej:** mediana rośnie od ${fmt(cs.BOTTOM.BRONZE.csMin.median, 2)} CS/min w Brązie do ${fmt(cs.BOTTOM.MASTER_PLUS.csMin.median, 2)} w Master+ (różnica ${fmt(gain("BOTTOM"), 2)}).
- **Top, mid i jungle** rosną wolniej: od Brązu do Master+ przybywa odpowiednio ${fmt(gain("TOP"), 2)}, ${fmt(gain("MIDDLE"), 2)} i ${fmt(gain("JUNGLE"), 2)} CS na minutę.
- **Support** praktycznie nie farmi (około ${pooled("UTILITY", "csMin", 1).median} CS/min w każdej randze), więc dla niego CS nie jest miarą gry.
- **Różnice między sąsiednimi rangami bywają szumem.** Trend widać dopiero, gdy porównasz rangi odległe o kilka stopni.

## CS na minutę według roli i rangi

CS (creep score) to liczba zabitych stworów z linii i potworów z dżungli. Dzielimy go przez czas gry w minutach. Tabela pokazuje **medianę**, czyli wartość środkową: połowa graczy ma wynik niższy, połowa wyższy.

${roleGroupTable("csMin", 2)}

Zdarza się, że wyższa ranga ma niższą medianę niż sąsiednia niższa. To szum wynikający z niewielkiej próbki, a nie prawda o grze. Dlatego patrz na ogólny kierunek, a nie na pojedyncze komórki.

## Typowy zakres: nie tylko mediana

Mediana mówi, gdzie jest środek, ale gracze rozkładają się wokół niego szeroko. Poniżej wartości dla wszystkich rang razem (każda ranga liczy się tak samo) z zakresem, w którym mieści się środkowe 50% graczy.

${table(
  ["Rola", "Mediana CS/min", "Typowy zakres (środkowe 50%)", "Wpisów"],
  ROLES.map((r) => [ROLE_LABEL[r], pooled(r, "csMin", 2).median, pooled(r, "csMin", 2).range, int(pooled(r, "csMin", 2).n)]),
)}

## CS po 10 minutach

Pierwsze dziesięć minut najlepiej pokazuje samą fazę linii, bo to jeszcze czas przed większością walk drużynowych. Poniżej mediana liczby stworów z linii zabitych w tym czasie (dla junglera i supporta ta miara nie ma sensu, więc ich pomijamy).

${roleGroupTable("cs10", 0, ["TOP", "MIDDLE", "BOTTOM"])}

Różnica między Brązem a Master+ jest wyraźna: w górnej linii ${fmt(cs.TOP.MASTER_PLUS.cs10.median - cs.TOP.BRONZE.cs10.median, 0)} stworów więcej po dziesięciu minutach, na środku ${fmt(cs.MIDDLE.MASTER_PLUS.cs10.median - cs.MIDDLE.BRONZE.cs10.median, 0)}, na dole ${fmt(cs.BOTTOM.MASTER_PLUS.cs10.median - cs.BOTTOM.BRONZE.cs10.median, 0)}. Tyle stworów więcej to wyraźnie więcej złota na starcie środkowej fazy gry.

## Jak z tego korzystać

1. **Porównaj się z własną rolą i rangą**, nie z ogółem. ADC z wynikiem ${fmt(cs.BOTTOM.SILVER.csMin.median, 2)} CS/min jest w Srebrze dokładnie na medianie, a support z wynikiem około ${pooled("UTILITY", "csMin", 1).median} jest typowy dla swojej roli.
2. **Ustaw realistyczny cel.** Dodatkowe 0,5 CS na minutę to około 15 stworów więcej w 30-minutowej grze. To mniej więcej tyle, ile dzieli rangi oddalone o półtora–dwa stopnie.
3. **Zacznij od pierwszych 10 minut.** Ostatnie ciosy na linii da się wytrenować w trybie treningowym. Zwracaj uwagę, czy nie tracisz stworów podczas powrotu do bazy i rotacji.
4. **Pamiętaj o championie.** Postacie z silnym czyszczeniem fal mają wyższe CS niż te, które opierają się na wymianach. Porównuj się z medianą roli, ale oceniaj wynik z uwzględnieniem postaci, którą grasz.

Swoje liczby sprawdzisz w profilu gracza na [stronie głównej](/). Jak czytać pozostałe wskaźniki, wyjaśniamy w artykule [Jak czytać statystyki gracza](/poradnik/jak-czytac-statystyki), a o tym, jak przewaga na linii zamienia się w obiekty, piszemy w tekście [Obiektywy i makro](/poradnik/obiektywy-i-makro).
${methodSection()}`,
  related: ["jak-czytac-statystyki", "vision-score-normy-ranga", "jak-wspinac-sie-w-rankedach"],
  cta: { href: "/", label: "Sprawdź swoje CS na minutę" },
};
