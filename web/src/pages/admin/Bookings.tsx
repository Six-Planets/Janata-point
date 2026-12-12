import { FormEvent, useEffect, useState } from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { get, patch, post, qs } from "../../api";
import { useI18n, useStatusLabel } from "../../i18n";
import { MapView } from "../../MapView";
import { Badge, Empty, ErrorBox, Loaded, Pager, money, priceText, Stars, useAction, useInterval, useLoad, when } from "../../ui";
import { Timeline } from "../Customer";
import { Gallery } from "../../photos";

const STATUSES = ["requested", "assigned", "on_the_way", "in_progress", "completed", "cancelled"];

export function Dashboard() {
  const { t } = useI18n();
  const label = useStatusLabel();
  const counts = useLoad(async () => {
    const per = (s: string) => get(`/admin/bookings${qs({ status: s, per_page: 1 })}`).then((r) => r.total as number);
    const [byStatus, complaints, workers, listings] = await Promise.all([
      Promise.all(STATUSES.map(per)),
      get(`/admin/complaints${qs({ status: "open", per_page: 1 })}`).then((r) => r.total as number),
      get(`/admin/workers${qs({ active: true, per_page: 1 })}`).then((r) => r.total as number),
      get(`/admin/rentals${qs({ status: "pending", per_page: 1 })}`).then((r) => r.total as number),
    ]);
    return { byStatus, complaints, workers, listings };
  });
  const recent = useLoad(() => get(`/admin/bookings${qs({ status: "requested", per_page: 10 })}`));
  useInterval(() => (counts.reload(), recent.reload()), 20000, true);

  return (
    <section>
      <h2>{t("Dashboard", "ড্যাশবোর্ড")}</h2>
      <Loaded state={counts}>
        {(c) => (
          <div className="stats">
            {STATUSES.map((s, i) => (
              <Link key={s} to={`/bookings?status=${s}`} className={`stat ${s === "requested" && c.byStatus[i] > 0 ? "warn" : ""}`}>
                <small>{label(s)}</small>
                <b>{c.byStatus[i]}</b>
              </Link>
            ))}
            <Link to="/complaints" className={`stat ${c.complaints > 0 ? "warn" : ""}`}>
              <small>{t("Open complaints", "খোলা অভিযোগ")}</small>
              <b>{c.complaints}</b>
            </Link>
            <Link to="/rentals" className={`stat ${c.listings > 0 ? "warn" : ""}`}>
              <small>{t("Listings to review", "যাচাইয়ের বিজ্ঞাপন")}</small>
              <b>{c.listings}</b>
            </Link>
            <Link to="/workers" className="stat">
              <small>{t("Active workers", "সক্রিয় কর্মী")}</small>
              <b>{c.workers}</b>
            </Link>
            <Link to="/reports" className="stat accent">
              <small>{t("Earnings & reports", "আয় ও রিপোর্ট")}</small>
              <b>📈</b>
            </Link>
          </div>
        )}
      </Loaded>
      <h3>{t("Waiting for a worker", "কর্মীর অপেক্ষায়")}</h3>
      <Loaded state={recent}>{(d: any) => (d.data.length ? <BookingTable rows={d.data} /> : <Empty>{t("All bookings are assigned. 👍", "সব বুকিংয়ে কর্মী দেওয়া হয়েছে। 👍")}</Empty>)}</Loaded>
    </section>
  );
}

function BookingTable({ rows }: { rows: any[] }) {
  const { t } = useI18n();
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>{t("Code", "কোড")}</th>
            <th>{t("Service", "সেবা")}</th>
            <th>{t("Customer", "গ্রাহক")}</th>
            <th>{t("Area", "এলাকা")}</th>
            <th>{t("Worker", "কর্মী")}</th>
            <th>{t("Status", "অবস্থা")}</th>
            <th>{t("Created", "তৈরি")}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((b) => (
            <tr key={b.id}>
              <td>
                <Link to={`/bookings/${b.id}`}>{b.code}</Link>
              </td>
              <td>{b.service.name}</td>
              <td>
                {b.customer?.name}
                <br />
                <small className="muted">{b.customer?.phone}</small>
              </td>
              <td>{b.area.name}</td>
              <td>{b.worker?.name || "—"}</td>
              <td>
                <Badge status={b.status} />
              </td>
              <td>
                <small>{when(b.created_at)}</small>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function AdminBookings() {
  const { t } = useI18n();
  const label = useStatusLabel();
  const [params] = useSearchParams();
  const workerId = params.get("worker_id") || "";
  const [status, setStatus] = useState(params.get("status") || "");
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  useEffect(() => setStatus(params.get("status") || ""), [params]);
  const list = useLoad(() => get(`/admin/bookings${qs({ status, q: search, worker_id: workerId, page })}`), [status, search, workerId, page]);
  return (
    <section>
      <h2>{t("Bookings", "বুকিং")}</h2>
      <form
        className="row gap filters"
        onSubmit={(e) => {
          e.preventDefault();
          setSearch(q);
          setPage(1);
        }}
      >
        <select value={status} onChange={(e) => (setStatus(e.target.value), setPage(1))}>
          <option value="">{t("All statuses", "সব অবস্থা")}</option>
          {STATUSES.map((s) => (
            <option key={s} value={s}>
              {label(s)}
            </option>
          ))}
        </select>
        <input placeholder={t("Code or customer phone", "কোড বা গ্রাহকের ফোন")} value={q} onChange={(e) => setQ(e.target.value)} />
        <button className="btn ghost">{t("Search", "খুঁজুন")}</button>
      </form>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("No bookings.", "কোনো বুকিং নেই।")}</Empty>
          ) : (
            <>
              <BookingTable rows={d.data} />
              <Pager page={d.page} perPage={d.per_page} total={d.total} onPage={setPage} />
            </>
          )
        }
      </Loaded>
    </section>
  );
}

export function AdminBooking() {
  const { id } = useParams();
  const { t } = useI18n();
  const b = useLoad(() => get(`/admin/bookings/${id}`), [id]);
  const canAssign = ["requested", "assigned", "on_the_way"].includes(b.data?.status);
  const sugg = useLoad(() => (canAssign ? get(`/admin/bookings/${id}/suggested-workers`) : Promise.resolve([])), [id, canAssign]);
  const a = useAction();

  const assign = (workerId: string) => a.run(async () => b.setData(await post(`/admin/bookings/${id}/assign`, { worker_id: workerId })));

  return (
    <section>
      <Link to="/bookings" className="back">
        ‹ {t("Bookings", "বুকিং")}
      </Link>
      <Loaded state={b}>
        {(x: any) => (
          <div className="cols">
            <div>
              <div className="card stack">
                <div className="row between">
                  <h2>
                    {x.code} · {x.service.name}
                  </h2>
                  <Badge status={x.status} />
                </div>
                <div>
                  <b>{x.customer?.name}</b> · <a href={`tel:${x.customer?.phone}`}>{x.customer?.phone}</a>
                </div>
                <div>
                  {x.address}, {x.area.name}
                </div>
                {x.note && <div className="notice">📝 {x.note}</div>}
                <Gallery urls={x.photos || []} />
                <div>
                  {t("When", "কখন")}: {x.scheduled_for ? when(x.scheduled_for) : t("As soon as possible", "যত দ্রুত সম্ভব")}
                </div>
                <div>
                  {t("Price", "দাম")}: {priceText(x.price, t)}
                  {x.final_amount && (
                    <>
                      {" "}
                      · {t("Final", "চূড়ান্ত")} <b>{money(x.final_amount)}</b> · {t("Commission", "কমিশন")} <b>{money(x.commission_amount)}</b> · <Badge status={x.payment_status} />
                    </>
                  )}
                </div>
                {x.worker && (
                  <div>
                    {t("Worker", "কর্মী")}:{" "}
                    <Link to={`/workers/${x.worker.id}`}>
                      <b>{x.worker.name}</b>
                    </Link>{" "}
                    · <a href={`tel:${x.worker.phone}`}>{x.worker.phone}</a>
                  </div>
                )}
                {x.cancel_reason && (
                  <div className="error">
                    {t("Cancel reason", "বাতিলের কারণ")}: {x.cancel_reason}
                  </div>
                )}
                <MapView pins={[{ ...x.location, color: "#2563eb" }]} height={220} />
              </div>
              <div className="card">
                <b>{t("History", "ইতিহাস")}</b>
                <Timeline history={x.history || []} />
              </div>
            </div>

            <div>
              <ErrorBox error={a.error} />
              {canAssign && (
                <div className="card">
                  <b>{x.worker ? t("Reassign worker", "কর্মী বদলান") : t("Assign a worker", "কর্মী নিয়োগ দিন")}</b>
                  <Loaded state={sugg}>
                    {(list: any[]) =>
                      list.length === 0 ? (
                        <Empty>{t("No active worker has this skill. Add one under Workers.", "এই দক্ষতার কোনো সক্রিয় কর্মী নেই। কর্মী পাতায় যোগ করুন।")}</Empty>
                      ) : (
                        <div className="list">
                          {list.map((w) => (
                            <div key={w.id} className="item row between">
                              <div>
                                <b>{w.name}</b> {w.rating_count > 0 && <Stars value={w.avg_rating} />}
                                <div className="muted small">
                                  {w.is_available ? t("Available", "প্রস্তুত") : t("Not available", "ব্যস্ত")} · {w.open_jobs} {t("open jobs", "চলমান কাজ")}
                                  {w.distance_m != null && ` · ${(w.distance_m / 1000).toFixed(1)} km`}
                                </div>
                              </div>
                              <button className="btn primary small" disabled={a.busy || x.worker?.id === w.id} onClick={() => assign(w.id)}>
                                {x.worker?.id === w.id ? t("Assigned", "নিয়োগকৃত") : t("Assign", "নিয়োগ")}
                              </button>
                            </div>
                          ))}
                        </div>
                      )
                    }
                  </Loaded>
                </div>
              )}
              {!["completed", "cancelled"].includes(x.status) && <AdminStatusBox b={x} onDone={b.setData} />}
              {x.status === "completed" && <PaymentBox b={x} onDone={b.setData} />}
              {x.audit?.length > 0 && (
                <div className="card">
                  <b>{t("Admin changes", "অ্যাডমিন পরিবর্তন")}</b>
                  <ul className="audit">
                    {x.audit.map((r: any, i: number) => (
                      <li key={i}>
                        <small className="muted">{when(r.created_at)}</small> {r.action}
                        <code>{JSON.stringify(r.after)}</code>
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
          </div>
        )}
      </Loaded>
    </section>
  );
}

function AdminStatusBox({ b, onDone }: { b: any; onDone: (x: any) => void }) {
  const { t } = useI18n();
  const [mode, setMode] = useState<"" | "cancel" | "complete">("");
  const [note, setNote] = useState("");
  const [amount, setAmount] = useState("");
  const a = useAction();
  const submit = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () =>
      onDone(
        await post(`/admin/bookings/${b.id}/status`, mode === "cancel" ? { to: "cancelled", note } : { to: "completed", final_amount: amount, note })
      )
    );
  };
  return (
    <div className="card stack">
      <b>{t("Override", "ওভাররাইড")}</b>
      <div className="row gap">
        <button className="btn danger ghost small" onClick={() => setMode("cancel")}>
          {t("Cancel booking", "বুকিং বাতিল")}
        </button>
        {b.status === "in_progress" && (
          <button className="btn ghost small" onClick={() => setMode("complete")}>
            {t("Mark completed", "সম্পন্ন করুন")}
          </button>
        )}
      </div>
      {mode && (
        <form className="stack" onSubmit={submit}>
          {mode === "complete" && (
            <label>
              {t("Cash collected (৳)", "নগদ গ্রহণ (৳)")}
              <input type="number" min="0" value={amount} onChange={(e) => setAmount(e.target.value)} required />
            </label>
          )}
          <label>
            {t("Note / reason", "নোট / কারণ")}
            <input value={note} onChange={(e) => setNote(e.target.value)} required={mode === "cancel"} />
          </label>
          <ErrorBox error={a.error} />
          <button className={`btn ${mode === "cancel" ? "danger" : "primary"}`} disabled={a.busy}>
            {t("Confirm", "নিশ্চিত")}
          </button>
        </form>
      )}
    </div>
  );
}

function PaymentBox({ b, onDone }: { b: any; onDone: (x: any) => void }) {
  const { t } = useI18n();
  const [amount, setAmount] = useState(String(Number(b.final_amount ?? 0)));
  const [status, setStatus] = useState(b.payment_status);
  const a = useAction();
  return (
    <form
      className="card stack"
      onSubmit={(e) => {
        e.preventDefault();
        a.run(async () => onDone(await patch(`/admin/bookings/${b.id}/payment`, { final_amount: amount, payment_status: status })));
      }}
    >
      <b>{t("Correct payment", "পেমেন্ট সংশোধন")}</b>
      <div className="row gap">
        <label>
          {t("Amount (৳)", "টাকা (৳)")}
          <input type="number" min="0" value={amount} onChange={(e) => setAmount(e.target.value)} />
        </label>
        <label>
          {t("Payment", "পরিশোধ")}
          <select value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="paid">{t("Paid", "পরিশোধিত")}</option>
            <option value="unpaid">{t("Unpaid", "অপরিশোধিত")}</option>
          </select>
        </label>
      </div>
      <ErrorBox error={a.error} />
      <button className="btn ghost" disabled={a.busy}>
        {t("Save correction", "সংশোধন সংরক্ষণ")}
      </button>
    </form>
  );
}
