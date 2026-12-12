import { useState } from "react";
import { Link } from "react-router-dom";
import { get, patch, qs } from "../../api";
import { useI18n, useStatusLabel } from "../../i18n";
import { Gallery } from "../../photos";
import { Badge, Empty, ErrorBox, Loaded, Pager, useAction, useLoad, when } from "../../ui";

export function Complaints() {
  const { t } = useI18n();
  const label = useStatusLabel();
  const [status, setStatus] = useState("open");
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/admin/complaints${qs({ status, page })}`), [status, page]);
  return (
    <section>
      <h2>{t("Complaints", "অভিযোগ")}</h2>
      <div className="seg">
        {["open", "in_progress", "resolved", "rejected", ""].map((s) => (
          <button key={s} className={status === s ? "on" : ""} onClick={() => (setStatus(s), setPage(1))}>
            {s ? (s === "in_progress" ? t("Handling", "প্রক্রিয়াধীন") : label(s)) : t("All", "সব")}
          </button>
        ))}
      </div>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("No complaints here.", "এখানে কোনো অভিযোগ নেই।")}</Empty>
          ) : (
            <>
              <div className="list">
                {d.data.map((c: any) => (
                  <ComplaintItem key={c.id + c.status} c={c} onDone={list.reload} />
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

function ComplaintItem({ c, onDone }: { c: any; onDone: () => void }) {
  const { t } = useI18n();
  const [status, setStatus] = useState(c.status);
  const [note, setNote] = useState(c.resolution_note || "");
  const a = useAction();
  const TYPES: Record<string, string> = {
    late: t("Late", "দেরি"),
    poor_work: t("Poor work", "খারাপ কাজ"),
    overcharge: t("Overcharged", "বেশি টাকা"),
    behaviour: t("Behaviour", "ব্যবহার"),
    other: t("Other", "অন্যান্য"),
  };
  return (
    <div className="item stack">
      <div className="row between">
        <b>
          {TYPES[c.type] || c.type} ·<Link to={`/bookings/${c.booking_id}`}>{c.booking_code}</Link>
        </b>
        <Badge status={c.status === "in_progress" ? "assigned" : c.status} />
      </div>
      <div>{c.description}</div>
      <Gallery urls={c.photo_urls || []} />
      <small className="muted">
        {c.customer_name} · <a href={`tel:${c.customer_phone}`}>{c.customer_phone}</a> · {when(c.created_at)}
      </small>
      <div className="row gap">
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="open">{t("Open", "খোলা")}</option>
          <option value="in_progress">{t("Handling", "প্রক্রিয়াধীন")}</option>
          <option value="resolved">{t("Resolved", "সমাধান")}</option>
          <option value="rejected">{t("Rejected", "প্রত্যাখ্যান")}</option>
        </select>
        <input placeholder={t("Resolution note (sent to customer)", "সমাধান নোট (গ্রাহককে যাবে)")} value={note} onChange={(e) => setNote(e.target.value)} />
        <button className="btn primary small" disabled={a.busy} onClick={() => a.run(async () => (await patch(`/admin/complaints/${c.id}`, { status, resolution_note: note }), onDone()))}>
          {t("Update", "হালনাগাদ")}
        </button>
      </div>
      <ErrorBox error={a.error} />
    </div>
  );
}

export function Users() {
  const { t } = useI18n();
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const [role, setRole] = useState("");
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/admin/users${qs({ q: search, role, page })}`), [search, role, page]);
  const a = useAction();
  const ROLES: Record<string, string> = { customer: t("Customer", "গ্রাহক"), worker: t("Worker", "কর্মী"), admin: t("Admin", "অ্যাডমিন") };
  return (
    <section>
      <h2>{t("Users", "ব্যবহারকারী")}</h2>
      <form
        className="row gap filters"
        onSubmit={(e) => {
          e.preventDefault();
          setSearch(q);
          setPage(1);
        }}
      >
        <select value={role} onChange={(e) => (setRole(e.target.value), setPage(1))}>
          <option value="">{t("All roles", "সব ভূমিকা")}</option>
          {Object.entries(ROLES).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
        <input placeholder={t("Name or phone", "নাম বা ফোন")} value={q} onChange={(e) => setQ(e.target.value)} />
        <button className="btn ghost">{t("Search", "খুঁজুন")}</button>
      </form>
      <ErrorBox error={a.error} />
      <Loaded state={list}>
        {(d: any) => (
          <>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>{t("Name", "নাম")}</th>
                    <th>{t("Phone", "ফোন")}</th>
                    <th>{t("Role", "ভূমিকা")}</th>
                    <th>{t("Status", "অবস্থা")}</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  {d.data.map((u: any) => (
                    <tr key={u.id}>
                      <td>{u.name || "—"}</td>
                      <td>{u.phone}</td>
                      <td>{ROLES[u.role]}</td>
                      <td>
                        <Badge status={u.status} />
                      </td>
                      <td>
                        {u.role !== "admin" && (
                          <button
                            className={`btn small ${u.status === "active" ? "danger ghost" : "ghost"}`}
                            disabled={a.busy}
                            onClick={() => a.run(async () => (await patch(`/admin/users/${u.id}`, { status: u.status === "active" ? "blocked" : "active" }), list.reload()))}
                          >
                            {u.status === "active" ? t("Block", "ব্লক") : t("Unblock", "আনব্লক")}
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pager page={d.page} perPage={d.per_page} total={d.total} onPage={setPage} />
          </>
        )}
      </Loaded>
    </section>
  );
}
