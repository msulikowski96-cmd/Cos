import type { Article } from "../types";
import { STATS } from "../data/stats.generated";
import { fmt, int, methodSection, pct, ROLES, ROLE_LABEL, table } from "../data/format";

const all = STATS.deathsAll;
const byRole = STATS.deathsByRole;
const BUCKETS = all.map((b) => b.label);

export const article: Article = {
  slug: "zgony-a-wygrana-dane",
  title: "Ile zgonów to za dużo? Wygrane według liczby zgonów w rankedach",
  seoTitle: "Ile zgonów to za dużo? Dane z rankedów LoL",
  description: `Jak liczba zgonów wiąże się z wygraną? Dane z ${STATS.meta.matches} meczów rankingowych EUW, osobno dla każdej roli, z marginesem błędu i uwagą o przyczynach.`,
  category: "Dane",
  updated: STATS.meta.generatedAt,
  lead:
    "Każdy wie, że zgony są złe. Mniej oczywiste jest, jak złe i od którego momentu gra zaczyna się przechylać. Sprawdziliśmy w prawdziwych meczach rankingowych z EUW, jaki odsetek graczy wygrywa przy danej liczbie zgonów — dla wszystkich ról razem i osobno.",
  body: `
## Najważniejsze wnioski

- **Przy 0–2 zgonach wygrywa ${pct(all[0].rate)} graczy, przy 9 lub więcej tylko ${pct(all[4].rate)}.** Każdy kolejny przedział zgonów obniża szanse.
- **Przy 5–6 zgonach wynik jest bliski rzutowi monetą** (${pct(all[2].rate)} wygranych, margines błędu ±${fmt(all[2].ci)} p.p.).
- **Mediana to ${Math.min(...ROLES.map((r) => STATS.byRole[r].deaths.median))}–${Math.max(...ROLES.map((r) => STATS.byRole[r].deaths.median))} zgonów na grę** zależnie od roli, więc typowy gracz kończy mecz w przedziale, w którym wygrywa mniej więcej co drugi (5–6 zgonów) albo rzadziej (7–8).
- **To zależność, a nie dowód przyczyny.** Poniżej wyjaśniamy dlaczego.

## Wygrane według liczby zgonów (wszystkie role)

W każdym wierszu liczymy odsetek graczy, którzy wygrali mecz mając taką liczbę zgonów. Kolumna „margines” to przedział ufności 95%: prawdziwa wartość w całej populacji graczy z dużym prawdopodobieństwem mieści się w przedziale od podanej wartości minus margines do wartości plus margines.

${table(
  ["Zgony w meczu", "Wygrane", "Margines (±p.p.)", "Wpisów"],
  all.map((b) => [b.label, pct(b.rate), fmt(b.ci), int(b.n)]),
)}

Najostrzejszy spadek jest między przedziałami 3–4 a 5–6 zgonów (${fmt(all[1].rate - all[2].rate)} punktu procentowego). Po przejściu przez 5–6 zgonów dalsze spadki są łagodniejsze, ale wciąż wyraźne.

## Według roli

Czy ta sama liczba zgonów oznacza to samo na każdej pozycji? Poniżej odsetek wygranych dla każdej roli. W nawiasie liczba wpisów, bo w niektórych komórkach jest ich niewiele.

${table(
  ["Zgony", ...ROLES.map((r) => ROLE_LABEL[r])],
  BUCKETS.map((label, i) => [label, ...ROLES.map((r) => `${pct(byRole[r][i]!.rate, 0)} (${byRole[r][i]!.n})`)]),
)}

Wzór jest taki sam we wszystkich rolach: im więcej zgonów, tym mniej wygranych. Przy 9 lub więcej zgonach wygrywa od ${pct(Math.min(...ROLES.map((r) => byRole[r][4]!.rate)), 0)} do ${pct(Math.max(...ROLES.map((r) => byRole[r][4]!.rate)), 0)} graczy zależnie od roli. Najwyższy wynik ma support (${pct(byRole.UTILITY[4]!.rate, 0)}), ale różnice między rolami mieszczą się w granicach błędu naszej próbki, więc nie wyciągamy z nich wniosku, że któraś rola „znosi” zgony lepiej.

## Dlaczego to nie znaczy, że zgony powodują porażkę

Zależność idzie w obie strony. Gracz, którego drużyna wygrywa, rzadziej musi ryzykować i zapewne rzadziej jest zabijany, więc część „zgonów w przegranych” to skutek, a nie przyczyna porażki. Z samych liczb nie da się rozdzielić, ile jest jednego, a ile drugiego.

Wniosek praktyczny pozostaje jednak użyteczny. Zgony kosztują czas na mapie, złoto przeciwnika i często obiekt. Jeśli w twoich przegranych meczach regularnie masz 7 lub więcej zgonów, a w wygranych 3–4, to wiesz, które decyzje warto przeanalizować.

## Jak z tego korzystać

1. **Ustal próg dla siebie.** Przy czterech zgonach lub mniej wygrywa nie mniej niż około ${pct(all[1].rate, 0)} graczy (w przedziale 3–4 dokładnie tyle, w przedziale 0–2 jeszcze więcej). Jeśli masz średnio 7–8 zgonów, jesteś w przedziale, w którym wygrywa około ${pct(all[3].rate, 0)} graczy. To częsty wynik (w niektórych rolach mediana to 7), ale warto traktować go jako obszar do poprawy.
2. **Szukaj zgonów, które niczego nie dały.** Typowe zgony, których da się uniknąć, to wejście bez wizji, pogoń za przeciwnikiem pod jego wieżę i walka bez wsparcia drużyny.
3. **Sprawdź swoje wyniki w profilu.** Sekcja „Analiza śmierci” pokazuje, ile masz zgonów na mecz i ile czasu spędzasz martwy, a „Wskaźnik tiltu” czy po przegranej grasz gorzej.
4. **Nie oceniaj po jednej grze.** Jedna gra z 10 zgonami nic nie znaczy. Liczy się średnia z kilkunastu meczów.

O tym, jak zatrzymać serię porażek, piszemy w artykule [Tilt w League of Legends](/poradnik/tilt-i-mentalnosc), a o pozostałych wskaźnikach w tekście [Jak czytać statystyki gracza](/poradnik/jak-czytac-statystyki).
${methodSection()}`,
  related: ["tilt-i-mentalnosc", "jak-czytac-statystyki", "jak-wspinac-sie-w-rankedach"],
  cta: { href: "/", label: "Sprawdź swoje zgony i tilt" },
};
