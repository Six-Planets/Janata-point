// UC-14: approve or reject rent listings.
import { useState } from "react";
import { Link } from "react-router-dom";
import { get, post, qs } from "../../api";
import { useI18n } from "../../i18n";
import { Gallery } from "../../photos";
import { Empty, ErrorBox, Loaded, money, Pager, useAction, useLoad, when } from "../../ui";
import { useRentLabels } from "../Rent";

export function AdminRentals() {
  const { t } = useI18n();
  const { statuses } = useRentLabels();
  const [status, setStatus] = useState("pending");
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/admin/rentals${qs({ status, page })}`), [status, page]);
  return (
    <section>
      <h2>{t("Rent listings", "বাসা ভাড়ার বিজ্ঞাপন")}</h2>
      <div className="seg">
        {["pending", "approved", "rejected", "rented", ""].map((s) => (
          <button key={s} className={status === s ? "on" : ""} onClick={() => (setStatus(s), setPage(1))}>
            {s ? statuses[s] : t("All", "সব")}
          </button>
        ))}
      </div>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{status === "pending" ? t("Nothing to review. 👍", "যাচাই করার কিছু নেই। 👍") : t("No listings.", "কোনো বিজ্ঞাপন নেই।")}</Empty>
          ) : (
            <>
              <div className="list">
                {d.data.map((l: any) => (
                  <ReviewCard key={l.id + l.status} l={l} onDone={list.reload} />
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

function ReviewCard({ l, onDone }: { l: any; onDone: () => void }) {
  const { t } = useI18n();
  const { types, tenants, statuses } = useRentLabels();
  const [reason, setReason] = useState("");
  const [rejecting, setRejecting] = useState(false);
  const a = useAction();
  return (
    <div className="item stack">
      <div className="row between">
        <Link to={`/rentals/${l.id}`}>
          <b>{l.title}</b>
        </Link>
        <span className={`badge l-${l.status}`}>{statuses[l.status]}</span>
      </div>
      <Gallery urls={l.photos} />
      <div>
        <b>{money(l.rent_amount)}</b>/{t("month", "মাস")} · {t("advance", "অগ্রিম")} {money(l.advance_amount)} · {types[l.property_type]} · {l.bedrooms} {t("bed", "বেড")} ·{" "}
        {l.bathrooms} {t("bath", "বাথ")} · {tenants[l.tenant_type]}
      </div>
      <div className="muted">
        📍 {l.address}, {l.area_name}
      </div>
      {l.description && <div className="pre clamp">{l.description}</div>}
      <small className="muted">
        {t("Owner", "মালিক")}: {l.owner_name} · <a href={`tel:${l.contact_phone}`}>{l.contact_phone}</a> · {when(l.updated_at)} · 🙋 {l.enquiry_count}
      </small>
      {l.rejection_reason && <div className="error">{l.rejection_reason}</div>}
      {l.status === "pending" && (
        <>
          {rejecting ? (
            <div className="row gap">
              <input placeholder={t("What should the owner fix?", "মালিককে কী ঠিক করতে হবে?")} value={reason} onChange={(e) => setReason(e.target.value)} />
              <button className="btn danger small" disabled={a.busy || !reason.trim()} onClick={() => a.run(async () => (await post(`/admin/rentals/${l.id}/reject`, { reason }), onDone()))}>
                {t("Send back", "ফেরত পাঠান")}
              </button>
              <button className="btn ghost small" onClick={() => setRejecting(false)}>
                {t("Cancel", "বাতিল")}
              </button>
            </div>
          ) : (
            <div className="row gap">
              <button className="btn primary" disabled={a.busy} onClick={() => a.run(async () => (await post(`/admin/rentals/${l.id}/approve`), onDone()))}>
                ✅ {t("Approve", "অনুমোদন")}
              </button>
              <button className="btn danger ghost" onClick={() => setRejecting(true)}>
                ✖ {t("Reject", "প্রত্যাখ্যান")}
              </button>
            </div>
          )}
          <ErrorBox error={a.error} />
        </>
      )}
    </div>
  );
}
