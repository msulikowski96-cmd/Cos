package com.example.data.static

import com.example.model.Article
import com.example.model.ArticleCategory

internal object GuideArticlesPractice {

    val ARTICLES: List<Article> = listOf(
        Article(
            slug = "obiektywy-i-makro",
            title = "Obiektywy i makro w LoL: smoki, Baron, wieże i priorytety na mapie",
            description = "Jak podejmować decyzje makro w League of Legends: które obiektywy brać, kiedy je oddawać, jak przygotować wizję i jak zamieniać zabójstwa w wieże.",
            category = ArticleCategory.MECHANIKA,
            updated = "2026-11-25",
            lead = "Zabójstwa są widowiskowe, ale grę wygrywają wieże, smoki i Baron. Makro to umiejętność zamieniania chwilowej przewagi w trwałą — złoto dla całej drużyny, kontrolę mapy i lepsze warunki do kolejnych walk. Ten poradnik zbiera zasady, które działają niezależnie od patcha.",
            body = """
## Czym jest makro

Mikro to wszystko, co robisz swoją postacią: wymiany, unikanie umiejętności, kombinacje. Makro to decyzje o tym, **gdzie i kiedy** być na mapie.

> Zasada praktyczna: zabójstwo bez obiektywu to połowa wartości. Obiektyw bez zabójstwa — gdy wróg jest daleko — to często najlepsza decyzja w grze.

## Smoki i Baron

- **Smoki:** przygotuj walkę zawczasu (priorytet na dolnej linii i wizja w rzece). Jeśli wróg ma przewagę liczebną, oddaj smoka i weź obiektyw po drugiej stronie mapy.
- **Baron:** opłaca się po wygranej walce albo gdy kluczowi przeciwnicy nie żyją. Próba Barona bez wizji wokół gniazda to najczęstszy powód przegranych wygranych gier. Po wzmocnieniu naciskajcie wspólnie jedną lub dwie linie.

## Wymiana obiektywów i fale stworów

Nie każdą walkę trzeba podejmować. Gdy przeciwnik bierze smoka, zabierzcie wieżę, obiektyw przy Baronie lub dżunglę wroga. Zanim pójdziesz na obiektyw albo do bazy, popchnij falę pod wieżę przeciwnika — wtedy wróg traci złoto i doświadczenie albo musi zostać na linii.

## Wizja przed obiektywem

Wizję stawia się **minutę przed** pojawieniem się smoka lub Barona: wyczyść wrogie wardy i ustaw własne na wejściach do rzeki i gniazda. Drużyna, która kontroluje wizję, decyduje, czy walka w ogóle się odbędzie.
""".trimIndent(),
            related = listOf("power-spiki-krzywa-sily", "role-w-lol", "jak-wspinac-sie-w-rankedach"),
            ctaLabel = "Sprawdź kontrolę obiektywów w swoim profilu",
            ctaRoute = "home"
        ),
        Article(
            slug = "analiza-meczu-na-zywo",
            title = "Jak wykorzystać ekran ładowania: analiza meczu na żywo w 60 sekund",
            description = "Co sprawdzić na ekranie ładowania w League of Legends: rangi i forma przeciwników, ich główne championy, plan składu i warunki zwycięstwa obu drużyn.",
            category = ArticleCategory.NARZEDZIA,
            updated = "2026-11-25",
            lead = "Ekran ładowania trwa zwykle około minuty. Większość graczy po prostu czeka, ale ta minuta to idealny moment, żeby zrozumieć, z kim grasz i jak twoja drużyna powinna wygrać. Oto prosta lista rzeczy do sprawdzenia, zanim pojawisz się na Summoner's Rift.",
            body = """
## 5 kroków w 60 sekund

1. **Oceń przeciwnika z linii:** sprawdź liczbę gier i mistrzostwo na championie. Setki gier to sygnał do ostrożnej gry na pierwszych poziomach; pierwszy raz na postaci to okazja do karania błędów.
2. **Znajdź junglera przeciwnika:** wczesny ganker wymaga warda w rzece już około 3. minuty; farmiący jungler daje więcej swobody na linii.
3. **Sprawdź plan obu składów:** porównaj style (teamfight, dive, poke, ochrona carry, pick, split push) w analizatorze draftu.
4. **Ustal warunek zwycięstwa (win condition):** jedno konkretne zdanie dla drużyny (np. „gramy pod bota do dwóch przedmiotów”).
5. **Zapamiętaj 1–2 główne zagrożenia:** kogo CC albo obrażenia musisz szanować w każdej walce.

> Napisz warunek zwycięstwa na czacie drużyny w pierwszej minucie gry. Jedna konkretna wiadomość daje więcej niż dziesięć komentarzy po przegranej walce.

## Jak zrobić to w Nexus Draft

Wpisz swój Riot ID na ekranie głównym lub w Analizatorze Draftu — aplikacja wykryje trwający mecz od ekranu ładowania, wczyta oba składy, oceni procentową przewagę rang i wyliczy krzywą siły oraz zagrożenia.
""".trimIndent(),
            related = listOf("power-spiki-krzywa-sily", "kompozycje-druzyn", "jak-wygrac-draft"),
            ctaLabel = "Wczytaj swój mecz na żywo",
            ctaRoute = "draft"
        ),
        Article(
            slug = "jak-wspinac-sie-w-rankedach",
            title = "Jak wspinać się w rankedach LoL: 12 nawyków, które dają LP",
            description = "Praktyczne nawyki, które pomagają awansować w League of Legends: mała pula championów, farma, wizja, mniej zgonów, analiza powtórek i rozsądne sesje.",
            category = ArticleCategory.PODSTAWY,
            updated = "2026-11-25",
            lead = "Awans w rankingu rzadko wynika z jednej wielkiej zmiany. Zwykle to suma małych nawyków, które w każdej grze dają odrobinę przewagi. Poniżej zebraliśmy dwanaście z nich — od wyboru championów, przez fazę linii, po to, jak organizować własne sesje gry.",
            body = """
## Wybór championów i przygotowanie

1. **Graj małą pulą (2–3 championów)** na główną rolę — szybciej opanujesz matchupy i power spiki.
2. **Miej jedną rolę główną i jedną zapasową** — na wypadek autofilla.
3. **Sprawdź przeciwników przed grą** — na ekranie ładowania zobacz główne zagrożenia.

## Faza linii

4. **Farma to podstawa** — regularne CS bez ryzyka śmierci buduje stałą przewagę złota.
5. **Mniej zgonów, więcej wpływu** — unikaj gonienia bez wizji i ryzykownych walk 1v2.
6. **Patrz na minimapę co kilka sekund** — zerknij na mapę po każdym zabitym stworze.

## Środek i koniec gry

7. **Zamieniaj przewagę w obiektywy** — po wygranej walce pytaj „wieża, smok czy dżungla wroga?”.
8. **Wizja to obowiązek każdego** — Control Ward przy powrocie do bazy ratuje całą drużynę.
9. **Graj według planu składu** — nie wymuszaj walk w 15. minucie składem nastawionym na late game.

## Poza grą

10. **Analizuj przegrane** — przejrzyj własne zgony z 2–3 przegranych meczów w tygodniu.
11. **Pracuj nad jedną rzeczą naraz** — wybierz jeden konkretny wskaźnik na 10 kolejnych gier.
12. **Kontroluj sesje** — ustal limit porażek z rzędu i rób przerwy.

> Najszybciej awansują nie ci, którzy grają najwięcej, tylko ci, którzy najszybciej uczą się na własnych błędach.
""".trimIndent(),
            related = listOf("jak-czytac-statystyki", "tilt-i-mentalnosc", "obiektywy-i-makro"),
            ctaLabel = "Sprawdź, nad czym pracować",
            ctaRoute = "home"
        ),
        Article(
            slug = "role-w-lol",
            title = "Role w League of Legends: obowiązki topa, junglera, mida, ADC i supporta",
            description = "Co należy do każdej roli w LoL na każdym etapie gry: top, jungle, mid, ADC i support. Zadania, typowe statystyki i najczęstsze błędy na każdej pozycji.",
            category = ArticleCategory.PODSTAWY,
            updated = "2026-11-25",
            lead = "Pięć ról w League of Legends to pięć zupełnie różnych zestawów obowiązków. Zrozumienie, czego drużyna oczekuje od każdej pozycji, pomaga grać lepiej na własnej roli i lepiej współpracować z resztą zespołu — także wtedy, gdy trafisz na pozycję, której zwykle nie grasz.",
            body = """
## Górna linia (top)
- **Wczesna gra:** wygrać lub bezpiecznie przetrwać linię, kontrolować falę stworów i uważać na ganki.
- **Środek/późna gra:** presja bocznej linii lub rola frontline w walkach drużynowych.
- **Typowy błąd:** walka o linię za wszelką cenę przy braku informacji o junglerze wroga.

## Dżungla (jungle)
- **Wczesna gra:** efektywne obozy, ganki na liniach z priorytetem i pierwsze obiektywy.
- **Środek/późna gra:** kontrola smoków i Barona, wizja we wrogiej dżungli i łapanie celów.
- **Typowy błąd:** pomaganie mocno przegranym liniom zamiast tym, które mogą zamienić przewagę na obiektyw.

## Środkowa linia (mid)
- **Wczesna gra:** szybkie czyszczenie fal i priorytet do wyjścia na rzekę przed przeciwnikiem.
- **Środek/późna gra:** rotacje z junglerem oraz główne źródło obrażeń magicznych lub presja na tylną linię.
- **Typowy błąd:** zostawanie na linii podczas walk o pierwsze obiektywy.

## Dolna linia — ADC
- **Wczesna gra:** maksymalizacja CS i bezpieczne skalowanie do pierwszych przedmiotów.
- **Środek/późna gra:** niszczenie wież i bezpieczne pozycjonowanie — atakuj najbliższy bezpieczny cel.
- **Typowy błąd:** samotne pchanie bocznej linii bez wizji w późnej fazie gry.

## Support
- **Wczesna gra:** wspieranie ADC na linii, kontrola rzeki i reagowanie na rotacje junglera.
- **Środek/późna gra:** przygotowanie wizji minutę przed smokiem/Baronem i ochrona carry lub inicjacja.
- **Typowy błąd:** przyklejenie się do ADC przez całą grę bez budowania wizji na mapie.

## Statystyki różnią się zależnie od roli

Mediany z naszych danych (289 meczów rankingowych EUW, wszystkie rangi razem):

| Rola | KP | CS/min | Vision Score/min | Zgony na grę |
| Top | 33% | 6,78 | 0,78 | 6 |
| Jungle | 49% | 6,75 | 0,86 | 6 |
| Mid | 44% | 6,82 | 0,70 | 6 |
| ADC | 47% | 7,22 | 0,64 | 7 |
| Support | 55% | 1,11 | 2,40 | 6 |
""".trimIndent(),
            related = listOf("jak-wygrac-draft", "jak-czytac-statystyki", "obiektywy-i-makro"),
            ctaLabel = "Ułóż skład z podziałem na role",
            ctaRoute = "draft"
        ),
        Article(
            slug = "tilt-i-mentalnosc",
            title = "Tilt w League of Legends: jak go rozpoznać i przestać przegrywać serie",
            description = "Czym jest tilt w LoL, jak rozpoznać go w swoich statystykach i jakie proste zasady pomagają przerwać serię porażek. Praktyczne nawyki dla graczy rankingowych.",
            category = ArticleCategory.PODSTAWY,
            updated = "2026-11-25",
            lead = "Prawie każdy gracz rankingowy zna ten scenariusz: jedna pechowa porażka, potem druga, a po kilku godzinach okazuje się, że stracony jest cały tydzień pracy nad rangą. Tilt to nie brak umiejętności, tylko stan, w którym emocje zaczynają podejmować decyzje za ciebie. Da się go zauważyć — także w liczbach.",
            body = """
## Czym jest tilt i jak go rozpoznać

Tilt to spadek jakości decyzji pod wpływem frustracji: podejmujesz zbędne ryzyko, klikasz kolejną grę natychmiast „żeby się odegrać”, wyciszasz czat za późno, przestajesz kupować Control Wardy, a liczba zgonów rośnie.

> Jeśli twój procent wygranych po porażce jest wyraźnie niższy niż po wygranej, najprostsza poprawa wyniku nie wymaga żadnego treningu: wystarczy zrobić przerwę po przegranej.

## Zasady, które przerywają serie porażek

1. **Limit porażek:** po dwóch przegranych z rzędu kończysz rankedy na dany dzień.
2. **Przerwa między grami:** 5–10 minut oddechu bez kolejki.
3. **Wyciszony czat wszystkich graczy:** pingi wystarczą do komunikacji.
4. **Jeden cel procesowy na grę:** np. „najwyżej 5 zgonów” lub „Control Ward przy każdym powrocie”.
5. **Analiza po sesji, nie w trakcie:** sprawdź wskaźnik tiltu i analizę śmierci w Nexus Draft następnego dnia.
""".trimIndent(),
            related = listOf("jak-wspinac-sie-w-rankedach", "jak-czytac-statystyki", "role-w-lol"),
            ctaLabel = "Sprawdź swój wskaźnik tiltu",
            ctaRoute = "home"
        ),
        Article(
            slug = "slownik-lol",
            title = "Słownik League of Legends: najważniejsze pojęcia od A do Z",
            description = "Ponad 50 pojęć z League of Legends wyjaśnionych po polsku: od ADC, backdoora i blind picka po zoning, wave management i win condition.",
            category = ArticleCategory.PODSTAWY,
            updated = "2026-11-25",
            lead = "Społeczność League of Legends mówi własnym językiem, w którym polskie słowa mieszają się z angielskimi skrótami. Ten słownik zbiera pojęcia, które najczęściej pojawiają się w grze, na czacie i w naszych analizach — z krótkim wyjaśnieniem, co oznaczają w praktyce.",
            body = """
## A–C
- **ADC (AD Carry)** — strzelec z dolnej linii, główne źródło stałych obrażeń fizycznych.
- **Aggro** — przyciągnięcie uwagi wieży lub stworów.
- **All-in** — pełne wejście w walkę ze wszystkimi umiejętnościami, bez planu wycofania.
- **AoE (Area of Effect)** — umiejętność działająca na obszarze, trafiająca kilka celów.
- **Autofill** — przydzielenie roli, której nie wybrałeś w kolejce.
- **Backdoor** — niszczenie budynków bez obecności własnych stworów.
- **Blind pick** — wybór championa, zanim zobaczysz przeciwnika z linii.
- **Carry** — gracz lub champion, od którego obrażeń zależy wygrana drużyny.
- **CC (Crowd Control)** — kontrola tłumu: ogłuszenia, spowolnienia, podrzucenia, uciszenia.
- **Counterpick** — wybór championa, który ma przewagę nad konkretnym przeciwnikiem.
- **CS (Creep Score)** — liczba zabitych stworów i potworów, miara farmienia.

## D–I
- **Dive** — atak na przeciwnika pod jego wieżą albo wejście na tylną linię wroga.
- **Disengage** — umiejętność przerwania walki lub ucieczki z niej całą drużyną.
- **Draft** — faza banów i wyborów championów przed grą.
- **Engage** — rozpoczęcie walki, zwykle umiejętnością z kontrolą tłumu.
- **Facecheck** — wejście do krzaków bez wizji, żeby sprawdzić, czy ktoś tam jest.
- **Flex pick** — champion, który może zagrać na kilku liniach.
- **Frontline** — postacie stojące z przodu i przyjmujące obrażenia.
- **Gank** — akcja junglera na linii, żeby zaskoczyć przeciwnika przewagą liczebną.
- **Invade** — wejście do dżungli przeciwnika, żeby kraść obozy lub zaskoczyć junglera.

## J–P
- **Kite** — atakowanie przeciwnika i jednoczesne wycofywanie się, żeby utrzymać dystans.
- **KDA** — stosunek (Zabójstwa + Asysty) do Zgonów.
- **KP (Kill Participation)** — procentowy udział w zabójstwach drużyny.
- **Macro** — decyzje dotyczące mapy, obiektywów i rotacji.
- **Micro** — mechaniczne sterowanie postacią: wymiany, uniki, kombinacje.
- **Peel** — ochrona sojusznika przed atakującymi go przeciwnikami.
- **Poke** — zadawanie obrażeń z dystansu przed wejściem w pełną walkę.
- **Power spike** — moment wyraźnego skoku siły postaci.

## R–Z
- **Roam / Rotacja** — opuszczenie linii, żeby pomóc drużynie na innej części mapy.
- **Scaling** — tempo, w jakim postać rośnie w siłę z poziomem i przedmiotami.
- **Snowball** — zamienianie małej przewagi w coraz większą.
- **Split push** — samotne naciskanie bocznej linii, żeby wymusić reakcję przeciwnika.
- **Tilt** — spadek jakości decyzji pod wpływem frustracji.
- **Vision Score** — miara postawionych i zniszczonych wardów oraz informacji na mapie.
- **Wave management** — kontrolowanie miejsca spotkania fal stworów.
- **Win condition** — warunek zwycięstwa całej drużyny.
- **Zoning** — odcinanie przeciwnika od stworów lub obiektywu groźbą ataku.
""".trimIndent(),
            related = listOf("jak-wygrac-draft", "role-w-lol", "jak-czytac-statystyki"),
            ctaLabel = "Otwórz analizator draftu",
            ctaRoute = "draft"
        )
    )
}
