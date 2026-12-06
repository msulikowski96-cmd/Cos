package com.example.data.static

import com.example.model.Article
import com.example.model.ArticleCategory

internal object GuideArticlesData {

    val METHOD_SECTION = """
## Skąd te dane

Liczby w tym artykule pochodzą z własnej próbki meczów pobranych z oficjalnego API Riot Games: **289 meczów rankingowych Solo/Duo z serwera EUW**, rozegranych między 15 listopada 2026 a 29 listopada 2026 (patche 16.23 i 16.22). Daje to **2${"\u00A0"}890 wpisów graczy**. Dane zebraliśmy 29 listopada 2026.

Próbkę zbudowaliśmy tak: z każdej rangi od Brązu do Diamentu wylosowaliśmy graczy z listy rankingowej (ze wszystkich czterech dywizji), a dla Master+ z list Mastera, Grandmastera i Challengera. Dla każdego wylosowanego gracza pobraliśmy do dwóch ostatnich meczów z ostatnich 14 dni. Mecze w próbce według rang: Brąz: 24, Srebro: 22, Złoto: 33, Platyna: 42, Szmaragd: 28, Diament: 50, Master+: 90.

Trzeba pamiętać o kilku ograniczeniach:

- **Ranga dotyczy wylosowanego gracza, nie wszystkich dziesięciu.** Przyjmujemy, że w jednym meczu grają osoby o zbliżonym poziomie, bo tak działa dobieranie graczy, ale to przybliżenie. Dotyczy to zwłaszcza Master+, gdzie jedna grupa obejmuje trzy listy (Master, Grandmaster i Challenger).
- **Próbka jest niewielka.** Przy kilkuset meczach mediany są stabilne, ale różnice rzędu kilku setnych nie mają znaczenia. Komórki z mniej niż 30 przypadkami pokazujemy jako „—”.
- **To korelacje, nie przyczyny.** Gracz, który wygrywa, ma z reguły mniej zgonów i więcej obiektów, ale z samych liczb nie wynika, co było przyczyną, a co skutkiem.
- **Używamy mediany, nie średniej**, żeby pojedyncze nietypowe gry nie przesuwały wyniku.
""".trimIndent()

    val ARTICLES: List<Article> = listOf(
        Article(
            slug = "cs-na-minute-normy-ranga",
            title = "CS na minutę w League of Legends: normy według roli i rangi",
            description = "Ile CS na minutę mają gracze w każdej randze? Mediany z 289 meczów rankingowych z EUW według roli i rangi, CS po 10 minutach i metoda pomiaru.",
            category = ArticleCategory.DANE,
            updated = "2026-11-29",
            lead = "Wszyscy radzą „farmić lepiej”, ale mało kto mówi, co to znaczy w liczbach. Zmierzyliśmy CS na minutę w prawdziwych meczach rankingowych z EUW i podajemy, jakie wartości są typowe w każdej roli i randze — razem z liczbą przypadków i ograniczeniami, żebyś wiedział, na ile tym liczbom ufać.",
            body = """
## Najważniejsze wnioski

- **Strzelec (ADC) rośnie najszybciej:** mediana rośnie od 5,94 CS/min w Brązie do 8,00 w Master+ (różnica 2,06).
- **Top, mid i jungle** rosną wolniej: od Brązu do Master+ przybywa odpowiednio 1,56, 1,68 i 0,99 CS na minutę.
- **Support** praktycznie nie farmi (około 1,1 CS/min w każdej randze), więc dla niego CS nie jest miarą gry.
- **Różnice między sąsiednimi rangami bywają szumem.** Trend widać dopiero, gdy porównasz rangi odległe o kilka stopni.

## CS na minutę według roli i rangi

CS (creep score) to liczba zabitych stworów z linii i potworów z dżungli. Dzielimy go przez czas gry w minutach. Tabela pokazuje **medianę**, czyli wartość środkową: połowa graczy ma wynik niższy, połowa wyższy.

| Rola | Brąz | Srebro | Złoto | Platyna | Szmaragd | Diament | Master+ |
| Top | 5,91 | 6,34 | 6,54 | 6,99 | 6,75 | 7,36 | 7,47 |
| Jungle | 6,35 | 6,31 | 6,51 | 7,03 | 6,79 | 6,96 | 7,34 |
| Mid | 6,06 | 6,50 | 6,47 | 7,02 | 7,18 | 6,98 | 7,74 |
| ADC | 5,94 | 6,49 | 6,93 | 7,31 | 7,77 | 7,56 | 8,00 |
| Support | 1,11 | 1,19 | 1,18 | 1,17 | 1,10 | 0,96 | 1,00 |

Zdarza się, że wyższa ranga ma niższą medianę niż sąsiednia niższa. To szum wynikający z niewielkiej próbki, a nie prawda o grze. Dlatego patrz na ogólny kierunek, a nie na pojedyncze komórki.

## Typowy zakres: nie tylko mediana

Mediana mówi, gdzie jest środek, ale gracze rozkładają się wokół niego szeroko. Poniżej wartości dla wszystkich rang razem (każda ranga liczy się tak samo) z zakresem, w którym mieści się środkowe 50% graczy.

| Rola | Mediana CS/min | Typowy zakres (środkowe 50%) | Wpisów |
| Top | 6,78 | 5,91–7,67 | 578 |
| Jungle | 6,75 | 5,99–7,52 | 578 |
| Mid | 6,82 | 5,99–7,73 | 578 |
| ADC | 7,22 | 6,30–8,06 | 578 |
| Support | 1,11 | 0,82–1,53 | 578 |

## CS po 10 minutach

Pierwsze dziesięć minut najlepiej pokazuje samą fazę linii, bo to jeszcze czas przed większością walk drużynowych. Poniżej mediana liczby stworów z linii zabitych w tym czasie (dla junglera i supporta ta miara nie ma sensu, więc ich pomijamy).

| Rola | Brąz | Srebro | Złoto | Platyna | Szmaragd | Diament | Master+ |
| Top | 58 | 67 | 66 | 71 | 68 | 72 | 75 |
| Mid | 65 | 71 | 73 | 75 | 74 | 74 | 78 |
| ADC | 55 | 57 | 58 | 64 | 65 | 65 | 68 |

Różnica między Brązem a Master+ jest wyraźna: w górnej linii 18 stworów więcej po dziesięciu minutach, na środku 13, na dole 13. Tyle stworów więcej to wyraźnie więcej złota na starcie środkowej fazy gry.

## Jak z tego korzystać

1. **Porównaj się z własną rolą i rangą**, nie z ogółem. ADC z wynikiem 6,49 CS/min jest w Srebrze dokładnie na medianie, a support z wynikiem około 1,1 jest typowy dla swojej roli.
2. **Ustaw realistyczny cel.** Dodatkowe 0,5 CS na minutę to około 15 stworów więcej w 30-minutowej grze. To mniej więcej tyle, ile dzieli rangi oddalone o półtora–dwa stopnie.
3. **Zacznij od pierwszych 10 minut.** Ostatnie ciosy na linii da się wytrenować w trybie treningowym. Zwracaj uwagę, czy nie tracisz stworów podczas powrotu do bazy i rotacji.
4. **Pamiętaj o championie.** Postacie z silnym czyszczeniem fal mają wyższe CS niż te, które opierają się na wymianach. Porównuj się z medianą roli, ale oceniaj wynik z uwzględnieniem postaci, którą grasz.

$METHOD_SECTION
""".trimIndent(),
            related = listOf("jak-czytac-statystyki", "vision-score-normy-ranga", "jak-wspinac-sie-w-rankedach"),
            ctaLabel = "Sprawdź swoje CS na minutę",
            ctaRoute = "home"
        ),
        Article(
            slug = "vision-score-normy-ranga",
            title = "Vision Score w League of Legends: normy według roli i rangi",
            description = "Ile wizji zdobywają gracze w każdej randze? Vision Score na minutę, wardy i Control Wardy według roli, z 289 meczów rankingowych EUW.",
            category = ArticleCategory.DANE,
            updated = "2026-11-29",
            lead = "O wizji mówi się dużo, ale rzadko podaje się liczby. Sprawdziliśmy, ile Vision Score na minutę, wardów i Control Wardów mają gracze w prawdziwych meczach rankingowych z EUW. Wynik jest mniej oczywisty, niż mogłoby się wydawać: różnice między rangami widać prawie wyłącznie u supportów.",
            body = """
## Najważniejsze wnioski

- **Support to rola, w której wizja rośnie z rangą:** mediana Vision Score na minutę idzie od 1,92 w Brązie do 2,85 w Master+.
- **W pozostałych rolach nie widać wyraźnej zależności od rangi.** Mediany top, jungle, mid i ADC wahają się w wąskich przedziałach niezależnie od tego, czy ktoś gra w Brązie, czy w Master+.
- **Control Wardy kupują głównie supporty:** mediana to 2 na grę w Brązie i 9 w Master+. Gracze z górnej, środkowej i dolnej linii mają medianę równą zero we wszystkich rangach, a w jungli jest ona zerowa w niższych i równa 1 w najwyższych rangach.

## Vision Score na minutę według roli i rangi

Vision Score łączy postawione wardy, zniszczone wardy przeciwnika i czas, przez jaki twoja wizja dawała informacje. Żeby porównywać mecze różnej długości, dzielimy go przez czas gry w minutach. Tabela pokazuje medianę.

| Rola | Brąz | Srebro | Złoto | Platyna | Szmaragd | Diament | Master+ |
| Top | 0,77 | 0,75 | 0,83 | 0,77 | 0,74 | 0,83 | 0,78 |
| Jungle | 0,82 | 0,94 | 0,88 | 0,83 | 0,86 | 0,85 | 0,91 |
| Mid | 0,62 | 0,75 | 0,74 | 0,66 | 0,70 | 0,70 | 0,66 |
| ADC | 0,62 | 0,64 | 0,68 | 0,63 | 0,60 | 0,64 | 0,62 |
| Support | 1,92 | 2,12 | 2,47 | 2,28 | 2,52 | 2,76 | 2,85 |

Najwyraźniejszy wzór to support. Pozostałe role są niemal płaskie: nie ma tu trendu, który pozwoliłby powiedzieć, że wyższa ranga oznacza więcej wizji z top, mida czy ADC. Nie znaczy to, że wizja nie ma znaczenia, tylko że w tej próbce nie odróżnia ona rang u tych ról.

## Typowy zakres dla każdej roli

| Rola | Mediana Vision Score/min | Typowy zakres (środkowe 50%) | Wpisów |
| Top | 0,78 | 0,62–0,92 | 578 |
| Jungle | 0,86 | 0,67–1,06 | 578 |
| Mid | 0,70 | 0,53–0,88 | 578 |
| ADC | 0,64 | 0,48–0,81 | 578 |
| Support | 2,40 | 1,95–2,87 | 578 |

### Czy reguła „Vision Score równy długości gry” to norma?

Popularna rada mówi, żeby Vision Score był co najmniej równy długości gry w minutach, czyli około 1,0 na minutę. W naszej próbce mediana dla ról poza supportem to 0,64–0,86 na minutę. Tylko w jungli górne 25% graczy przekracza 1,0 (1,06); w top, midzie i na dole nawet górna ćwiartka ma wynik poniżej 1,0. To więc **cel ambitny, a nie typowy wynik**. Support ma ponad dwa razy więcej: mediana 2,40 na minutę.

## Wardy i Control Wardy supportów

Skoro to support odpowiada za większość wizji, sprawdziliśmy, jak ją zdobywa.

| Ranga | Wardy na minutę | Control Wardy kupione na grę |
| Brąz | 0,73 | 2 |
| Srebro | 0,80 | 4 |
| Złoto | 0,90 | 6 |
| Platyna | 0,88 | 6,5 |
| Szmaragd | 0,93 | 7 |
| Diament | 1,10 | 7 |
| Master+ | 1,20 | 9 |

Liczba kupionych Control Wardów to najostrzejszy z naszych wskaźników: od 2 w Brązie do 9 w Master+. Przy medianie długości meczu 26,9 minuty w Master+ daje to mniej więcej jednego Control Warda na każde 3 min gry. W Brązie (mediana meczu 33,0 minuty) wychodzi jeden na 17 min.

## Co z tego wynika dla ciebie

1. **Jeśli grasz support, to tu masz najwięcej do zyskania.** Porównaj swój Vision Score na minutę z medianą swojej rangi. Częste kupowanie Control Wardów to zachowanie, które w naszych danych najwyraźniej odróżnia wyższe rangi od niższych.
2. **Jeśli grasz inną rolę, nie oczekuj od siebie wyniku supporta.** Wynik około 0,70 na minutę jest dla mida typowy. Za to mediana Control Wardów równa zero oznacza, że kupienie choćby jednego na grę wyróżnia cię na tle co najmniej połowy graczy.
3. **Patrz na liczby w kontekście.** Jungler, który stawia mało wardów, ale dużo je niszczy, ma inny profil wizji niż support, który ich dużo stawia. Sam wynik nie mówi, jak dobrze wizja była użyta.

$METHOD_SECTION
""".trimIndent(),
            related = listOf("cs-na-minute-normy-ranga", "jak-czytac-statystyki", "obiektywy-i-makro"),
            ctaLabel = "Sprawdź swój Vision Score",
            ctaRoute = "home"
        ),
        Article(
            slug = "zgony-a-wygrana-dane",
            title = "Ile zgonów to za dużo? Wygrane według liczby zgonów w rankedach",
            description = "Jak liczba zgonów wiąże się z wygraną? Dane z 289 meczów rankingowych EUW, osobno dla każdej roli, z marginesem błędu i uwagą o przyczynach.",
            category = ArticleCategory.DANE,
            updated = "2026-11-29",
            lead = "Każdy wie, że zgony są złe. Mniej oczywiste jest, jak złe i od którego momentu gra zaczyna się przechylać. Sprawdziliśmy w prawdziwych meczach rankingowych z EUW, jaki odsetek graczy wygrywa przy danej liczbie zgonów — dla wszystkich ról razem i osobno.",
            body = """
## Najważniejsze wnioski

- **Przy 0–2 zgonach wygrywa 88,7% graczy, przy 9 lub więcej tylko 27,3%.** Każdy kolejny przedział zgonów obniża szanse.
- **Przy 5–6 zgonach wynik jest bliski rzutowi monetą** (48,0% wygranych, margines błędu ±4,1 p.p.).
- **Mediana to 6–7 zgonów na grę** zależnie od roli, więc typowy gracz kończy mecz w przedziale, w którym wygrywa mniej więcej co drugi (5–6 zgonów) albo rzadziej (7–8).
- **To zależność, a nie dowód przyczyny.** Poniżej wyjaśniamy dlaczego.

## Wygrane według liczby zgonów (wszystkie role)

W każdym wierszu liczymy odsetek graczy, którzy wygrali mecz mając taką liczbę zgonów. Kolumna „margines” to przedział ufności 95%: prawdziwa wartość w całej populacji graczy z dużym prawdopodobieństwem mieści się w przedziale od podanej wartości minus margines do wartości plus margines.

| Zgony w meczu | Wygrane | Margines (±p.p.) | Wpisów |
| 0–2 | 88,7% | 3,7 | 414 |
| 3–4 | 72,1% | 4,7 | 504 |
| 5–6 | 48,0% | 4,1 | 666 |
| 7–8 | 39,4% | 4,4 | 584 |
| 9+ | 27,3% | 3,5 | 722 |

Najostrzejszy spadek jest między przedziałami 3–4 a 5–6 zgonów (24,1 punktu procentowego). Po przejściu przez 5–6 zgonów dalsze spadki są łagodniejsze, ale wciąż wyraźne.

## Według roli

Czy ta sama liczba zgonów oznacza to samo na każdej pozycji? Poniżej odsetek wygranych dla każdej roli. W nawiasie liczba wpisów, bo w niektórych komórkach jest ich niewiele.

| Zgony | Top | Jungle | Mid | ADC | Support |
| 0–2 | 85% (81) | 92% (109) | 85% (81) | 94% (66) | 88% (77) |
| 3–4 | 71% (97) | 70% (110) | 74% (111) | 75% (81) | 76% (105) |
| 5–6 | 52% (137) | 42% (137) | 51% (135) | 54% (127) | 42% (130) |
| 7–8 | 43% (129) | 29% (96) | 41% (113) | 44% (134) | 38% (112) |
| 9+ | 27% (134) | 26% (126) | 23% (138) | 27% (170) | 32% (154) |

Wzór jest taki sam we wszystkich rolach: im więcej zgonów, tym mniej wygranych. Przy 9 lub więcej zgonach wygrywa od 23% do 32% graczy zależnie od roli. Najwyższy wynik ma support (32%), ale różnice między rolami mieszczą się w granicach błędu naszej próbki, więc nie wyciągamy z nich wniosku, że któraś rola „znosi” zgony lepiej.

## Dlaczego to nie znaczy, że zgony powodują porażkę

Zależność idzie w obie strony. Gracz, którego drużyna wygrywa, rzadziej musi ryzykować i zapewne rzadziej jest zabijany, więc część „zgonów w przegranych” to skutek, a nie przyczyna porażki. Z samych liczb nie da się rozdzielić, ile jest jednego, a ile drugiego.

Wniosek praktyczny pozostaje jednak użyteczny. Zgony kosztują czas na mapie, złoto przeciwnika i często obiekt. Jeśli w twoich przegranych meczach regularnie masz 7 lub więcej zgonów, a w wygranych 3–4, to wiesz, które decyzje warto przeanalizować.

## Jak z tego korzystać

1. **Ustal próg dla siebie.** Przy czterech zgonach lub mniej wygrywa nie mniej niż około 72% graczy (w przedziale 3–4 dokładnie tyle, w przedziale 0–2 jeszcze więcej). Jeśli masz średnio 7–8 zgonów, jesteś w przedziale, w którym wygrywa około 39% graczy. To częsty wynik (w niektórych rolach mediana to 7), ale warto traktować go jako obszar do poprawy.
2. **Szukaj zgonów, które niczego nie dały.** Typowe zgony, których da się uniknąć, to wejście bez wizji, pogoń za przeciwnikiem pod jego wieżę i walka bez wsparcia drużyny.
3. **Sprawdź swoje wyniki w profilu.** Sekcja „Analiza śmierci” pokazuje, ile masz zgonów na mecz i ile czasu spędzasz martwy, a „Wskaźnik tiltu” czy po przegranej grasz gorzej.
4. **Nie oceniaj po jednej grze.** Jedna gra z 10 zgonami nic nie znaczy. Liczy się średnia z kilkunastu meczów.

$METHOD_SECTION
""".trimIndent(),
            related = listOf("tilt-i-mentalnosc", "jak-czytac-statystyki", "jak-wspinac-sie-w-rankedach"),
            ctaLabel = "Sprawdź swoje zgony i tilt",
            ctaRoute = "home"
        ),
        Article(
            slug = "obiekty-a-wygrana-dane",
            title = "Smoki, Baron, wieże i pierwsza krew: co naprawdę wiąże się z wygraną",
            description = "Jak często wygrywa drużyna, która pierwsza zabije smoka, zniszczy wieżę albo zdobędzie Barona? Dane z 289 meczów rankingowych EUW z marginesem błędu.",
            category = ArticleCategory.DANE,
            updated = "2026-11-29",
            lead = "Poradniki powtarzają, że trzeba brać smoki i Barona, ale rzadko mówią, ile to naprawdę daje. Policzyliśmy, jak często wygrywa drużyna, która pierwsza zdobyła dany obiekt, i jak zmienia się wynik wraz z liczbą smoków. Ważniejsze od samych liczb jest to, czego z nich nie wolno wyciągać.",
            body = """
## Najważniejsze wnioski

- **Liczba smoków to najczytelniejszy wzór:** drużyna bez smoka wygrywa 6,8% meczów, a drużyna z czterema lub więcej 89,3%.
- **Pierwsza wieża (68%) i pierwszy smok (64%)** wiążą się z wyraźną przewagą, ale przedziały błędu obu wyników się nakładają, więc nie rozstrzygniemy, który z nich jest „ważniejszy”.
- **Pierwsza krew daje niewielką przewagę** (56%), której nasza próbka nie potrafi wyraźnie odróżnić od przypadku: dolna granica przedziału błędu to 50,0%.
- **Baron i inhibitor to w dużej mierze skutek wygrywania**, a nie tylko jego przyczyna. Opisujemy to niżej.

## Wygrana po zdobyciu pierwszego obiektu

W każdym wierszu liczymy drużyny, które jako pierwsze zdobyły dany obiekt, i odsetek z nich, który wygrał mecz. „Margines” to przedział ufności 95% z uwzględnieniem tego, że każda ranga liczy się tak samo.

| Pierwszy w meczu | Wygrane | Margines (p.p.) | Drużyn |
| Pierwsza krew | 56,4% | ±6,4 | 288 |
| Pierwszy Herold | 62,4% | ±6,9 | 234 |
| Pierwszy smok | 64,0% | ±6,1 | 288 |
| Pierwsza wieża | 68,4% | ±5,9 | 288 |
| Pierwszy Baron | 77,7% | ±6,0 | 227 |
| Pierwszy inhibitor | 90,4% | ±4,0 | 247 |

Tabela jest ułożona od najniższego do najwyższego odsetka wygranych. Na samym dole są Baron i inhibitor, czyli obiekty, które pojawiają się najpóźniej w meczu, i to nie przypadek: **drużyna, która niszczy inhibitor lub zabija Barona, zwykle już wygrywa**. Obiekt jest wtedy w dużej mierze skutkiem przewagi, choć sam ją też pogłębia (Baron daje wzmocnienie). Prawdziwą przyczynę można by zbadać tylko śledząc, co działo się w grze przed zdobyciem obiektu, czego ta próbka nie obejmuje.

## Liczba smoków: im więcej, tym lepiej

Tutaj zależność jest najwyraźniejsza, bo smoki zdobywa się w trakcie całej gry. W każdym wierszu liczymy drużyny, które zabiły daną liczbę smoków.

| Zabite smoki | Wygrane | Margines (p.p.) | Drużyn |
| 0 | 6,8% | ±5,9 | 107 |
| 1 | 24,7% | ±8,9 | 106 |
| 2 | 52,2% | ±9,8 | 136 |
| 3 | 70,9% | ±8,6 | 130 |
| 4+ | 89,3% | ±6,5 | 99 |

Drużyny z zerem smoków wygrywają zaledwie 7% meczów, a każdy kolejny smok wiąże się ze wzrostem odsetka wygranych o 18–28 punktów procentowych. Cztery smoki zwykle oznaczają też duszę smoka, czyli duże wzmocnienie na resztę gry (szczegóły zależą od aktualnego patcha), więc wzór może wynikać po części właśnie z niej.

## Baron: uwaga na małą próbkę

| Zabite Barony | Wygrane | Margines (p.p.) | Drużyn |
| 0 | 26,7% | ±5,4 | 315 |
| 1 | 76,6% | ±6,3 | 211 |
| 2+ | 71,9% | ±15,1 | 52 |

Drużyny bez Barona wygrywają 27% meczów, z jednym 77%, a z dwoma lub więcej 72%. Wiersz „2+” ma mało drużyn (52) i wygląda na niższy niż „1”, ale ta różnica mieści się w granicach błędu, więc jej nie interpretujemy.

## Co z tego wynika

1. **Smoki warto traktować poważnie od początku.** W naszych danych każdy kolejny smok wiąże się z wyraźnie wyższym odsetkiem wygranych, a ich liczba narasta przez całą grę, więc to obiekt, do którego drużyna może się zawczasu przygotować.
2. **Nie traktuj pierwszej krwi jako wyroku.** Nasza próbka nie pokazuje, że ma ona duże znaczenie. Gra się nie kończy po pierwszym zabójstwie.
3. **Baron i inhibitor to nagrody za wcześniejszą przewagę.** Najważniejsze pytanie brzmi nie „czy zabić Barona”, tylko „co musi się wydarzyć wcześniej, żeby to było bezpieczne”.
4. **Planuj obiekty wokół okien siły.** Drużyna silniejsza wcześnie powinna zamienić przewagę na smoki i wieże, zanim przeciwnik wejdzie w swoje okno.

$METHOD_SECTION
""".trimIndent(),
            related = listOf("obiektywy-i-makro", "power-spiki-krzywa-sily", "zgony-a-wygrana-dane"),
            ctaLabel = "Sprawdź swoje obiekty w profilu",
            ctaRoute = "home"
        ),
        Article(
            slug = "dlugosc-meczow-i-strona-mapy",
            title = "Jak długo trwają mecze rankingowe i czy strona mapy ma znaczenie?",
            description = "Ile trwa mecz rankingowy w każdej randze i czy niebieska strona wygrywa częściej? Dane z 289 meczów EUW, z opisem ograniczeń próbki.",
            category = ArticleCategory.DANE,
            updated = "2026-11-29",
            lead = "Dwa pytania wracają co chwilę: ile właściwie trwa typowy mecz i czy lepiej grać po niebieskiej stronie. Mamy dane do obu, ale na drugie odpowiedź jest ostrożna: wynik wygląda na korzyść niebieskich, lecz przy naszej wielkości próbki to dokładnie granica tego, co da się odróżnić od przypadku.",
            body = """
## Najważniejsze wnioski

- **Mediana długości meczu to 29,8 minuty**, a środkowe 50% meczów trwa od 25,5 do 33,8 minuty.
- **W Master+ mecze są krótsze** (mediana 26,9 min) niż w Brązie (33,0 min).
- **Niebiescy wygrali 56,4% meczów** (przedział ufności 50,1–62,7%). Dolna granica ledwo przekracza 50%, więc to wynik na granicy istotności: sugeruje możliwą przewagę niebieskiej strony, ale nie rozstrzyga sprawy.

## Ile trwa mecz

| Czas trwania | Udział meczów | Margines (±p.p.) | Meczów |
| do 20 min | 7,2% | 3,3 | 24 |
| 20–25 min | 13,8% | 4,4 | 47 |
| 25–30 min | 30,2% | 5,9 | 89 |
| 30–35 min | 27,6% | 5,7 | 80 |
| 35–40 min | 13,4% | 4,4 | 32 |
| 40+ min | 7,8% | 3,4 | 17 |

Większość gier mieści się między 25 a 35 minutą. Bardzo krótkie mecze (do 20 minut) i bardzo długie (powyżej 40 minut) to po kilka procent wszystkich gier. Remaki i przerwane gry wyłączyliśmy z próbki.

## Długość meczu według rangi

| Ranga | Meczów w próbce | Mediana (min) | Środkowe 50% (min) |
| Brąz | 24 | 33,0 | 27,4–36,7 |
| Srebro | 22 | 31,1 | 26,6–35,9 |
| Złoto | 33 | 30,5 | 26,4–32,4 |
| Platyna | 42 | 30,2 | 25,9–33,3 |
| Szmaragd | 28 | 27,8 | 25,3–32,5 |
| Diament | 50 | 29,2 | 25,5–32,7 |
| Master+ | 90 | 26,9 | 23,0–31,1 |

Ogólny kierunek jest taki, że wyższe rangi kończą gry szybciej. Różnica między Brązem a Master+ to około 6,1 minuty. Pamiętaj jednak, że w niższych rangach mamy mało meczów (24 w Brązie), więc dokładną wartość trzeba traktować ostrożnie.

Dlaczego tak może być? Nasze dane tego nie rozstrzygają. Prawdopodobne wyjaśnienia to szybsze zamykanie gier po zdobyciu przewagi albo częstsze poddawanie się w wyższych rangach, ale to hipotezy, a nie wyniki pomiaru.

## Czy niebieska strona wygrywa częściej?

W naszej próbce niebiescy wygrali 56,4% z 289 meczów. To więcej niż połowa, ale przy takiej liczbie meczów margines błędu wynosi ±6,3 punktu procentowego, czyli prawdziwa wartość może leżeć gdzieś między 50,1% a 62,7%. Dolna granica jest tuż nad 50%, więc nie możemy ani potwierdzić przewagi niebieskich, ani jej wykluczyć. Ta próbka jest zbyt mała na rozstrzygnięcie i przy kolejnej wynik może wrócić bliżej 50%.

| Ranga | Wygrane niebieskich | Margines (±p.p.) | Meczów |
| Brąz | 50% | 20 | 24 |
| Srebro | 64% | 20 | 22 |
| Złoto | 49% | 17 | 33 |
| Platyna | 62% | 15 | 42 |
| Szmaragd | 54% | 19 | 28 |
| Diament | 64% | 13 | 50 |
| Master+ | 53% | 10 | 90 |

Wyniki w poszczególnych rangach skaczą od 49% do 64%, ale przy kilkudziesięciu meczach w grupie taki rozrzut mieści się w tym, czego można się spodziewać po samej losowości. Żadnej z tych różnic nie interpretujemy.

### Co by trzeba było zrobić, żeby odpowiedzieć

Żeby wykryć realną przewagę strony mapy rzędu kilku punktów procentowych, potrzeba tysięcy meczów, a nie kilkuset. Dlatego nie piszemy „niebieska strona jest silniejsza” ani „strona nie ma znaczenia”. Mówimy tylko, że na tej próbce nie umiemy tego stwierdzić.

## Co z tego wynika dla ciebie

1. **Planuj grę na około 30 minut, ale bądź gotowy na odchylenia.** Co czwarty mecz kończy się przed 25,5 min, a co czwarty trwa dłużej niż 33,8 min, więc plan gry powinien obejmować wszystkie fazy.
2. **Nie planuj gry pod stronę mapy.** Nasze dane nie pozwalają wiarygodnie zmierzyć ewentualnej przewagi żadnej ze stron, a draft i plan gry to rzeczy, które możesz realnie kontrolować.
3. **Sprawdź swoje własne gry.** W profilu gracza sekcja „Długość meczu” pokazuje, jak wypadasz w krótkich, średnich i długich grach, a to znacznie bardziej użyteczne niż średnia dla całego serwera.

$METHOD_SECTION
- **Strona mapy:** wynik niebieskich w całej próbce liczymy z wagami rang, a w tabeli rang bez wag, bo każda ranga jest osobną, małą próbką.
""".trimIndent(),
            related = listOf("power-spiki-krzywa-sily", "jak-wygrac-draft", "obiekty-a-wygrana-dane"),
            ctaLabel = "Sprawdź swoje mecze w profilu",
            ctaRoute = "home"
        )
    )
}
