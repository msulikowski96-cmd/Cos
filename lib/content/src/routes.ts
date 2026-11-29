// HTML dla robotów (Google, AdSense): każdy adres dostaje własny tytuł, opis, adres kanoniczny
// i pełną treść już w pierwszej odpowiedzi serwera — bez czekania na JavaScript.
// Po załadowaniu aplikacja React podmienia tę treść na interaktywną wersję.
import { ARTICLES, ARTICLE_BY_SLUG, readingMinutes, CONTACT_EMAIL } from "./list";
import { DOCS, OPTIMIZER, type Doc } from "./docs";
import { HOME_TITLE, pageTitle } from "./title";
import { escapeHtml as e, inline, renderMarkup } from "./markup";
import type { Article } from "./types";

export const SITE_URL = "https://nexus-sight.com.pl";
const BRAND = "Nexus Draft";

export interface RouteMeta {
  status: number;
  title: string;
  description: string;
  canonical: string;
  robots: string;
  ogType: "website" | "article";
  /** treść wstawiana do <div id="root"> */
  bodyHtml: string;
  /** dodatkowe dane strukturalne JSON-LD */
  jsonLd?: object;
}

const INDEX = "index, follow, max-image-preview:large";
const NOINDEX = "noindex, follow";

const STYLE = `<style>
.ssr{max-width:780px;margin:0 auto;padding:24px 16px 48px;color:#ece6d6;font:16px/1.65 Inter,system-ui,sans-serif;background:#0b0f17}
.ssr a{color:#d2ad62}.ssr h1{font:800 2.1rem/1.1 'Barlow Condensed',sans-serif;text-transform:uppercase;margin:.4em 0}
.ssr h2{font:700 1.45rem/1.2 'Barlow Condensed',sans-serif;text-transform:uppercase;margin:1.6em 0 .5em}
.ssr h3{font-size:1.08rem;margin:1.2em 0 .3em}.ssr .lead{color:#a8b0bf;font-size:1.06rem}
.ssr nav,.ssr footer{display:flex;flex-wrap:wrap;gap:14px;font-size:14px}.ssr footer{margin-top:40px;border-top:1px solid #233047;padding-top:16px;color:#a8b0bf}
.ssr .tip{border-left:3px solid #d2ad62;padding:4px 14px;background:#121926}.ssr table{border-collapse:collapse;width:100%}
.ssr td,.ssr th{border:1px solid #233047;padding:6px 8px;text-align:left}.ssr .card{border:1px solid #233047;border-radius:10px;padding:12px 14px;margin:10px 0;background:#121926}
</style>`;

function layout(main: string, crumbs?: { href: string; label: string }[]) {
  const nav = `<nav aria-label="Główne"><a href="/"><strong>${BRAND}</strong></a><a href="/">Statystyki graczy</a><a href="/draft">Analizator draftu</a><a href="/tier-lista">Tier lista</a><a href="/trener">Strefa trenera</a><a href="/optymalizator">Kalkulator buildu</a><a href="/poradnik">Poradnik</a></nav>`;
  const bc = crumbs?.length
    ? `<p style="font-size:13px;color:#a8b0bf"><a href="/">Start</a>${crumbs.map((c) => ` › <a href="${c.href}">${e(c.label)}</a>`).join("")}</p>`
    : "";
  const footer = `<footer><a href="/about">O nas</a><a href="/poradnik">Poradnik</a><a href="/poradnik/jak-dziala-nexus-draft">Metodologia</a><a href="/privacy">Polityka prywatności</a><a href="/terms">Regulamin</a><span>Kontakt: ${CONTACT_EMAIL}</span><span>${BRAND} nie jest zatwierdzony przez Riot Games i nie odzwierciedla poglądów ani opinii Riot Games. League of Legends i Riot Games są znakami towarowymi Riot Games, Inc.</span></footer>`;
  return `${STYLE}<div class="ssr">${nav}${bc}<main>${main}</main>${footer}</div>`;
}

const articleCard = (a: Article) =>
  `<article class="card"><h3><a href="/poradnik/${a.slug}">${e(a.title)}</a></h3><p>${e(a.description)}</p><p style="font-size:13px;color:#a8b0bf">${e(a.category)} · ${readingMinutes(a)} min czytania</p></article>`;

const meta = (path: string, m: Omit<RouteMeta, "canonical" | "status" | "robots" | "ogType"> & Partial<RouteMeta>): RouteMeta => ({
  status: 200,
  robots: INDEX,
  ogType: "website",
  canonical: SITE_URL + (path === "/" ? "/" : path),
  ...m,
});

function home(): RouteMeta {
  const body = `
<h1>Statystyki League of Legends i analiza draftu</h1>
<p class="lead">${BRAND} to darmowe, polskojęzyczne narzędzie dla graczy League of Legends. Sprawdzisz tu statystyki dowolnego gracza, ocenisz draft przed meczem, dobierzesz build pod przeciwników i przeczytasz poradniki, które pomagają wygrywać więcej gier.</p>
<h2>Co znajdziesz w ${BRAND}</h2>
<ul>
<li><strong>Statystyki graczy</strong> — wpisz Riot ID i serwer, a zobaczysz rangę, historię meczów, mistrzostwo, pulę championów oraz autorskie wskaźniki: ocenę od A do F, wskaźnik tiltu, krzywą mocy, warunki zwycięstwa i porównanie z twoją rangą.</li>
<li><strong><a href="/draft">Analizator draftu</a></strong> — ocena obu składów, szansa na wygraną z samego draftu, krzywa siły od 0 do 40 minuty, gotowy plan gry i podpowiedzi championów. Wczytuje też trwający mecz.</li>
<li><strong><a href="/tier-lista">Tier lista</a></strong> — najsilniejsi championowie na każdej roli w bieżącym patchu, z naszych własnych meczów rankingowych EUW i EUNE.</li>
<li><strong><a href="/trener">Strefa trenera</a></strong> — dla trenerów i analityków drużyn: forma i pule championów składu, scouting rywala, draft całej serii z zasadą fearless i meta lig zawodowych.</li>
<li><strong><a href="/optymalizator">Kalkulator buildu</a></strong> — przedmioty, runy i czary dobrane do składu przeciwnika, z uzasadnieniem.</li>
<li><strong>Analiza AI</strong> — raport trenera oparty na statystykach z twoich ostatnich meczów rankingowych.</li>
<li><strong><a href="/poradnik">Poradniki</a></strong> — artykuły o drafcie, kompozycjach, makro, statystykach i mentalności.</li>
</ul>
<h2>Jak sprawdzić statystyki gracza</h2>
<ol><li>Wybierz serwer, na przykład EUNE lub EUW.</li><li>Wpisz nazwę gracza i tag z Riot ID (np. Nazwa#EUW).</li><li>Otwórz profil i przejdź przez zakładki: Analiza, Rang, Mecze, Build, Karta i Live.</li></ol>
<p>Dane pochodzą z oficjalnego API Riot Games. Opis wszystkich wskaźników znajdziesz w artykule <a href="/poradnik/jak-czytac-statystyki">Jak czytać statystyki gracza</a>, a opis algorytmów w tekście <a href="/poradnik/jak-dziala-nexus-draft">Jak działa ${BRAND}</a>.</p>
<h2>Najnowsze poradniki</h2>
${ARTICLES.slice(0, 6).map(articleCard).join("")}
<p><a href="/poradnik">Wszystkie poradniki →</a></p>`;
  return meta("/", {
    title: HOME_TITLE,
    description:
      "Darmowe statystyki graczy LoL i analiza draftu po polsku: ranga, historia meczów, wskaźniki gry, szansa na wygraną z draftu, kalkulator buildu i poradniki.",
    bodyHtml: layout(body),
    jsonLd: { "@context": "https://schema.org", "@type": "WebSite", name: BRAND, url: SITE_URL + "/", inLanguage: "pl" },
  });
}

function draftPage(): RouteMeta {
  const body = `
<h1>Analizator draftu League of Legends</h1>
<p class="lead">Ułóż oba składy albo wczytaj trwający mecz, a analizator pokaże, która drużyna ma przewagę w drafcie, kiedy jest najsilniejsza i jak powinna grać.</p>
<h2>Co pokazuje analizator</h2>
<ul>
<li><strong>Szansa na wygraną z samego draftu</strong> — porównanie ocen obu składów, celowo ograniczone do przedziału 25–75%, bo draft nie rozstrzyga meczu.</li>
<li><strong>Ocena składu</strong> — frontline, inicjacja (engage), ochrona carry (peel), kontrola tłumu, poke, mobilność, split push i zróżnicowanie obrażeń.</li>
<li><strong>Archetyp drużyny</strong> — teamfight, dive, poke, ochrona carry, łapanie albo split push, razem z warunkiem zwycięstwa.</li>
<li><strong>Krzywa siły</strong> — jak zmienia się względna moc obu drużyn od pierwszej do 40. minuty i gdzie są okna przewagi.</li>
<li><strong>Plan gry</strong> — co robić we wczesnej, środkowej i późnej fazie gry.</li>
<li><strong>Podpowiedzi championów</strong> — propozycje do wolnego miejsca w składzie, także z uwzględnieniem twojej puli championów.</li>
<li><strong>Trener AI</strong> — opisowa analiza draftu dla zalogowanych użytkowników.</li>
</ul>
<h2>Jak wczytać mecz na żywo</h2>
<p>Wpisz swój Riot ID i wybierz serwer. Gdy mecz jest już na ekranie ładowania, analizator pobierze oba składy z oficjalnego API Riot Games. Jeśli gry jeszcze nie widać, panel sam sprawdza ją co 45 sekund przez kwadrans. Gracze z włączonym ukrywaniem aktywności przed aplikacjami nie są widoczni — wtedy wpisz Riot ID kogoś z drużyny.</p>
<h2>Poradniki o drafcie</h2>
${["jak-wygrac-draft", "kompozycje-druzyn", "power-spiki-krzywa-sily", "counterpick-i-matchupy"].map((s) => articleCard(ARTICLE_BY_SLUG[s]!)).join("")}`;
  return meta("/draft", {
    title: pageTitle("Analizator draftu LoL: szansa na wygraną"),
    description:
      "Oceń draft League of Legends przed meczem: szansa na wygraną z draftu, krzywa siły, kompozycja drużyny, plan gry i podpowiedzi championów. Wczytuje też mecz na żywo.",
    bodyHtml: layout(body, [{ href: "/draft", label: "Analizator draftu" }]),
  });
}

function teamPage(): RouteMeta {
  const body = `
<h1>Strefa trenera League of Legends</h1>
<p class="lead">Narzędzia dla trenerów i analityków drużyn: forma i pule championów twoich zawodników, scouting rywala, draft całej serii z zasadą fearless oraz meta lig zawodowych, od LEC i LCK po Rift Legends.</p>
<h2>Skład drużyny</h2>
<p>Dodajesz zawodników po Riot ID i przypisujesz im role. Dla każdego pobieramy ostatnie 20 gier rankingowych z oficjalnego API Riot Games i pokazujemy rangę, formę z ostatnich dziesięciu gier, KDA, CS na minutę, udział w zabójstwach i obrażenia na minutę. Widać też, na której roli gracz faktycznie grał ostatnio, a jeśli różni się ona od roli w składzie, dostajesz ostrzeżenie. Pula drużyny zbiera championów według ról, więc od razu widać, gdzie wystarczą dwa bany, żeby odebrać zawodnikowi komfortowe postacie.</p>
<h2>Scouting rywala</h2>
<p>Rywala opisujesz na dwa sposoby: kontami jego zawodników w solo queue albo drużyną z ligi zawodowej. Z solo queue liczymy, kim rywale grają najwięcej, z jakim skutkiem i jak niedawno, oraz oznaczamy nowe picki, czyli postacie z ostatnich dwóch tygodni, którymi gracz wcześniej prawie nie grał. Z tych danych powstają propozycje banów: wyżej trafia champion grany często, skutecznie i świeżo, a jedna wygrana gra nie przebija stałej puli, bo win rate wygładzamy w stronę 50%. Dla drużyn z lig zawodowych pokazujemy picki według ról, bany drużyny, bany przeciwko niej i ostatnie mecze.</p>
<h2>Draft serii z fearless</h2>
<p>Planer rozpisuje serię Bo1, Bo3 albo Bo5 gra po grze: strona, bany, picki i wynik. W trybie fearless, stosowanym od 2025 roku w LEC i LCK, champion wybrany w serii odpada dla obu drużyn w kolejnych grach. Jest też wariant drużynowy, w którym każda drużyna nie może powtórzyć tylko własnych picków. Niedostępne postacie są wyszarzone przy wyborze, a jeśli zmienisz wcześniejszą grę i jakiś pick przestanie być dozwolony, planer to pokaże. Plan banów przygotowany w scoutingu można wstawić jednym kliknięciem.</p>
<h2>Meta lig zawodowych</h2>
<p>Dla wybranej ligi i okresu liczymy obecność championów (procent gier, w których postać została wybrana albo zbanowana), liczbę picków i banów, win rate oraz role. Win rate z mniej niż pięciu gier oznaczamy jako niewiarygodny. Dane meczów zawodowych pochodzą z Leaguepedii (licencja CC BY-SA 3.0), a wszystkie zestawienia liczymy sami.</p>
<h2>Zapis i prywatność</h2>
<p>Zalogowany trener ma skład, rywali, plany banów i serię zapisane na swoim koncie. Bez logowania działa planer draftu i meta lig, a dane zostają tylko w przeglądarce. Wczytywanie statystyk zawodników wymaga konta, bo każde konto to kilkadziesiąt zapytań do API Riot Games.</p>
<h2>Powiązane poradniki</h2>
${["jak-wygrac-draft", "kompozycje-druzyn", "counterpick-i-matchupy"].map((s) => articleCard(ARTICLE_BY_SLUG[s]!)).join("")}`;
  return meta("/trener", {
    title: pageTitle("Strefa trenera LoL: scouting, draft i meta"),
    description:
      "Narzędzia dla trenerów drużyn League of Legends: forma i pule championów składu, scouting rywala z propozycjami banów, draft serii z fearless i meta LEC, LCK i Rift Legends.",
    bodyHtml: layout(body, [{ href: "/trener", label: "Strefa trenera" }]),
  });
}

export interface TierPageData {
  patch: string;
  matches: number;
  roles: { role: string; rows: { name: string; tier: string; winRate: number; pickRate: number; banRate: number; games: number }[] }[];
}

/** Tier lista dla robotów. Serwer podaje aktualne dane; bez nich strona ma sam opis metody. */
export function tierListPage(data: TierPageData | null): RouteMeta {
  const fmt = (x: number) => x.toFixed(1).replace(".", ",");
  const tables = data?.roles.length
    ? data.roles
        .map(
          (r) => `<h2>${e(r.role)}: najlepsi championowie na patchu ${e(data.patch)}</h2>
<table><thead><tr><th>Champion</th><th>Tier</th><th>Win rate</th><th>Pick rate</th><th>Ban rate</th><th>Gier</th></tr></thead><tbody>${r.rows
            .map((x) => `<tr><td>${e(x.name)}</td><td>${e(x.tier)}</td><td>${fmt(x.winRate)}%</td><td>${fmt(x.pickRate)}%</td><td>${fmt(x.banRate)}%</td><td>${x.games}</td></tr>`)
            .join("")}</tbody></table>`,
        )
        .join("\n")
    : `<p>Zbieramy mecze z bieżącego patcha${data ? ` (${data.patch}: ${data.matches} meczów)` : ""}. Listę publikujemy, gdy próbka jest wystarczająca.</p>`;
  const body = `
<h1>Tier lista LoL${data ? ` — patch ${e(data.patch)}` : ""}</h1>
<p class="lead">Najsilniejsi championowie w solo queue na każdej roli, policzeni z naszych własnych meczów rankingowych z serwerów EUW i EUNE${data?.matches ? ` (${data.matches} meczów)` : ""}. Lista odświeża się sama w trakcie patcha.</p>
${tables}
<h2>Jak liczymy tier</h2>
<p>Serwer na bieżąco pobiera mecze rankingowe Solo/Duo z oficjalnego API Riot Games, po równo z każdej rangi od Iron do Master+. Dla każdego championa na każdej roli liczymy win rate, pick rate (w ilu procentach meczów grał na tej roli) i ban rate. Tier wynika z win rate wygładzonego w stronę 50%: dokładamy 150 wirtualnych gier z wynikiem 50%, więc champion z małą liczbą gier nie trafi do S przez przypadek. Progi: S od 52,5%, A od 51%, B od 49,5%, C od 48%, niżej D. Championów z mniej niż 40 grami na roli nie pokazujemy. Przy każdym win rate podajemy też 95-procentowy przedział ufności — jeśli jest szeroki, wynik jest niepewny.</p>
<p>Tier lista mówi, kto wygrywa częściej w danym patchu, a nie kim grać zawsze. Champion z tieru B, którego znasz, zwykle da ci więcej niż S, którym grasz pierwszy raz. Więcej o tym w poradniku <a href="/poradnik/jak-wspinac-sie-w-rankedach">Jak wspinać się w rankedach</a>.</p>
<h2>Powiązane</h2>
${["counterpick-i-matchupy", "jak-wygrac-draft"].map((s) => articleCard(ARTICLE_BY_SLUG[s]!)).join("")}`;
  return meta("/tier-lista", {
    title: pageTitle(data ? `Tier lista LoL patch ${data.patch}: najlepsi championowie` : "Tier lista LoL: najlepsi championowie"),
    description: `Tier lista League of Legends${data ? ` na patch ${data.patch}` : ""}: win rate, pick rate i ban rate championów na każdej roli, z własnych meczów rankingowych EUW i EUNE.`,
    bodyHtml: layout(body, [{ href: "/tier-lista", label: "Tier lista" }]),
  });
}

function buildPage(): RouteMeta {
  const { html } = renderMarkup(OPTIMIZER.body);
  const body = `<h1>${e(OPTIMIZER.title)}</h1><p class="lead">${inline(OPTIMIZER.lead ?? "")}</p>${html}
<h2>Powiązane poradniki</h2>${["counterpick-i-matchupy", "jak-wygrac-draft"].map((s) => articleCard(ARTICLE_BY_SLUG[s]!)).join("")}`;
  return meta("/optymalizator", {
    title: pageTitle(`${OPTIMIZER.title} LoL`),
    description: OPTIMIZER.description,
    bodyHtml: layout(body, [{ href: "/optymalizator", label: OPTIMIZER.title }]),
  });
}

function hub(): RouteMeta {
  const cats = [...new Set(ARTICLES.map((a) => a.category))];
  const body = `
<h1>Poradnik League of Legends</h1>
<p class="lead">Autorskie poradniki po polsku: jak wygrywać draft, rozumieć kompozycje drużyn, czytać statystyki, podejmować decyzje makro i nie dać się tiltowi. Każdy artykuł łączy wiedzę o grze z narzędziami ${BRAND}.</p>
${cats.map((c) => `<h2>${e(c)}</h2>${ARTICLES.filter((a) => a.category === c).map(articleCard).join("")}`).join("")}`;
  return meta("/poradnik", {
    title: pageTitle("Poradnik LoL: draft, makro i ranked"),
    description: "Poradniki LoL po polsku: draft i kompozycje drużyn, power spiki, counterpick, obiektywy i makro, statystyki graczy, tilt i wspinanie się w rankedach.",
    bodyHtml: layout(body, [{ href: "/poradnik", label: "Poradnik" }]),
  });
}

function articlePage(a: Article): RouteMeta {
  const { html } = renderMarkup(a.body);
  const related = a.related.map((s) => ARTICLE_BY_SLUG[s]).filter(Boolean) as Article[];
  const body = `
<article>
<p style="font-size:13px;color:#a8b0bf">${e(a.category)} · ${readingMinutes(a)} min czytania · aktualizacja ${e(a.updated)}</p>
<h1>${e(a.title)}</h1>
<p class="lead">${inline(a.lead)}</p>
${html}
${a.cta ? `<p><a href="${a.cta.href}"><strong>${e(a.cta.label)} →</strong></a></p>` : ""}
</article>
<h2>Czytaj dalej</h2>
${related.map(articleCard).join("")}`;
  return meta(`/poradnik/${a.slug}`, {
    title: pageTitle(a.seoTitle),
    description: a.description,
    ogType: "article",
    bodyHtml: layout(body, [
      { href: "/poradnik", label: "Poradnik" },
      { href: `/poradnik/${a.slug}`, label: a.title },
    ]),
    jsonLd: {
      "@context": "https://schema.org",
      "@type": "Article",
      headline: a.title,
      description: a.description,
      inLanguage: "pl",
      dateModified: a.updated,
      datePublished: a.updated,
      mainEntityOfPage: `${SITE_URL}/poradnik/${a.slug}`,
      author: { "@type": "Organization", name: BRAND, url: SITE_URL + "/about" },
      publisher: { "@type": "Organization", name: BRAND, url: SITE_URL + "/" },
    },
  });
}

function docPage(d: Doc): RouteMeta {
  const { html } = renderMarkup(d.body);
  const body = `<h1>${e(d.title)}</h1><p style="font-size:13px;color:#a8b0bf">Ostatnia aktualizacja: ${e(d.updated)}</p>${d.lead ? `<p class="lead">${inline(d.lead)}</p>` : ""}${html}`;
  return meta(d.path, { title: pageTitle(d.title), description: d.description, bodyHtml: layout(body, [{ href: d.path, label: d.title }]) });
}

/** Strony z danymi konkretnego gracza: bez stałej treści, więc nie indeksujemy ich. */
function dynamicPage(path: string, title: string, what: string): RouteMeta {
  const body = `<h1>${e(title)}</h1><p class="lead">${e(what)}</p><p>Dane wczytują się z oficjalnego API Riot Games po otwarciu strony. Jeśli widzisz ten tekst, włącz JavaScript w przeglądarce.</p><p>Zobacz też: <a href="/poradnik/jak-czytac-statystyki">Jak czytać statystyki gracza</a>.</p>`;
  return meta(path, { title: pageTitle(title), description: what, robots: NOINDEX, bodyHtml: layout(body) });
}

const dec = (s: string) => {
  try {
    return decodeURIComponent(s);
  } catch {
    return s;
  }
};

export function renderRoute(rawPath: string): RouteMeta {
  const path = rawPath.replace(/\/+$/, "") || "/";
  if (path === "/") return home();
  if (path === "/draft") return draftPage();
  if (path === "/trener") return teamPage();
  if (path === "/tier-lista") return tierListPage(null);
  if (path === "/optymalizator") return buildPage();
  if (path === "/poradnik") return hub();
  const art = path.match(/^\/poradnik\/([a-z0-9-]+)$/);
  if (art && ARTICLE_BY_SLUG[art[1]!]) return articlePage(ARTICLE_BY_SLUG[art[1]!]!);
  const doc = DOCS.find((d) => d.path === path);
  if (doc) return docPage(doc);

  const prof = path.match(/^\/(profile|live|ai-analysis)\/([^/]+)\/([^/]+)\/([^/]+)$/);
  if (prof) {
    const who = `${dec(prof[3]!)}#${dec(prof[4]!)}`;
    const kind = { profile: "statystyki gracza", live: "mecz na żywo", "ai-analysis": "analiza AI" }[prof[1] as "profile"];
    return dynamicPage(path, `${who} — ${kind} LoL`, `${who} (${prof[2]!.toUpperCase()}): ranga, historia meczów, mistrzostwo i wskaźniki gry w League of Legends.`);
  }
  if (/^\/raport\/[A-Za-z0-9_-]+$/.test(path)) return dynamicPage(path, "Raport przed meczem", "Raport przed meczem League of Legends przygotowany w Strefie trenera.");
  if (/^\/(match|champion)\//.test(path)) return dynamicPage(path, "Szczegóły meczu LoL", "Szczegółowe statystyki meczu League of Legends.");
  if (["/auth", "/admin", "/promo"].includes(path))
    return dynamicPage(path, path === "/auth" ? "Logowanie" : BRAND, "Darmowe narzędzia i poradniki dla graczy League of Legends.");

  return {
    ...dynamicPage(path, "Nie znaleziono strony", "Ta strona nie istnieje albo została przeniesiona."),
    status: 404,
  };
}

export function sitemapXml(): string {
  const urls: { loc: string; lastmod?: string; priority: string; changefreq: string }[] = [
    { loc: "/", priority: "1.0", changefreq: "weekly" },
    { loc: "/draft", priority: "0.9", changefreq: "weekly" },
    { loc: "/trener", priority: "0.8", changefreq: "weekly" },
    { loc: "/tier-lista", priority: "0.9", changefreq: "daily" },
    { loc: "/optymalizator", priority: "0.7", changefreq: "monthly" },
    { loc: "/poradnik", priority: "0.9", changefreq: "weekly" },
    ...ARTICLES.map((a) => ({ loc: `/poradnik/${a.slug}`, lastmod: a.updated, priority: "0.8", changefreq: "monthly" })),
    ...DOCS.map((d) => ({ loc: d.path, lastmod: d.updated, priority: "0.4", changefreq: "yearly" })),
  ];
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls
    .map(
      (u) =>
        `  <url><loc>${SITE_URL}${u.loc}</loc>${u.lastmod ? `<lastmod>${u.lastmod}</lastmod>` : ""}<changefreq>${u.changefreq}</changefreq><priority>${u.priority}</priority></url>`,
    )
    .join("\n")}\n</urlset>\n`;
}
