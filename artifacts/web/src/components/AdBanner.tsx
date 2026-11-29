import { useEffect, useRef, useState } from "react";
import { getConsent } from "./CookieConsent";

/**
 * Do czasu zatwierdzenia strony przez AdSense reklamy są tylko na stronach z własnym tekstem (poradniki).
 * Strony generowane z danych gracza (profil, analiza AI) nie mają stałej treści, więc są bez reklam.
 * Po akceptacji wystarczy zmienić na true.
 *
 * Uwaga: to dotyczy tylko ręcznych bloków. Skrypt AdSense w index.html uruchamia też reklamy automatyczne
 * (Auto ads), którymi steruje się wyłącznie w panelu AdSense: Witryny → Reklamy automatyczne → Wykluczenia stron.
 */
const ADS_ON_APP_PAGES = false;

interface AdBannerProps {
  /** true tylko na stronach z własnym, stałym tekstem (artykuły) */
  contentPage?: boolean;
  slot: string;
  format?: "auto" | "autorelaxed" | "horizontal" | "rectangle" | "vertical";
  className?: string;
  style?: React.CSSProperties;
}

declare global {
  interface Window {
    adsbygoogle: unknown[];
  }
}

export default function AdBanner({
  contentPage = false,
  slot,
  format = "auto",
  className = "",
  style,
}: AdBannerProps) {
  const ref = useRef<HTMLDivElement>(null);
  const pushed = useRef(false);
  const [consent, setConsent] = useState(getConsent);

  useEffect(() => {
    const interval = setInterval(() => {
      const current = getConsent();
      if (current !== consent) setConsent(current);
    }, 1000);
    return () => clearInterval(interval);
  }, [consent]);

  useEffect(() => {
    if (pushed.current) return;
    if (consent !== "accepted") return;
    if (!slot || slot === "TWOJ_SLOT_ID") return;
    if (!contentPage && !ADS_ON_APP_PAGES) return;

    const timer = setTimeout(() => {
      try {
        window.adsbygoogle = window.adsbygoogle || [];
        window.adsbygoogle.push({});
        pushed.current = true;
      } catch {
        // ignore
      }
    }, 100);
    return () => clearTimeout(timer);
  }, [slot, consent, contentPage]);

  if (!slot || slot === "TWOJ_SLOT_ID") return null;
  if (!contentPage && !ADS_ON_APP_PAGES) return null;

  return (
    <div ref={ref} className={className} style={style}>
      <ins
        className="adsbygoogle"
        style={{ display: "block" }}
        data-ad-client="ca-pub-7717242133259434"
        data-ad-slot={slot}
        data-ad-format={format}
        data-full-width-responsive="true"
      />
    </div>
  );
}
