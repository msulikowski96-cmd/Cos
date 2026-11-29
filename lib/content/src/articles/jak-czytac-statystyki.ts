import type { Article } from "../types";
import { STATS } from "../data/stats.generated";
import { fmt, int, pct, pooled, ROLES, ROLE_LABEL, table } from "../data/format";

const kda = (r: (typeof ROLES)[number]) => STATS.byRole[r].kda;
const kp = (r: (typeof ROLES)[number]) => STATS.byRole[r].kp;
const share = (r: (typeof ROLES)[number]) => STATS.byRole[r].share;

export const article: Article = {
  slug: "jak-czytac-statystyki",
  title: "Jak czytać statystyki gracza LoL: KDA, CS/min, KP, wizja i obrażenia",
  seoTitle: "Jak czytać statystyki gracza LoL: KDA, CS, KP",
  description:
    "Co naprawdę mówią KDA, CS na minutę, udział w zabójstwach, Vision Score i udział w obrażeniach. Normy dla ról i rang oraz typowe pułapki w interpretacji.",
  category: "Statystyki",
  updated: "2026-11-25",
  lead:
    "Statystyki to lustro, w którym widać nawyki niewidoczne w trakcie gry. Problem w tym, że pojedyncza liczba bez kontekstu łatwo wprowadza w błąd. Ten poradnik wyjaśnia, co oznaczają najważniejsze wskaźniki, jakie wartości są typowe dla poszczególnych ról i jak wyciągać z nich wnioski, które faktycznie pomagają wygrywać.",
  body: `
## Zasada pierwsza: patrz na trendy, nie na jedną grę

Jedna gra to za mało, żeby cokolwiek ocenić. Zła seria przeciwników, przegrana linia przez błąd sojusznika albo bardzo krótki mecz potrafią zniekształcić każdy wskaźnik. Dlatego profil w Nexus Draft liczy średnie z ostatnich meczów rankingowych i porównuje je z typowymi wartościami dla twojej rangi. Wnioski mają sens dopiero przy kilkunastu grach.

## KDA — zabójstwa, zgony i asysty

KDA to stosunek sumy zabójstw i asyst do liczby zgonów (przy zerze zgonów liczymy tak, jakby był jeden). Wartości różnią się między rolami, więc porównuj się z własną. W naszych danych z rankedów EUW mediana KDA wynosi:

${table(
  ["Rola", "Mediana KDA", "Górna ćwiartka od"],
  ROLES.map((r) => [ROLE_LABEL[r], fmt(kda(r).median, 2), fmt(kda(r).p75, 2)]),
)}

Wynik około 3 jest więc dobry w każdej roli, a w topie to już górna ćwiartka graczy.

- **Supporty i junglerzy** naturalnie mają więcej asyst, więc ich KDA bywa wyższe.
- **Toplanerzy grający tanki** mogą mieć niskie KDA i nadal świetnie wykonywać swoje zadanie.
- **Bardzo wysokie KDA przy niskim udziale w zabójstwach** często oznacza zbyt pasywną grę: unikasz ryzyka, ale nie pomagasz drużynie.

Ważniejsza od samego KDA jest liczba zgonów. Mediana to ${Math.min(...ROLES.map((r) => STATS.byRole[r].deaths.median))}–${Math.max(...ROLES.map((r) => STATS.byRole[r].deaths.median))} zgonów na grę, a przy 9 lub więcej wygrywa tylko ${pct(STATS.deathsAll[4].rate, 0)} graczy. Szczegóły w artykule [Ile zgonów to za dużo](/poradnik/zgony-a-wygrana-dane).

## CS/min — efektywność farmienia

CS (creep score) to liczba zabitych stworów i potworów. Na minutę gry pokazuje, jak dobrze zbierasz złoto bez walki. Wartości z naszych danych (mediana i środkowe 50% graczy):

${table(
  ["Rola", "Mediana CS/min", "Typowy zakres"],
  ROLES.map((r) => [ROLE_LABEL[r], pooled(r, "csMin", 2).median, pooled(r, "csMin", 2).range]),
)}

CS rośnie z rangą, a dokładne wartości dla każdej roli i rangi (razem z CS po 10 minutach) podajemy w artykule [CS na minutę według roli i rangi](/poradnik/cs-na-minute-normy-ranga). Jeden dodatkowy CS na minutę to 25 stworów więcej w 25-minutowej grze. Support ma z założenia niski wynik (mediana ${pooled("UTILITY", "csMin", 1).median}), więc dla niego ten wskaźnik nie jest miarą gry.

## KP — udział w zabójstwach

KP (kill participation) mówi, w ilu procentach zabójstw drużyny brałeś udział: liczymy zabójstwa plus asysty i dzielimy przez wszystkie zabójstwa drużyny. Typowe wartości są niższe, niż się często sądzi:

${table(
  ["Rola", "Mediana KP", "Górna ćwiartka od"],
  ROLES.map((r) => [ROLE_LABEL[r], pct(kp(r).median, 0), pct(kp(r).p75, 0)]),
)}

Jungler i support mają najwyższy udział, bo są najbliżej akcji, a toplaner najniższy, bo spędza więcej czasu sam na bocznej linii.

Niski KP nie zawsze jest błędem. Gracz, który świadomie naciska boczną linię i zabiera wieże, może mieć niski udział w zabójstwach i jednocześnie wygrywać mecze. Dlatego KP warto czytać razem z obrażeniami zadanymi budynkom i wynikiem meczu.

## Udział w obrażeniach

Ten wskaźnik pokazuje, jaki procent obrażeń drużyny zadanych championom pochodzi od ciebie. W naszych danych mediana to ${pct(share("MIDDLE").median)} na midzie, ${pct(share("BOTTOM").median)} na dole, ${pct(share("TOP").median)} w topie, ${pct(share("JUNGLE").median)} w jungli i ${pct(share("UTILITY").median)} u supporta. Środkowe 50% strzelców mieści się między ${fmt(share("BOTTOM").p25, 0)}% a ${fmt(share("BOTTOM").p75, 0)}%. Jeśli grasz carry i masz wyraźnie mniej, to warto sprawdzić, czy giniesz przed walką albo stoisz za daleko od niej.

## Vision Score — kontrola wizji

Vision Score łączy postawione wardy, zniszczone wardy przeciwnika i czas, przez jaki twoja wizja dawała drużynie informacje. W naszych danych mediana na minutę to ${fmt(Math.min(...(["TOP", "JUNGLE", "MIDDLE", "BOTTOM"] as const).map((r) => STATS.byRole[r].vsMin.median)), 2)}–${fmt(Math.max(...(["TOP", "JUNGLE", "MIDDLE", "BOTTOM"] as const).map((r) => STATS.byRole[r].vsMin.median)), 2)} dla ról poza supportem i ${pooled("UTILITY", "vsMin", 2).median} dla supporta, który odpowiada za większość wizji. Popularna reguła „wynik równy długości gry” (1,0 na minutę) to więc cel ambitny, a nie typowy wynik. Dokładne wartości według roli i rangi, razem z liczbą kupowanych Control Wardów, znajdziesz w artykule [Vision Score według roli i rangi](/poradnik/vision-score-normy-ranga).

## Wskaźniki, które liczy Nexus Draft

Oprócz klasycznych statystyk profil gracza zawiera wskaźniki wyliczane z wielu meczów jednocześnie, między innymi:

- **Ocena gracza od A do F** — zbiorczy wynik z kilkunastu wskaźników ważonych zależnie od roli.
- **Porównanie z rangą** — o ile twoje KDA, CS/min (u supportów wizja na minutę), obrażenia na minutę, KP i liczba śmierci odbiegają od średniej graczy twojej roli i twojej rangi. Średnie pochodzą z 289 prawdziwych meczów rankingowych z EUW (opisujemy je w artykułach z danych), a przy śmierciach plus oznacza, że ginie się rzadziej niż przeciętnie. Jeśli nie znamy twojej rangi, porównujemy z rangą oszacowaną i piszemy o tym przy wyniku.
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

## Od czego zacząć

Wpisz swój Riot ID na [stronie głównej](/) i otwórz zakładkę „Analiza”. Zacznij od sekcji „Obszary do poprawy” i wybierz jedną rzecz, nad którą będziesz pracować przez najbliższe dziesięć gier. Jedna konkretna zmiana daje więcej niż pięć ogólnych postanowień. Jeśli szukasz pomysłów, zajrzyj do artykułu [Jak wspinać się w rankedach](/poradnik/jak-wspinac-sie-w-rankedach).
`,
  related: ["jak-wspinac-sie-w-rankedach", "tilt-i-mentalnosc", "role-w-lol"],
  cta: { href: "/", label: "Sprawdź swoje statystyki" },
};
