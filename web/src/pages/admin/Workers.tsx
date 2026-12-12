import { FormEvent, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { get, patch, post, qs } from "../../api";
import { useI18n } from "../../i18n";
import { Avatar, SinglePhoto } from "../../photos";
import { Empty, ErrorBox, Loaded, Pager, money, Stars, useAction, useLoad, when } from "../../ui";

export function Workers() {
  const { t } = useI18n();
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/admin/workers${qs({ q: search, page })}`), [search, page]);
  return (
    <section>
      <div className="row between">
        <h2>{t("Workers", "কর্মী")}</h2>
        <Link to="/workers/new" className="btn primary">
          + {t("Add worker", "কর্মী যোগ করুন")}
        </Link>
      </div>
      <form
        className="row gap filters"
        onSubmit={(e) => {
          e.preventDefault();
          setSearch(q);
          setPage(1);
        }}
      >
        <input placeholder={t("Name, phone or NID", "নাম, ফোন বা এনআইডি")} value={q} onChange={(e) => setQ(e.target.value)} />
        <button className="btn ghost">{t("Search", "খুঁজুন")}</button>
      </form>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("No workers yet. Add your first worker.", "এখনো কোনো কর্মী নেই। প্রথম কর্মী যোগ করুন।")}</Empty>
          ) : (
            <>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>{t("Name", "নাম")}</th>
                      <th>{t("Phone", "ফোন")}</th>
                      <th>{t("Rating", "রেটিং")}</th>
                      <th>{t("Jobs", "কাজ")}</th>
                      <th>{t("Due", "বাকি")}</th>
                      <th>{t("Status", "অবস্থা")}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {d.data.map((w: any) => (
                      <tr key={w.id}>
                        <td>
                          <Link to={`/workers/${w.id}`} className="row gap nowrap">
                            <Avatar url={w.photo_url} name={w.name} size={32} />
                            {w.name}
                          </Link>
                        </td>
                        <td>{w.phone}</td>
                        <td>{w.rating_count > 0 ? <Stars value={w.avg_rating} /> : "—"}</td>
                        <td>{w.completed_jobs}</td>
                        <td className={Number(w.due) > 0 ? "due" : ""}>{money(w.due)}</td>
                        <td>
                          {w.is_active ? (
                            <span className="badge s-active">{w.is_available ? t("Available", "প্রস্তুত") : t("Busy", "ব্যস্ত")}</span>
                          ) : (
                            <span className="badge s-cancelled">{t("Inactive", "নিষ্ক্রিয়")}</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <Pager page={d.page} perPage={d.per_page} total={d.total} onPage={setPage} />
            </>
          )
        }
      </Loaded>
    </section>
  );
}

function SkillPicker({ value, onChange }: { value: string[]; onChange: (v: string[]) => void }) {
  const { t, lang } = useI18n();
  const services = useLoad(() => get("/admin/services"));
  return (
    <fieldset>
      <legend>{t("Skills (services this worker can do)", "দক্ষতা (যে সেবা দিতে পারেন)")}</legend>
      <Loaded state={services}>
        {(list: any[]) =>
          list.length === 0 ? (
            <small className="muted">{t("Add services first (Services page).", "আগে সেবা যোগ করুন (সেবা পাতা)।")}</small>
          ) : (
            <div className="checks-grid">
              {list.map((s) => (
                <label key={s.id} className="radio">
                  <input
                    type="checkbox"
                    checked={value.includes(s.id)}
                    onChange={(e) => onChange(e.target.checked ? [...value, s.id] : value.filter((x) => x !== s.id))}
                  />
                  {lang === "en" ? s.name_en : s.name_bn}
                </label>
              ))}
            </div>
          )
        }
      </Loaded>
    </fieldset>
  );
}

function AreaSelect({ value, onChange }: { value: string; onChange: (v: string) => void }) {
  const { t, lang } = useI18n();
  const areas = useLoad(() => get("/admin/areas"));
  return (
    <label>
      {t("Home area", "বাসার এলাকা")}
      <select value={value} onChange={(e) => onChange(e.target.value)}>
        <option value="">—</option>
        {(areas.data || []).map((a: any) => (
          <option key={a.id} value={a.id}>
            {lang === "en" ? a.name_en : a.name_bn}
          </option>
        ))}
      </select>
    </label>
  );
}

export function NewWorker() {
  const { t } = useI18n();
  const nav = useNavigate();
  const [f, setF] = useState({ phone: "", name: "", nid_number: "", address: "", home_area_id: "", notes: "" });
  const [skills, setSkills] = useState<string[]>([]);
  const [photo, setPhoto] = useState<string | null>(null);
  const [nidPhoto, setNidPhoto] = useState<string | null>(null);
  const a = useAction();
  const set = (k: keyof typeof f) => (e: any) => setF({ ...f, [k]: e.target.value });
  const submit = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => {
      const w = await post("/admin/workers", { ...f, home_area_id: f.home_area_id || null, service_ids: skills, photo_url: photo, nid_photo_url: nidPhoto });
      nav(`/workers/${w.id}`, { replace: true });
    });
  };
  return (
    <section className="narrow">
      <Link to="/workers" className="back">
        ‹ {t("Workers", "কর্মী")}
      </Link>
      <form className="card stack" onSubmit={submit}>
        <h2>{t("Register a worker", "কর্মী নিবন্ধন")}</h2>
        <SinglePhoto value={photo} onChange={setPhoto} round label={t("Worker's photo (customers see it)", "কর্মীর ছবি (গ্রাহকরা দেখবেন)")} />
        <label>
          {t("Mobile number (used to log in)", "মোবাইল নম্বর (লগইনের জন্য)")}
          <input inputMode="tel" placeholder="01XXXXXXXXX" value={f.phone} onChange={set("phone")} required />
        </label>
        <label>
          {t("Full name", "পূর্ণ নাম")}
          <input value={f.name} onChange={set("name")} required />
        </label>
        <label>
          {t("NID number", "এনআইডি নম্বর")}
          <input value={f.nid_number} onChange={set("nid_number")} />
        </label>
        <SinglePhoto value={nidPhoto} onChange={setNidPhoto} label={t("NID card photo (admin only)", "এনআইডি কার্ডের ছবি (শুধু অ্যাডমিন)")} />
        <label>
          {t("Address", "ঠিকানা")}
          <input value={f.address} onChange={set("address")} />
        </label>
        <AreaSelect value={f.home_area_id} onChange={(v) => setF({ ...f, home_area_id: v })} />
        <SkillPicker value={skills} onChange={setSkills} />
        <label>
          {t("Admin notes", "অ্যাডমিন নোট")}
          <textarea value={f.notes} onChange={set("notes")} rows={2} />
        </label>
        <ErrorBox error={a.error} />
        <button className="btn primary" disabled={a.busy}>
          {t("Register worker", "নিবন্ধন করুন")}
        </button>
      </form>
    </section>
  );
}

export function WorkerDetail() {
  const { id } = useParams();
  const { t } = useI18n();
  const w = useLoad(() => get(`/admin/workers/${id}`), [id]);
  const bal = useLoad(() => get(`/admin/workers/${id}/balance`), [id]);
  return (
    <section>
      <Link to="/workers" className="back">
        ‹ {t("Workers", "কর্মী")}
      </Link>
      <Loaded state={w}>
        {(x: any) => (
          <div className="cols">
            <EditWorker key={x.id} w={x} onSaved={w.setData} />
            <div>
              <Loaded state={bal}>{(b: any) => <BalanceCard id={x.id} b={b} onDone={() => (bal.reload(), w.reload())} />}</Loaded>
              <Link to={`/bookings?worker_id=${x.id}`} className="btn ghost wide">
                {t("See this worker's jobs", "এই কর্মীর কাজ দেখুন")}
              </Link>
            </div>
          </div>
        )}
      </Loaded>
    </section>
  );
}

function EditWorker({ w, onSaved }: { w: any; onSaved: (x: any) => void }) {
  const { t } = useI18n();
  const [f, setF] = useState({
    name: w.name || "",
    nid_number: w.nid_number || "",
    address: w.address || "",
    home_area_id: w.home_area_id || "",
    notes: w.notes || "",
    is_active: w.is_active,
  });
  const [skills, setSkills] = useState<string[]>(w.service_ids);
  const [photo, setPhoto] = useState<string | null>(w.photo_url);
  const [nidPhoto, setNidPhoto] = useState<string | null>(w.nid_photo_url);
  const [saved, setSaved] = useState(false);
  const a = useAction();
  const set = (k: string) => (e: any) => setF({ ...f, [k]: e.target.value });
  return (
    <form
      className="card stack"
      onSubmit={(e) => {
        e.preventDefault();
        setSaved(false);
        a.run(async () => {
          onSaved(await patch(`/admin/workers/${w.id}`, { ...f, home_area_id: f.home_area_id || null, service_ids: skills, photo_url: photo, nid_photo_url: nidPhoto }));
          setSaved(true);
        });
      }}
    >
      <div className="row between">
        <h2>{w.name}</h2>
        {w.rating_count > 0 && (
          <span>
            <Stars value={w.avg_rating} /> ({w.rating_count})
          </span>
        )}
      </div>
      <div className="muted">
        {w.phone} · {w.completed_jobs} {t("jobs", "কাজ")} · {t("joined", "যোগদান")} {w.joined_at}
      </div>
      <SinglePhoto value={photo} onChange={setPhoto} round label={t("Worker's photo", "কর্মীর ছবি")} />
      <SinglePhoto value={nidPhoto} onChange={setNidPhoto} label={t("NID card photo (admin only)", "এনআইডি কার্ডের ছবি (শুধু অ্যাডমিন)")} />
      <label className="radio">
        <input type="checkbox" checked={f.is_active} onChange={(e) => setF({ ...f, is_active: e.target.checked })} />
        {t("Active (can be assigned jobs)", "সক্রিয় (কাজ দেওয়া যাবে)")}
      </label>
      <label>
        {t("Name", "নাম")}
        <input value={f.name} onChange={set("name")} />
      </label>
      <label>
        {t("NID number", "এনআইডি নম্বর")}
        <input value={f.nid_number} onChange={set("nid_number")} />
      </label>
      <label>
        {t("Address", "ঠিকানা")}
        <input value={f.address} onChange={set("address")} />
      </label>
      <AreaSelect value={f.home_area_id} onChange={(v) => setF({ ...f, home_area_id: v })} />
      <SkillPicker value={skills} onChange={setSkills} />
      <label>
        {t("Admin notes", "অ্যাডমিন নোট")}
        <textarea value={f.notes} onChange={set("notes")} rows={2} />
      </label>
      <ErrorBox error={a.error} />
      {saved && <div className="ok">{t("Saved", "সংরক্ষিত")}</div>}
      <button className="btn primary" disabled={a.busy}>
        {t("Save", "সংরক্ষণ")}
      </button>
    </form>
  );
}

function BalanceCard({ id, b, onDone }: { id: string; b: any; onDone: () => void }) {
  const { t } = useI18n();
  const [amount, setAmount] = useState("");
  const [method, setMethod] = useState("cash");
  const [reference, setReference] = useState("");
  const a = useAction();
  return (
    <div className={`card stack ${Number(b.due) > 0 ? "warn" : ""}`}>
      <b>{t("Commission balance", "কমিশন হিসাব")}</b>
      <div className="stats small">
        <div className="stat">
          <small>{t("Earned", "অর্জিত")}</small>
          <b>{money(b.commission_earned)}</b>
        </div>
        <div className="stat">
          <small>{t("Paid", "পরিশোধিত")}</small>
          <b>{money(b.settled)}</b>
        </div>
        <div className="stat">
          <small>{t("Due", "বাকি")}</small>
          <b>{money(b.due)}</b>
        </div>
      </div>
      <form
        className="stack"
        onSubmit={(e) => {
          e.preventDefault();
          a.run(async () => {
            await post(`/admin/workers/${id}/settlements`, { amount, method, reference });
            setAmount("");
            setReference("");
            onDone();
          });
        }}
      >
        <div className="row gap">
          <label>
            {t("Amount received (৳)", "প্রাপ্ত টাকা (৳)")}
            <input type="number" step="1" value={amount} onChange={(e) => setAmount(e.target.value)} required />
          </label>
          <label>
            {t("Method", "মাধ্যম")}
            <select value={method} onChange={(e) => setMethod(e.target.value)}>
              <option value="cash">{t("Cash", "নগদ টাকা")}</option>
              <option value="bkash">bKash</option>
              <option value="nagad">Nagad</option>
              <option value="bank">{t("Bank", "ব্যাংক")}</option>
              <option value="adjustment">{t("Adjustment (can be negative)", "সমন্বয় (ঋণাত্মক হতে পারে)")}</option>
            </select>
          </label>
        </div>
        <input placeholder={t("Reference / TrxID (optional)", "রেফারেন্স / TrxID (ঐচ্ছিক)")} value={reference} onChange={(e) => setReference(e.target.value)} />
        <ErrorBox error={a.error} />
        <button className="btn primary" disabled={a.busy}>
          {t("Record payment", "পরিশোধ রেকর্ড করুন")}
        </button>
      </form>
      {b.settlements.length > 0 && (
        <ul className="audit">
          {b.settlements.map((s: any) => (
            <li key={s.id}>
              <small className="muted">{when(s.created_at)}</small> {s.method} <b>{money(s.amount)}</b> {s.reference && <small className="muted">({s.reference})</small>}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
