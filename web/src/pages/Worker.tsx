import { FormEvent, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { get, patch, post, qs } from "../api";
import { useAuth } from "../auth";
import { useI18n } from "../i18n";
import { MapView } from "../MapView";
import { Badge, Empty, ErrorBox, Loaded, Pager, money, priceText, useAction, useInterval, useLoad, when } from "../ui";
import { Steps, Timeline } from "./Customer";
import { Gallery } from "../photos";

export function WorkerJobs() {
  const { t } = useI18n();
  const { me, reloadMe } = useAuth();
  const [tab, setTab] = useState<"active" | "completed" | "cancelled">("active");
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/worker/jobs${qs({ status: tab, page })}`), [tab, page]);
  useInterval(list.reload, 20000, tab === "active");
  const avail = useAction();
  const available = me!.worker?.is_available ?? false;

  return (
    <section>
      <div className="card row between">
        <div>
          <b>{available ? t("You are available", "আপনি কাজের জন্য প্রস্তুত") : t("You are not available", "আপনি এখন ব্যস্ত")}</b>
          <div className="muted">
            {me!.worker?.completed_jobs ?? 0} {t("jobs done", "টি কাজ সম্পন্ন")}
            {Number(me!.worker?.avg_rating) > 0 && ` · ★ ${me!.worker?.avg_rating}`}
          </div>
          {!me!.worker?.is_active && <div className="error">{t("Your account is inactive. Contact the admin.", "আপনার অ্যাকাউন্ট নিষ্ক্রিয়। অ্যাডমিনের সাথে যোগাযোগ করুন।")}</div>}
        </div>
        <label className="switch">
          <input
            type="checkbox"
            checked={available}
            disabled={avail.busy}
            onChange={(e) => avail.run(async () => {
              await patch("/worker/availability", { is_available: e.target.checked });
              await reloadMe();
            })}
          />
          <span />
        </label>
      </div>

      <div className="seg">
        {(["active", "completed", "cancelled"] as const).map((k) => (
          <button key={k} className={tab === k ? "on" : ""} onClick={() => (setTab(k), setPage(1))}>
            {k === "active" ? t("Active", "চলমান") : k === "completed" ? t("Completed", "সম্পন্ন") : t("Cancelled", "বাতিল")}
          </button>
        ))}
      </div>

      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{tab === "active" ? t("No jobs right now. New jobs will appear here.", "এখন কোনো কাজ নেই। নতুন কাজ এখানে আসবে।") : t("Nothing here.", "কিছু নেই।")}</Empty>
          ) : (
            <>
              <div className="list">
                {d.data.map((j: any) => (
                  <Link key={j.id} to={`/jobs/${j.id}`} className="item">
                    <div className="row between">
                      <b>{j.service.name}</b>
                      <Badge status={j.status} />
                    </div>
                    <div>{j.address}</div>
                    <small className="muted">
                      {j.code} · {j.area.name} · {j.scheduled_for ? when(j.scheduled_for) : t("As soon as possible", "যত দ্রুত সম্ভব")}
                    </small>
                  </Link>
                ))}
              </div>
              <Pager page={d.page} perPage={d.per_page} total={d.total} onPage={setPage} />
            </>
          )
        }
      </Loaded>
    </section>
  );
}

/** While a job is on_the_way / in_progress, send GPS every 15 s (SRS UC-05). */
function useShareLocation(active: boolean) {
  const [sentAt, setSentAt] = useState<Date | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!active) return;
    if (!navigator.geolocation) {
      setError("Location is not available on this device");
      return;
    }
    let last: GeolocationPosition | null = null;
    const watch = navigator.geolocation.watchPosition(
      (p) => {
        last = p;
        setError(null);
      },
      (e) => setError(e.message),
      { enableHighAccuracy: true }
    );
    const send = () => {
      if (!last) return;
      post("/worker/location", { lat: last.coords.latitude, lng: last.coords.longitude, accuracy_m: last.coords.accuracy })
        .then(() => setSentAt(new Date()))
        .catch((e) => e.code !== "LOCATION_RATE_LIMITED" && setError(e.message));
    };
    const first = setTimeout(send, 2500);
    const iv = setInterval(send, 15000);
    return () => {
      navigator.geolocation.clearWatch(watch);
      clearTimeout(first);
      clearInterval(iv);
    };
  }, [active]);
  return { sentAt, error };
}

export function JobDetail() {
  const { id } = useParams();
  const { t } = useI18n();
  const job = useLoad(() => get(`/worker/jobs/${id}`), [id]);
  const status = job.data?.status;
  const sharing = useShareLocation(status === "on_the_way" || status === "in_progress");
  const a = useAction();
  const [amount, setAmount] = useState("");

  useEffect(() => {
    if (job.data && !amount) setAmount(job.data.price.type === "fixed" ? String(Number(job.data.price.min)) : "");
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [job.data]);

  const go = (to: string) => a.run(async () => job.setData(await post(`/worker/jobs/${id}/status`, { to })));
  const complete = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => job.setData(await post(`/worker/jobs/${id}/complete`, { final_amount: amount })));
  };

  return (
    <section className="narrow">
      <Link to="/" className="back">
        ‹ {t("My jobs", "আমার কাজ")}
      </Link>
      <Loaded state={job}>
        {(j: any) => (
          <>
            <div className="card stack">
              <div className="row between">
                <h2>{j.service.name}</h2>
                <Badge status={j.status} />
              </div>
              <Steps status={j.status} />
              <div className="muted">
                {j.code} · {j.scheduled_for ? when(j.scheduled_for) : t("As soon as possible", "যত দ্রুত সম্ভব")}
              </div>
              <Gallery urls={j.photos || []} />
              <div>
                <b>{j.customer?.name}</b> — {j.address}, {j.area.name}
              </div>
              {j.note && <div className="notice">📝 {j.note}</div>}
              <div>
                {t("Price", "দাম")}: <b>{j.final_amount ? money(j.final_amount) : priceText(j.price, t)}</b>
                {j.commission_amount && j.status === "completed" && (
                  <span className="muted">
                    {" "}
                    · {t("commission", "কমিশন")} {money(j.commission_amount)}
                  </span>
                )}
              </div>
              <div className="row gap">
                {j.customer?.phone && (
                  <a className="btn primary" href={`tel:${j.customer.phone}`}>
                    📞 {t("Call customer", "গ্রাহককে কল")}
                  </a>
                )}
                <a className="btn ghost" target="_blank" rel="noreferrer" href={`https://www.google.com/maps/dir/?api=1&destination=${j.location.lat},${j.location.lng}`}>
                  🧭 {t("Directions", "দিকনির্দেশ")}
                </a>
              </div>
              <MapView pins={[{ ...j.location, color: "#2563eb", label: t("Customer", "গ্রাহক") }]} height={220} />
            </div>

            {(j.status === "on_the_way" || j.status === "in_progress") && (
              <div className={sharing.error ? "error" : "notice"}>
                📡{" "}
                {sharing.error
                  ? `${t("Location not shared", "অবস্থান শেয়ার হচ্ছে না")}: ${sharing.error}`
                  : sharing.sentAt
                  ? `${t("Sharing your location with the customer", "গ্রাহকের সাথে আপনার অবস্থান শেয়ার হচ্ছে")} (${sharing.sentAt.toLocaleTimeString()})`
                  : t("Starting location sharing… keep this page open.", "অবস্থান শেয়ার শুরু হচ্ছে… এই পাতা খোলা রাখুন।")}
              </div>
            )}

            <ErrorBox error={a.error} />
            {j.status === "assigned" && (
              <div className="next-step">
                <small>{t("Next step", "পরের ধাপ")} 1/3</small>
                <button className="btn primary wide big" disabled={a.busy} onClick={() => go("on_the_way")}>
                  🛵 {t("Start trip (On the way)", "রওনা দিন")}
                </button>
                <small className="muted">{t("The customer will see you on the map.", "গ্রাহক ম্যাপে আপনাকে দেখতে পাবেন।")}</small>
              </div>
            )}
            {j.status === "on_the_way" && (
              <div className="next-step">
                <small>{t("Next step", "পরের ধাপ")} 2/3</small>
                <button className="btn primary wide big" disabled={a.busy} onClick={() => go("in_progress")}>
                  🔧 {t("I have arrived — start work", "পৌঁছেছি — কাজ শুরু")}
                </button>
              </div>
            )}
            {j.status === "in_progress" && (
              <form className="card stack next-step" onSubmit={complete}>
                <small>{t("Last step", "শেষ ধাপ")} 3/3</small>
                <b>{t("Finish the job", "কাজ শেষ করুন")}</b>
                <label>
                  {t("Cash collected (৳)", "নগদ গ্রহণ (৳)")}
                  <input type="number" min="0" step="1" value={amount} onChange={(e) => setAmount(e.target.value)} required readOnly={j.price.type === "fixed"} />
                </label>
                <small className="muted">
                  {j.price.type === "range"
                    ? t(`Must be between ${money(j.price.min)} and ${money(j.price.max)}. Call the admin if more is needed.`, `${money(j.price.min)} থেকে ${money(j.price.max)} এর মধ্যে হতে হবে। বেশি লাগলে অ্যাডমিনকে কল করুন।`)
                    : j.price.type === "inspection"
                    ? t(`Include the visit charge of ${money(j.price.min)}.`, `ভিজিট চার্জ ${money(j.price.min)} সহ লিখুন।`)
                    : t("Fixed price.", "নির্ধারিত দাম।")}
                </small>
                <button className="btn primary big" disabled={a.busy}>
                  ✅ {t("Complete job", "কাজ সম্পন্ন")}
                </button>
              </form>
            )}
            {j.status === "assigned" && <p className="muted center">{t("Can't do this job? Call the admin.", "কাজটি করতে না পারলে অ্যাডমিনকে কল করুন।")}</p>}

            <div className="card">
              <b>{t("Progress", "অগ্রগতি")}</b>
              <Timeline history={j.history || []} />
            </div>
          </>
        )}
      </Loaded>
    </section>
  );
}

export function Earnings() {
  const { t } = useI18n();
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const e = useLoad(() => get(`/worker/earnings${qs({ from, to })}`), [from, to]);
  return (
    <section className="narrow">
      <h2>{t("My earnings", "আমার আয়")}</h2>
      <div className="row gap">
        <label>
          {t("From", "থেকে")}
          <input type="date" value={from} onChange={(x) => setFrom(x.target.value)} />
        </label>
        <label>
          {t("To", "পর্যন্ত")}
          <input type="date" value={to} onChange={(x) => setTo(x.target.value)} />
        </label>
      </div>
      <Loaded state={e}>
        {(d: any) => (
          <>
            <div className="stats">
              <div className="stat">
                <small>{t("Jobs", "কাজ")}</small>
                <b>{d.jobs}</b>
              </div>
              <div className="stat">
                <small>{t("Cash collected", "নগদ গ্রহণ")}</small>
                <b>{money(d.gross_collected)}</b>
              </div>
              <div className="stat">
                <small>{t("Commission", "কমিশন")}</small>
                <b>{money(d.commission)}</b>
              </div>
              <div className="stat">
                <small>{t("Your income", "আপনার আয়")}</small>
                <b>{money(d.net)}</b>
              </div>
            </div>
            <div className={`card ${Number(d.due) > 0 ? "warn" : ""}`}>
              <small>{t("You owe the admin (commission due)", "অ্যাডমিনকে দিতে হবে (বাকি কমিশন)")}</small>
              <div className="price big">{money(d.due)}</div>
              <small className="muted">{t("Pay in cash or bKash/Nagad. The admin records it.", "নগদ বা বিকাশ/নগদে দিন। অ্যাডমিন রেকর্ড করবেন।")}</small>
            </div>
            <h3>{t("Payments to admin", "অ্যাডমিনকে পরিশোধ")}</h3>
            {d.settlements.length === 0 ? (
              <Empty>{t("No payments yet.", "এখনো কোনো পরিশোধ নেই।")}</Empty>
            ) : (
              <div className="list">
                {d.settlements.map((s: any) => (
                  <div key={s.id} className="item row between">
                    <span>
                      {when(s.created_at)} · {s.method}
                      {s.reference && <small className="muted"> ({s.reference})</small>}
                    </span>
                    <b>{money(s.amount)}</b>
                  </div>
                ))}
              </div>
            )}
          </>
        )}
      </Loaded>
    </section>
  );
}
