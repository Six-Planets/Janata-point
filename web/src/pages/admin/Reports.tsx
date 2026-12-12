// UC-17: reports dashboard with a daily chart, tables and CSV downloads.
import { useState } from "react";
import { downloadFile, get, qs } from "../../api";
import { useI18n } from "../../i18n";
import { ErrorBox, Loaded, money, Stars, useAction, useLoad } from "../../ui";

const iso = (d: Date) => d.toISOString().slice(0, 10);
const daysAgo = (n: number) => {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return iso(d);
};

export function Reports() {
  const { t } = useI18n();
  const [range, setRange] = useState({ from: daysAgo(29), to: iso(new Date()) });
  const r = qs(range);
  const summary = useLoad(() => get(`/admin/reports/summary${r}`), [r]);
  const daily = useLoad(() => get(`/admin/reports/daily${r}`), [r]);
  const services = useLoad(() => get(`/admin/reports/services${r}`), [r]);
  const workers = useLoad(() => get(`/admin/reports/workers${r}`), [r]);
  const cancels = useLoad(() => get(`/admin/reports/cancellations${r}`), [r]);
  const dl = useAction();
  const csv = (name: string) => dl.run(() => downloadFile(`/admin/reports/${name}.csv${r}`, `janata-${name}-${range.from}-to-${range.to}.csv`));

  const presets: [string, () => { from: string; to: string }][] = [
    [t("Today", "আজ"), () => ({ from: iso(new Date()), to: iso(new Date()) })],
    [t("7 days", "৭ দিন"), () => ({ from: daysAgo(6), to: iso(new Date()) })],
    [t("30 days", "৩০ দিন"), () => ({ from: daysAgo(29), to: iso(new Date()) })],
    [
      t("This month", "এই মাস"),
      () => {
        const d = new Date();
        return { from: iso(new Date(d.getFullYear(), d.getMonth(), 1, 12)), to: iso(d) };
      },
    ],
  ];

  return (
    <section>
      <h2>{t("Reports", "রিপোর্ট")}</h2>
      <div className="row gap filters">
        {presets.map(([label, fn]) => {
          const v = fn();
          return (
            <button key={label} className={`btn small ${v.from === range.from && v.to === range.to ? "primary" : "ghost"}`} onClick={() => setRange(v)}>
              {label}
            </button>
          );
        })}
        <input type="date" value={range.from} onChange={(e) => setRange({ ...range, from: e.target.value })} />
        <input type="date" value={range.to} onChange={(e) => setRange({ ...range, to: e.target.value })} />
      </div>
      <ErrorBox error={dl.error} />

      <Loaded state={summary}>
        {(s: any) => (
          <div className="stats">
            <Stat label={t("Bookings", "বুকিং")} value={s.bookings} />
            <Stat label={t("Completed", "সম্পন্ন")} value={s.completed} />
            <Stat label={t("Cancelled", "বাতিল")} value={s.cancelled} />
            <Stat label={t("Job value (cash)", "কাজের মূল্য (নগদ)")} value={money(s.gross)} />
            <Stat label={t("Your commission", "আপনার কমিশন")} value={money(s.commission)} accent />
            <Stat label={t("Workers owe you", "কর্মীদের কাছে পাওনা")} value={money(s.outstanding_dues)} warn={Number(s.outstanding_dues) > 0} />
            <Stat label={t("New customers", "নতুন গ্রাহক")} value={s.new_customers} />
            <Stat label={t("Avg rating", "গড় রেটিং")} value={s.avg_rating ? `★ ${s.avg_rating}` : "—"} />
            <Stat label={t("Open complaints", "খোলা অভিযোগ")} value={s.open_complaints} warn={s.open_complaints > 0} />
            <Stat label={t("Listings to review", "যাচাইয়ের বিজ্ঞাপন")} value={s.pending_listings} warn={s.pending_listings > 0} />
          </div>
        )}
      </Loaded>

      <Panel title={t("Day by day", "দিন অনুযায়ী")} onCsv={() => csv("daily")}>
        <Loaded state={daily}>{(rows: any[]) => <DailyChart rows={rows} />}</Loaded>
      </Panel>

      <Panel title={t("Services", "সেবা")} onCsv={() => csv("services")}>
        <Loaded state={services}>
          {(rows: any[]) => (
            <Table
              head={[t("Service", "সেবা"), t("Bookings", "বুকিং"), t("Done", "সম্পন্ন"), t("Cancelled", "বাতিল"), t("Value", "মূল্য"), t("Commission", "কমিশন"), t("Rating", "রেটিং")]}
              rows={rows.map((x) => [x.service, x.bookings, x.completed, x.cancelled, money(x.gross), money(x.commission), Number(x.avg_rating) > 0 ? <Stars value={x.avg_rating} /> : "—"])}
            />
          )}
        </Loaded>
      </Panel>

      <Panel title={t("Workers", "কর্মী")} onCsv={() => csv("workers")}>
        <Loaded state={workers}>
          {(rows: any[]) => (
            <Table
              head={[t("Worker", "কর্মী"), t("Jobs done", "সম্পন্ন কাজ"), t("Value", "মূল্য"), t("Commission", "কমিশন"), t("Owes now", "এখন পাওনা"), t("Rating", "রেটিং")]}
              rows={rows.map((x) => [
                x.worker + (x.is_active ? "" : ` (${t("inactive", "নিষ্ক্রিয়")})`),
                x.jobs_completed,
                money(x.gross),
                money(x.commission),
                <span className={Number(x.due) > 0 ? "due" : ""}>{money(x.due)}</span>,
                Number(x.avg_rating) > 0 ? <Stars value={x.avg_rating} /> : "—",
              ])}
            />
          )}
        </Loaded>
      </Panel>

      <Panel title={t("Why bookings were cancelled", "বুকিং বাতিলের কারণ")} onCsv={() => csv("cancellations")}>
        <Loaded state={cancels}>
          {(rows: any[]) =>
            rows.length === 0 ? (
              <p className="muted">{t("No cancellations in this period. 🎉", "এই সময়ে কোনো বাতিল নেই। 🎉")}</p>
            ) : (
              <Table
                head={[t("Cancelled by", "বাতিল করেছেন"), t("Reason", "কারণ"), t("Count", "সংখ্যা")]}
                rows={rows.map((x) => [x.cancelled_by === "customer" ? t("Customer", "গ্রাহক") : x.cancelled_by === "admin" ? t("Admin", "অ্যাডমিন") : x.cancelled_by, x.reason, x.count])}
              />
            )
          }
        </Loaded>
      </Panel>
      <button className="btn ghost" onClick={() => csv("summary")}>
        ⬇ {t("Download summary (CSV)", "সারাংশ ডাউনলোড (CSV)")}
      </button>
    </section>
  );
}

function Stat({ label, value, accent, warn }: { label: string; value: any; accent?: boolean; warn?: boolean }) {
  return (
    <div className={`stat ${accent ? "accent" : ""} ${warn ? "warn" : ""}`}>
      <small>{label}</small>
      <b>{value}</b>
    </div>
  );
}

function Panel({ title, onCsv, children }: { title: string; onCsv: () => void; children: any }) {
  return (
    <div className="card">
      <div className="row between">
        <b>{title}</b>
        <button className="btn ghost small" onClick={onCsv}>
          ⬇ CSV
        </button>
      </div>
      {children}
    </div>
  );
}

function Table({ head, rows }: { head: string[]; rows: any[][] }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {head.map((h) => (
              <th key={h}>{h}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={i}>
              {r.map((c, j) => (
                <td key={j}>{c}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

/** Bars = completed-job value per day; line of dots = bookings created. Plain SVG, no chart library. */
function DailyChart({ rows }: { rows: any[] }) {
  const { t } = useI18n();
  const [hover, setHover] = useState<number | null>(null);
  if (!rows.length) return null;
  const W = 720,
    H = 220,
    pad = { l: 8, r: 8, t: 16, b: 24 };
  const maxGross = Math.max(1, ...rows.map((r) => Number(r.gross)));
  const maxCount = Math.max(1, ...rows.map((r) => r.bookings));
  const bw = (W - pad.l - pad.r) / rows.length;
  const y = (v: number, max: number) => pad.t + (H - pad.t - pad.b) * (1 - v / max);
  const h = hover !== null ? rows[hover] : null;
  return (
    <div className="chart">
      <div className="legend">
        <span>
          <i className="sw bar" /> {t("Completed job value (৳)", "সম্পন্ন কাজের মূল্য (৳)")}
        </span>
        <span>
          <i className="sw pt-sw" /> {t("New bookings", "নতুন বুকিং")}
        </span>
      </div>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label={t("Daily chart", "দৈনিক চার্ট")} onMouseLeave={() => setHover(null)}>
        <line x1={pad.l} x2={W - pad.r} y1={H - pad.b} y2={H - pad.b} className="axis" />
        {rows.map((r, i) => {
          const x = pad.l + i * bw;
          const g = Number(r.gross);
          return (
            <g key={r.day} onMouseEnter={() => setHover(i)} onClick={() => setHover(i)}>
              <rect x={x} y={pad.t} width={bw} height={H - pad.t - pad.b} className="hit" />
              <rect x={x + bw * 0.15} y={y(g, maxGross)} width={bw * 0.7} height={H - pad.b - y(g, maxGross)} className={`bar ${hover === i ? "on" : ""}`} rx={Math.min(3, bw * 0.2)} />
              <circle cx={x + bw / 2} cy={y(r.bookings, maxCount)} r={Math.max(2, Math.min(4, bw * 0.18))} className="pt" />
            </g>
          );
        })}
        <text x={pad.l} y={H - 6} className="lbl">
          {rows[0].day}
        </text>
        <text x={W - pad.r} y={H - 6} className="lbl" textAnchor="end">
          {rows[rows.length - 1].day}
        </text>
      </svg>
      <div className="chart-tip muted">
        {h
          ? `${h.day}: ${h.bookings} ${t("bookings", "বুকিং")}, ${h.completed} ${t("done", "সম্পন্ন")}, ${money(h.gross)} · ${t("commission", "কমিশন")} ${money(h.commission)}`
          : t("Tap a day for details", "বিস্তারিত দেখতে একটি দিনে ট্যাপ করুন")}
      </div>
    </div>
  );
}
