// Raport przed meczem otwierany z linku (bez logowania). Strona nie jest indeksowana.
import { useEffect, useState } from "react";
import { Link } from "wouter";
import { Loader2, Printer } from "lucide-react";
import { MatchReportView, loadSharedReport, type MatchReport } from "./report";
import { Notice } from "./ui";

export default function ReportPage({ params }: { params: { token: string } }) {
  const [report, setReport] = useState<MatchReport | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    loadSharedReport(params.token).then(
      (r) => alive && setReport(r),
      (e: Error) => alive && setError(e.message),
    );
    return () => {
      alive = false;
    };
  }, [params.token]);

  useEffect(() => {
    document.body.classList.add("report-open");
    let robots = document.querySelector<HTMLMetaElement>('meta[name="robots"]');
    if (!robots) {
      robots = document.createElement("meta");
      robots.name = "robots";
      document.head.appendChild(robots);
    }
    robots.content = "noindex";
    return () => document.body.classList.remove("report-open");
  }, []);

  useEffect(() => {
    if (report) document.title = `Raport: ${report.team} vs ${report.opponent} | Nexus Draft`;
  }, [report]);

  return (
    <div className="report-print nd gutter mx-auto flex max-w-4xl flex-col gap-4 pb-10 pt-4">
      {!report && !error && (
        <p className="flex items-center gap-2 text-sm text-subtle">
          <Loader2 size={15} className="animate-spin" /> Wczytuję raport…
        </p>
      )}
      {error && <Notice tone="bad">{error}</Notice>}
      {report && (
        <>
          <div className="no-print flex flex-wrap items-center gap-2">
            <button className="btn btn-gold" onClick={() => window.print()}>
              <Printer size={15} /> Drukuj / PDF
            </button>
            <span className="text-xs text-subtle">
              Kopia raportu z chwili udostępnienia. Własne raporty przygotujesz w <Link href="/trener" className="text-gold underline">Strefie trenera</Link>.
            </span>
          </div>
          <MatchReportView r={report} />
        </>
      )}
    </div>
  );
}
