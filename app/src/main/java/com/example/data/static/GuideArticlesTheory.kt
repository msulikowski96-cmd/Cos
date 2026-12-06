package com.example.data.static

import com.example.model.Article
import com.example.model.ArticleCategory

internal object GuideArticlesTheory {

    val ARTICLES: List<Article> = listOf(
        Article(
            slug = "jak-czytac-statystyki",
            title = "Jak czytać statystyki gracza LoL: KDA, CS/min, KP, wizja i obrażenia",
            description = "Co naprawdę mówią KDA, CS na minutę, udział w zabójstwach, Vision Score i udział w obrażeniach. Normy dla ról i rang oraz typowe pułapki w interpretacji.",
            category = ArticleCategory.PODSTAWY,
            updated = "2026-11-25",
            lead = "Statystyki to lustro, w którym widać nawyki niewidoczne w trakcie gry. Problem w tym, że pojedyncza liczba bez kontekstu łatwo wprowadza w błąd. Ten poradnik wyjaśnia, co oznaczają najważniejsze wskaźniki, jakie wartości są typowe dla poszczególnych ról i jak wyciągać z nich wnioski, które faktycznie pomagają wygrywać.",
            body = """
## Zasada pierwsza: patrz na trendy, nie na jedną grę

Jedna gra to za mało, żeby cokolwiek ocenić. Zła seria przeciwników, przegrana linia przez błąd sojusznika albo bardzo krótki mecz potrafią zniekształcić każdy wskaźnik. Dlatego profil w Nexus Draft liczy średnie z ostatnich meczów rankingowych i porównuje je z typowymi wartościami dla twojej rangi. Wnioski mają sens dopiero przy kilkunastu grach.

## KDA — zabójstwa, zgony i asysty

KDA to stosunek sumy zabójstw i asyst do liczby zgonów (przy zerze zgonów liczymy tak, jakby był jeden). Wartości różnią się między rolami, więc porównuj się z własną. W naszych danych z rankedów EUW mediana KDA wynosi:

| Rola | Mediana KDA | Górna ćwiartka od |
| Top | 1,67 | 3,00 |
| Jungle | 2,67 | 4,77 |
| Mid | 2,13 | 4,00 |
| ADC | 2,12 | 3,60 |
| Support | 2,71 | 4,33 |

Wynik około 3 jest więc dobry w każdej roli, a w topie to już górna ćwiartka graczy.

- **Supporty i junglerzy** naturalnie mają więcej asyst, więc ich KDA bywa wyższe.
- **Toplanerzy grający tanki** mogą mieć niskie KDA i nadal świetnie wykonywać swoje zadanie.
- **Bardzo wysokie KDA przy niskim udziale w zabójstwach** często oznacza zbyt pasywną grę: unikasz ryzyka, ale nie pomagasz drużynie.

Ważniejsza od samego KDA jest liczba zgonów. Mediana to 6–7 zgonów na grę, a przy 9 lub więcej wygrywa tylko 27% graczy. Szczegóły w artykule o zgonach a wygranej.

## CS/min — efektywność farmienia

CS (creep score) to liczba zabitych stworów i potworów. Na minutę gry pokazuje, jak dobrze zbierasz złoto bez walki. Wartości z naszych danych (mediana i środkowe 50% graczy):

| Rola | Mediana CS/min | Typowy zakres |
| Top | 6,78 | 5,91–7,67 |
| Jungle | 6,75 | 5,99–7,52 |
| Mid | 6,82 | 5,99–7,73 |
| ADC | 7,22 | 6,30–8,06 |
| Support | 1,11 | 0,82–1,53 |

Jeden dodatkowy CS na minutę to 25 stworów więcej w 25-minutowej grze. Support ma z założenia niski wynik (mediana 1,1), więc dla niego ten wskaźnik nie jest miarą gry.

## KP — udział w zabójstwach

KP (kill participation) mówi, w ilu procentach zabójstw drużyny brałeś udział: liczymy zabójstwa plus asysty i dzielimy przez wszystkie zabójstwa drużyny. Typowe wartości są niższe, niż się często sądzi:

| Rola | Mediana KP | Górna ćwiartka od |
| Top | 33% | 44% |
| Jungle | 49% | 59% |
| Mid | 44% | 54% |
| ADC | 47% | 57% |
| Support | 55% | 64% |

Jungler i support mają najwyższy udział, bo są najbliżej akcji, a toplaner najniższy, bo spędza więcej czasu sam na bocznej linii. Niski KP nie zawsze jest błędem — gracz naciskający boczną linię i zabierający wieże może mieć niski udział w zabójstwach i jednocześnie wygrywać mecze.

## Udział w obrażeniach

Ten wskaźnik pokazuje, jaki procent obrażeń drużyny zadanych championom pochodzi od ciebie. W naszych danych mediana to 22,8% na midzie, 22,9% na dole, 21,2% w topie, 18,5% w jungli i 10,7% u supporta. Środkowe 50% strzelców mieści się między 17% a 28%. Jeśli grasz carry i masz wyraźnie mniej, to warto sprawdzić, czy giniesz przed walką albo stoisz za daleko od niej.

## Vision Score — kontrola wizji

Vision Score łączy postawione wardy, zniszczone wardy przeciwnika i czas, przez jaki twoja wizja dawała drużynie informacje. W naszych danych mediana na minutę to 0,64–0,86 dla ról poza supportem i 2,40 dla supporta, który odpowiada za większość wizji. Popularna reguła „wynik równy długości gry” (1,0 na minutę) to więc cel ambitny, a nie typowy wynik.

## Wskaźniki, które liczy Nexus Draft

- **Ocena gracza od A do F** — zbiorczy wynik z kilkunastu wskaźników ważonych zależnie od roli.
- **Porównanie z rangą** — o ile twoje KDA, CS/min (u supportów wizja na minutę), obrażenia na minutę, KP i liczba śmierci odbiegają od średniej graczy twojej roli i twojej rangi (z 289 prawdziwych meczów rankingowych z EUW).
- **Wskaźnik tiltu** — czy po przegranej twoje wyniki w kolejnych grach wyraźnie spadają.
- **Comeback i snowball** — jak często wygrywasz gry, w których przegrywałeś wczesną fazę, i jak często zamieniasz przewagę w wygraną.
- **Krzywa mocy** — w której fazie gry (krótkie, średnie, długie mecze) radzisz sobie najlepiej.
- **Warunki zwycięstwa** — które statystyki najbardziej różnią się między twoimi wygranymi a przegranymi.

> Najcenniejszy wniosek to zwykle ten z „warunków zwycięstwa”. Jeśli w wygranych masz średnio 3 zgony, a w przegranych 8, wiesz dokładnie, nad czym pracować — i nie jest to mechanika, tylko decyzje.

## Typowe pułapki

1. **Porównywanie się z innymi rolami.** Support z KDA 4 i ADC z KDA 4 to zupełnie inne gry.
2. **Ocena po wyniku jednego meczu.** Zawsze patrz na średnie z wielu gier.
3. **Pogoń za jedną liczbą.** Sztuczne podbijanie KDA przez unikanie walk kończy się przegranymi meczami.
4. **Ignorowanie długości gry.** W bardzo krótkich meczach CS/min i Vision Score są zaniżone.
""".trimIndent(),
            related = listOf("jak-wspinac-sie-w-rankedach", "tilt-i-mentalnosc", "role-w-lol"),
            ctaLabel = "Sprawdź swoje statystyki",
            ctaRoute = "home"
        ),
        Article(
            slug = "jak-dziala-nexus-draft",
            title = "Jak działa Nexus Draft: metodologia oceny draftu i statystyk",
            description = "Skąd biorą się oceny składów, szansa na wygraną, krzywa siły i wskaźniki w profilu gracza. Opis danych, algorytmów i ich ograniczeń.",
            category = ArticleCategory.NARZEDZIA,
            updated = "2026-11-25",
            lead = "Liczby mają sens tylko wtedy, gdy wiadomo, skąd się wzięły. Na tej stronie opisujemy, jak Nexus Draft ocenia składy, jak liczy szansę na wygraną z samego draftu i jak powstają wskaźniki w profilu gracza — razem z tym, czego te liczby nie mówią.",
            body = """
## Źródła danych

Nexus Draft korzysta wyłącznie z publicznie dostępnych danych udostępnianych przez oficjalne API Riot Games: informacji o koncie, rangach, mistrzostwie championów, historii meczów i trwających grach. Lista championów i ich podstawowe dane pochodzą z Data Dragon, oficjalnej bazy danych gry, i są aktualizowane po każdym patchu.

## Ocena championów

Podstawą analizatora draftu jest własna baza ocen championów. Każda postać ma oceny w skali od 0 do 3 w dziesięciu cechach:

| Cecha | Co opisuje |
| Wczesna gra | siła mniej więcej do 14. minuty |
| Środek gry | siła między 14. a 25. minutą |
| Późna gra | siła po 25. minucie |
| Engage | zdolność rozpoczynania walk |
| Peel | ochrona sojuszników i odpychanie wroga |
| Kontrola tłumu | ogłuszenia, spowolnienia, podrzucenia |
| Poke | obrażenia zadawane z dystansu przed walką |
| Frontline | wytrzymałość i zdolność przyjmowania obrażeń |
| Mobilność | doskoki, przyspieszenia, ucieczki |
| Split push | presja na bocznych liniach |

Oprócz tego każdy champion ma przypisane role i rodzaj obrażeń (fizyczne, magiczne lub mieszane). Nowi championowie dostają oceny wyliczone automatycznie z oficjalnych tagów.

## Ocena składu

Dla każdej drużyny sumujemy cechy championów i porównujemy je z poziomem, którego potrzebuje typowy, zbalansowany skład. Ocena składu (w skali od 10 do 96) uwzględnia między innymi:

- **frontline** — czy ktoś przyjmie obrażenia,
- **engage i kontrolę tłumu** — czy drużyna potrafi zacząć walkę i ją wygrać,
- **peel** — czy carry ma ochronę,
- **zróżnicowanie obrażeń** — czy przeciwnik nie zablokuje większości obrażeń jednym rodzajem odporności,
- **siłę w fazach gry** — czy skład ma wyraźne okno przewagi,
- **tożsamość** — jak wyraźnie skład pasuje do jednego z sześciu archetypów: teamfight, dive, poke, ochrona carry, łapanie i split push.

## Szansa na wygraną z samego draftu

Szansa na wygraną to porównanie ocen obu składów z uwzględnieniem bezpośrednich zależności między nimi — na przykład silnej inicjacji przeciwko drużynie bez ochrony albo split pusha przeciwko składowi, który wolno reaguje na bocznych liniach. Różnicę przeliczamy na procent funkcją logistyczną i celowo ograniczamy wynik do przedziału **25–75%**.

> Ograniczenie jest zamierzone. Draft daje przewagę, ale nie rozstrzyga meczu. Umiejętności graczy, forma danego dnia i decyzje w trakcie gry mają większy wpływ niż sam wybór championów.

## Krzywa siły i podpowiedzi championów

Krzywa siły pokazuje względną moc obu drużyn od pierwszej do 40. minuty, wyznaczając okna siły i plan gry na wczesną, środkową i późną fazę. Przy wolnym miejscu w składzie analizator sprawdza, jak każdy dostępny champion zmieniłby ocenę twojej drużyny, uwzględniając rolę, brakujące cechy, rodzaj obrażeń i twoją pulę mistrzostw.

## Wskaźniki w profilu gracza i AI

Profil gracza analizuje ostatnie mecze rankingowe i porównuje je z normami z 289 meczów rankingowych z EUW. Szacunek rangi jest orientacyjny (testowany na 28 historiach poza próbką uczącą — mieścił się w granicach jednej rangi w ok. 2 na 3 przypadki). Raport AI i trener draftu korzystają z modelu Gemini, któremu przekazujemy wyłącznie policzone wcześniej statystyki i opis składów.

## Ograniczenia

- Oceny championów są uogólnieniem i zależą od patcha oraz umiejętności gracza.
- Profil opiera się na ograniczonej liczbie ostatnich meczów.
- Mecze na żywo są widoczne dopiero od ekranu ładowania.
""".trimIndent(),
            related = listOf("kompozycje-druzyn", "power-spiki-krzywa-sily", "jak-czytac-statystyki"),
            ctaLabel = "Wypróbuj analizator draftu",
            ctaRoute = "draft"
        ),
        Article(
            slug = "jak-wygrac-draft",
            title = "Jak wygrać draft w League of Legends — kompletny poradnik",
            description = "Bany, kolejność picków, blind pick, counterpick i flex. Praktyczny poradnik draftu w LoL: jak ułożyć skład, który wygrywa grę jeszcze przed ekranem ładowania.",
            category = ArticleCategory.DRAFT,
            updated = "2026-11-25",
            lead = "Draft to jedyna część meczu, w której wszyscy gracze mają dokładnie tyle samo czasu i tyle samo informacji. Dobrze ułożony skład nie wygra gry za ciebie, ale źle ułożony potrafi ją przegrać, zanim ktokolwiek kupi pierwszy przedmiot. Ten poradnik pokazuje, jak myśleć o wyborze championów krok po kroku — od banów po ostatni pick.",
            body = """
## Czym właściwie jest draft

W trybie rankingowym obie drużyny na zmianę banują i wybierają championów w schemacie 1–2–2–2–2–1. Każdy pick jest odpowiedzią na to, co już widać na ekranie, i jednocześnie informacją dla przeciwnika. Najczęstszy błąd w solo kolejce to traktowanie draftu jak pięciu osobnych decyzji zamiast budowy jednego planu gry.

## Bany: usuń problem, a nie ulubionego championa wroga

- **Ban bezpieczeństwa** — champion wyjątkowo silny w obecnym patchu i trudny do skontrowania niezależnie od składu.
- **Ban celowany** — champion, którego przeciwnik gra bardzo dużo i bardzo dobrze (setki gier w profilu dają większą wartość niż ban „meta”).
- **Ban pod własny plan** — usuwasz postać, która niszczy to, co chcesz zagrać (np. zabójcę przeciwko składowi wokół hiper-carry).

## Pierwsze picki: siła i elastyczność

Pierwszy wybór nie zna jeszcze składu przeciwnika, dlatego powinien być bezpieczny, trudny do skontrowania i elastyczny — najlepiej sprawdza się **flex pick**, który może zagrać na więcej niż jednej linii. Gracz z wąską pulą powinien wybrać wcześniej, gracz z szeroką pulą może poczekać.

## Środek draftu: buduj tożsamość składu

1. **Kto rozpoczyna walki?** Drużyna bez inicjacji musi czekać, aż wróg popełni błąd.
2. **Kto stoi z przodu?** Bez frontline obrażenia przeciwnika trafiają od razu w waszych carry.
3. **Czy obrażenia są zróżnicowane?** Jednolity profil AD pozwala przeciwnikom tanio złożyć pancerz.
4. **Kiedy jesteście najsilniejsi?** Mieszanie postaci bardzo wczesnych i bardzo późnych odbiera wyraźne okno przewagi.

## Counterpick i ostatni pick

> Counterpick daje przewagę tylko wtedy, gdy umiesz grać wybraną postać. Champion „na papierze” lepszy, ale zagrany pierwszy raz, prawie zawsze przegrywa z dobrze opanowanym championem z twojej puli.

Ostatnia osoba w drafcie powinna wybrać jedną najważniejszą brakującą rzecz (inicjację, ochronę carry albo obrażenia magiczne), zamiast próbować łatać wszystko naraz.

## Typowe błędy w solo kolejce

- **Pięciu carry bez tanka** — brak frontline kończy się porażką, gdy wróg wejdzie pierwszy.
- **Brak spójnego okna mocy** — ani przewagi na starcie, ani skalowania na koniec.
- **Dodge z powodu jednego słabszego picku** — różnica w drafcie to przewaga procentowa (zwykle kilka–kilkanaście punktów), nie wyrok.
""".trimIndent(),
            related = listOf("kompozycje-druzyn", "counterpick-i-matchupy", "power-spiki-krzywa-sily"),
            ctaLabel = "Przeanalizuj swój draft",
            ctaRoute = "draft"
        ),
        Article(
            slug = "kompozycje-druzyn",
            title = "Kompozycje drużyn w LoL: teamfight, dive, poke, pick, split push i ochrona carry",
            description = "Sześć głównych typów kompozycji w League of Legends: jak wygrywają, czego potrzebują w drafcie i jak grać przeciwko nim. Z przykładami i planem gry.",
            category = ArticleCategory.DRAFT,
            updated = "2026-11-25",
            lead = "Każdy skład w League of Legends ma jakiś pomysł na wygraną, nawet jeśli gracze nie wypowiadają go na głos. Znajomość typowych kompozycji pozwala szybciej zrozumieć, co chce zrobić twoja drużyna, czego boi się przeciwnik i jakie decyzje na mapie mają sens.",
            body = """
## Po co znać typy kompozycji

Kompozycja opisuje, jak drużyna najchętniej walczy. Większość składów łączy dwa style, ale warto umieć wskazać styl dominujący, bo od niego zależy, gdzie i kiedy szukać walki. W analizatorze Nexus Draft każdy skład oceniamy w sześciu poniższych archetypach.

## Teamfight 5 na 5

Skład oparty na długich walkach całą drużyną przy smoku lub Baronie, z silną inicjacją, kontrolą tłumu i obrażeniami obszarowymi.
- **Czego potrzebuje:** 1–2 frontlinerów, inicjatora i carry z AoE.
- **Jak z nim grać:** unikać walki w zwartej grupie, rozdzielać mapę i łapać pojedynczych graczy.

## Dive

Wspólne, szybkie wejście mobilnych championów na tylną linię przeciwnika we wczesnej i środkowej fazie gry.
- **Czego potrzebuje:** mobilności, pewnego CC i wytrzymałości na wejściu pod wieżę.
- **Jak z nim grać:** trzymać się blisko carry, zostawiać CC na wchodzących i nie walczyć na otwartym terenie.

## Poke i oblężenie

Obijanie przeciwnika z dystansu przed walką o wieże i obiektywy. Walka następuje dopiero wtedy, gdy wrogowie mają połowę zdrowia.
- **Czego potrzebuje:** kilku championów z dużym zasięgiem i co najmniej jednej umiejętności odpychającej (disengage).
- **Jak z nim grać:** wchodzić szybko i zdecydowanie — każda sekunda czekania to darmowe obrażenia dla wroga.

## Ochrona carry

Cała drużyna gra wokół jednego hiper-carry, który wygrywa walki w późnej fazie gry.
- **Czego potrzebuje:** supportu i frontline z tarczami, leczeniem lub odepchnięciem (peel).
- **Jak z nim grać:** grać agresywnie na starcie i flankować w walkach z boku lub z tyłu.

## Łapanie (pick)

Polowanie na pojedynczych graczy w dżungli lub na bocznych liniach, zamieniające każdy pick na darmowy obiektyw.
- **Czego potrzebuje:** pewnego CC z dystansu/zaskoczenia, mobilności i dobrej kontroli wizji.
- **Jak z nim grać:** poruszać się w grupach i nie sprawdzać krzaków bez wizji (facecheck).

## Split push

Jedna silna w pojedynkach 1v1 postać naciska boczną linię, gdy reszta drużyny broni wież lub gra na czas.
- **Czego potrzebuje:** duelisty szybko niszczącego wieże oraz czwórki z dobrym czyszczeniem fal.
- **Jak z nim grać:** wymuszać walki 5v4, gdy splitpusher jest daleko, albo wysyłać na niego dwie osoby.

> Najlepsze składy mają jeden wyraźny styl i jeden styl zapasowy. Drużyna, która jest „trochę dive, trochę poke, trochę split”, zwykle nie wie, co zrobić, gdy pierwszy plan zawiedzie.
""".trimIndent(),
            related = listOf("jak-wygrac-draft", "power-spiki-krzywa-sily", "obiektywy-i-makro"),
            ctaLabel = "Sprawdź kompozycję swojej drużyny",
            ctaRoute = "draft"
        ),
        Article(
            slug = "counterpick-i-matchupy",
            title = "Counterpick i matchupy w LoL: jak wybierać championa pod przeciwnika",
            description = "Jak działa counterpick w League of Legends, kiedy się opłaca, a kiedy lepiej zostać przy swoim championie. Matchupy na linii, zasięg, all-in, sustain i pula championów.",
            category = ArticleCategory.DRAFT,
            updated = "2026-11-25",
            lead = "Counterpick to wybór championa, który ma przewagę nad konkretnym przeciwnikiem. W teorii daje łatwiejszą linię, w praktyce często kończy się porażką, bo gracz wybiera postać, której nie zna. Poniżej wyjaśniamy, skąd biorą się przewagi w matchupach i jak z nich rozsądnie korzystać.",
            body = """
## Skąd bierze się przewaga w matchupie

- **Zasięg ataku i umiejętności** — większy zasięg pozwala obijać wroga przed podejściem do fali.
- **Siła all-in vs krótkie wymiany** — kto narzuci swój rodzaj walki, wygrywa linię.
- **Regeneracja (sustain)** — leczenie i tarcze pozwalają zneutralizować poke.
- **Mobilność i ucieczki** — ułatwiają karanie błędów ustawienia i przetrwanie ganków.
- **Power spiki** — momenty skoku siły na poziomach 1–3, poziomie 6 lub po pierwszym przedmiocie.

## Rodzaje counterpicków

1. **Counter mechaniczny** — postać wygrywa wymiany wprost (zasięg lub umiejętność neutralizująca kluczowy czar wroga).
2. **Counter strategiczny** — nie musi wygrać linii, ale odbiera przeciwnikowi jego plan (np. szybkie czyszczenie fal i rotacje przeciwko splitpusherowi).
3. **Counter do składu** — odpowiedź na cały wrogi skład (np. silny peel przeciwko trzem zabójcom) zamiast gry pod jednego rywala z linii.

## Kiedy counterpick się nie opłaca

> Champion, którego znasz, jest prawie zawsze lepszy od championa, który „wygrywa matchup na papierze”, ale grasz go pierwszy raz w rankedzie.

Odpuść counterpick, gdy nie znasz cooldownów i zasięgów wybranej postaci, psujesz tym profil obrażeń drużyny albo wróg ma elastycznego flex picka, który może zmienić linię.

## Blind pick i budowanie małej puli

Dobry blind pick nie ma wyraźnie przegranych matchupów, potrafi bezpiecznie farmić pod wieżą i wnosi użyteczność (CC lub waveclear) niezależnie od wyniku linii. Najzdrowsza pula na główną rolę to **2–3 uzupełniający się championowie**: jeden bezpieczny blind pick oraz odpowiedzi na najtrudniejsze matchupy.
""".trimIndent(),
            related = listOf("jak-wygrac-draft", "kompozycje-druzyn", "role-w-lol"),
            ctaLabel = "Zobacz podpowiedzi do draftu",
            ctaRoute = "draft"
        ),
        Article(
            slug = "power-spiki-krzywa-sily",
            title = "Power spiki i krzywa siły: kiedy twoja drużyna powinna walczyć",
            description = "Czym są power spiki w League of Legends, jak czytać krzywą siły drużyny i jak zamienić przewagę czasową w obiektywy. Wczesna, środkowa i późna faza gry.",
            category = ArticleCategory.MECHANIKA,
            updated = "2026-11-25",
            lead = "Ten sam skład może być w 10. minucie bezbronny, a w 30. nie do zatrzymania. Zrozumienie, kiedy twoja drużyna jest silniejsza od przeciwnika, to jedna z najprostszych dróg do lepszych decyzji: wiesz, kiedy naciskać, a kiedy grać na czas.",
            body = """
## Co to jest power spike

Power spike to moment wyraźnego skoku siły championa wynikający z trzech źródeł:
- **Poziomu postaci** — odblokowanie poziomu 2, 3, 6 (superumiejętność) lub kolejnych rang głównego czaru.
- **Przedmiotów** — ukończenie 1. lub 2. dużego przedmiotu.
- **Obiektywów i wzmocnień** — buff Barona lub dusza smoka.

## Trzy fazy gry

| Faza | Orientacyjny czas | Co decyduje |
| Wczesna | 0–14 minuta | pojedynki na liniach, presja junglera, pierwsze obiektywy |
| Środkowa | 14–25 minuta | rotacje, walki o smoki, pierwsze duże przedmioty |
| Późna | od 25 minuty | komplet przedmiotów, Baron, walki całą drużyną, pojedyncze błędy |

## Jak czytać krzywą siły

Liczy się **różnica między krzywymi** obu drużyn:
- Gdy wasza linia jest wyraźnie wyżej — macie **okno siły** na wymuszanie walk, wież i smoków.
- Gdy linia przeciwnika jest wyżej — farmcie bezpiecznie, pilnujcie wizji i oddawajcie obiektywy, których nie da się obronić bez ryzyka.
- Punkt przecięcia krzywych to moment zmiany planu gry.

> Przewaga czasowa jest warta tyle, ile obiektywów z niej zrobicie. Drużyna silniejsza wcześnie, która nie zamieni okna siły na wieże i smoki, oddaje grę składowi, który tylko czekał na swój moment.

## Najczęstsze błędy

- **Traktowanie krzywej jak wyroku** — przewaga złota przesuwa power spiki szybciej niż zegar gry.
- **Czekanie w nieskończoność** — nawet skład późny powinien karać oczywiste błędy rywala.
- **Zapominanie o obiektywach** — przed oknem siły ustalcie konkretny cel na mapie.
""".trimIndent(),
            related = listOf("kompozycje-druzyn", "obiektywy-i-makro", "jak-wygrac-draft"),
            ctaLabel = "Zobacz krzywą siły swojego składu",
            ctaRoute = "draft"
        )
    )
}
