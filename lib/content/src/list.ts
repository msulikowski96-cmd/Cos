import type { Article } from "./types";
import { article as jakWygracDraft } from "./articles/jak-wygrac-draft";
import { article as kompozycje } from "./articles/kompozycje-druzyn";
import { article as powerSpiki } from "./articles/power-spiki-krzywa-sily";
import { article as statystyki } from "./articles/jak-czytac-statystyki";
import { article as counterpick } from "./articles/counterpick-i-matchupy";
import { article as obiektywy } from "./articles/obiektywy-i-makro";
import { article as tilt } from "./articles/tilt-i-mentalnosc";
import { article as ranked } from "./articles/jak-wspinac-sie-w-rankedach";
import { article as role } from "./articles/role-w-lol";
import { article as live } from "./articles/analiza-meczu-na-zywo";
import { article as metodologia } from "./articles/jak-dziala-nexus-draft";
import { article as slownik } from "./articles/slownik-lol";
import { article as csNaMinute } from "./articles/cs-na-minute-normy-ranga";
import { article as vision } from "./articles/vision-score-normy-ranga";
import { article as zgony } from "./articles/zgony-a-wygrana-dane";
import { article as obiekty } from "./articles/obiekty-a-wygrana-dane";
import { article as dlugosc } from "./articles/dlugosc-meczow-i-strona-mapy";
import { renderMarkup, wordCount } from "./markup";


/** Kolejność = kolejność na liście poradników. */
export const ARTICLES: Article[] = [
  // artykuły oparte na własnych danych są na początku: to one wyróżniają stronę
  csNaMinute,
  zgony,
  obiekty,
  vision,
  dlugosc,
  jakWygracDraft,
  kompozycje,
  powerSpiki,
  statystyki,
  counterpick,
  obiektywy,
  ranked,
  role,
  live,
  tilt,
  slownik,
  metodologia,
];

export const ARTICLE_BY_SLUG: Record<string, Article> = Object.fromEntries(ARTICLES.map((a) => [a.slug, a]));

/** Czas czytania w minutach (ok. 200 słów na minutę). */
export const readingMinutes = (a: Article) => Math.max(2, Math.round((wordCount(a.lead) + wordCount(a.body)) / 200));

export function articleHtml(a: Article) {
  return renderMarkup(a.body);
}

export const CONTACT_EMAIL = "nexussight.kontakt@gmail.com";
