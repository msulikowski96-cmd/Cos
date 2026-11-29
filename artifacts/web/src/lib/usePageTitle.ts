import { useEffect } from "react";
import { HOME_TITLE, pageTitle } from "@workspace/content/src/title";

/** Ustawia tytuł karty zgodnie z tą samą zasadą, którą serwer stosuje dla robotów (maks. 60 znaków). */
export function usePageTitle(title?: string) {
  useEffect(() => {
    document.title = title ? pageTitle(title) : HOME_TITLE;
    return () => { document.title = HOME_TITLE; };
  }, [title]);
}
