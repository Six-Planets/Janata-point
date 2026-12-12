import { FormEvent, useState } from "react";
import { get, patch, post } from "../../api";
import { useI18n } from "../../i18n";
import { SinglePhoto } from "../../photos";
import { Empty, ErrorBox, Loaded, priceText, useAction, useLoad } from "../../ui";

export function Catalog() {
  const { t } = useI18n();
  const [tab, setTab] = useState<"services" | "categories" | "areas">("services");
  return (
    <section>
      <h2>{t("Services & areas", "সেবা ও এলাকা")}</h2>
      <div className="seg">
        <button className={tab === "services" ? "on" : ""} onClick={() => setTab("services")}>
          {t("Services", "সেবা")}
        </button>
        <button className={tab === "categories" ? "on" : ""} onClick={() => setTab("categories")}>
          {t("Categories & commission", "বিভাগ ও কমিশন")}
        </button>
        <button className={tab === "areas" ? "on" : ""} onClick={() => setTab("areas")}>
          {t("Areas", "এলাকা")}
        </button>
      </div>
      {tab === "services" && <Services />}
      {tab === "categories" && <Categories />}
      {tab === "areas" && <Areas />}
    </section>
  );
}

const emptyService = {
  category_id: "",
  name_bn: "",
  name_en: "",
  description_bn: "",
  description_en: "",
  included_bn: "",
  included_en: "",
  price_type: "fixed",
  price_min: "",
  price_max: "",
  price_unit_bn: "",
  price_unit_en: "",
};

function ServiceForm({ initial, categories, onSaved, onCancel }: { initial?: any; categories: any[]; onSaved: () => void; onCancel: () => void }) {
  const { t, lang } = useI18n();
  const [f, setF] = useState<any>(
    initial
      ? {
          ...emptyService,
          ...initial,
          description_bn: initial.description_bn || "",
          description_en: initial.description_en || "",
          included_bn: (initial.included_bn || []).join("\n"),
          included_en: (initial.included_en || []).join("\n"),
          price_min: String(Number(initial.price_min)),
          price_max: initial.price_max ? String(Number(initial.price_max)) : "",
          price_unit_bn: initial.price_unit_bn || "",
          price_unit_en: initial.price_unit_en || "",
        }
      : { ...emptyService, category_id: categories[0]?.id || "" }
  );
  const [image, setImage] = useState<string | null>(initial?.image_url || null);
  const a = useAction();
  const set = (k: string) => (e: any) => setF({ ...f, [k]: e.target.value });
  const lines = (s: string) => s.split("\n").map((x) => x.trim()).filter(Boolean);

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const body = {
      category_id: f.category_id,
      name_bn: f.name_bn,
      name_en: f.name_en,
      description_bn: f.description_bn,
      description_en: f.description_en,
      included_bn: lines(f.included_bn),
      included_en: lines(f.included_en),
      price_type: f.price_type,
      price_min: f.price_min,
      price_max: f.price_type === "range" ? f.price_max : null,
      price_unit_bn: f.price_unit_bn,
      price_unit_en: f.price_unit_en,
      image_url: image,
    };
    a.run(async () => {
      if (initial) await patch(`/admin/services/${initial.id}`, body);
      else await post("/admin/services", body);
      onSaved();
    });
  };

  return (
    <form className="card stack" onSubmit={submit}>
      <b>{initial ? t("Edit service", "সেবা সম্পাদনা") : t("New service", "নতুন সেবা")}</b>
      <SinglePhoto value={image} onChange={setImage} label={t("Service picture (shown to customers)", "সেবার ছবি (গ্রাহকরা দেখবেন)")} />
      <label>
        {t("Category", "বিভাগ")}
        <select value={f.category_id} onChange={set("category_id")} required>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {lang === "en" ? c.name_en : c.name_bn}
            </option>
          ))}
        </select>
      </label>
      <div className="row gap">
        <label>
          {t("Name (Bangla)", "নাম (বাংলা)")}
          <input value={f.name_bn} onChange={set("name_bn")} required />
        </label>
        <label>
          {t("Name (English)", "নাম (ইংরেজি)")}
          <input value={f.name_en} onChange={set("name_en")} required />
        </label>
      </div>
      <div className="row gap">
        <label>
          {t("Description (Bangla)", "বিবরণ (বাংলা)")}
          <textarea value={f.description_bn} onChange={set("description_bn")} rows={2} />
        </label>
        <label>
          {t("Description (English)", "বিবরণ (ইংরেজি)")}
          <textarea value={f.description_en} onChange={set("description_en")} rows={2} />
        </label>
      </div>
      <div className="row gap">
        <label>
          {t("Included, one per line (Bangla)", "যা অন্তর্ভুক্ত, প্রতি লাইনে একটি (বাংলা)")}
          <textarea value={f.included_bn} onChange={set("included_bn")} rows={3} />
        </label>
        <label>
          {t("Included, one per line (English)", "যা অন্তর্ভুক্ত, প্রতি লাইনে একটি (ইংরেজি)")}
          <textarea value={f.included_en} onChange={set("included_en")} rows={3} />
        </label>
      </div>
      <div className="row gap">
        <label>
          {t("Price type", "দামের ধরন")}
          <select value={f.price_type} onChange={set("price_type")}>
            <option value="fixed">{t("Fixed", "নির্ধারিত")}</option>
            <option value="range">{t("Range (min–max)", "সীমা (কম–বেশি)")}</option>
            <option value="inspection">{t("Visit charge + inspection", "ভিজিট চার্জ + পরীক্ষা")}</option>
          </select>
        </label>
        <label>
          {f.price_type === "fixed" ? t("Price (৳)", "দাম (৳)") : f.price_type === "range" ? t("Min (৳)", "সর্বনিম্ন (৳)") : t("Visit charge (৳)", "ভিজিট চার্জ (৳)")}
          <input type="number" min="0" value={f.price_min} onChange={set("price_min")} required />
        </label>
        {f.price_type === "range" && (
          <label>
            {t("Max (৳)", "সর্বোচ্চ (৳)")}
            <input type="number" min="0" value={f.price_max} onChange={set("price_max")} required />
          </label>
        )}
      </div>
      <div className="row gap">
        <label>
          {t("Unit (Bangla)", "একক (বাংলা)")}
          <input placeholder="প্রতি ভিজিট" value={f.price_unit_bn} onChange={set("price_unit_bn")} />
        </label>
        <label>
          {t("Unit (English)", "একক (ইংরেজি)")}
          <input placeholder="per visit" value={f.price_unit_en} onChange={set("price_unit_en")} />
        </label>
      </div>
      <ErrorBox error={a.error} />
      <div className="row gap">
        <button className="btn primary" disabled={a.busy}>
          {t("Save", "সংরক্ষণ")}
        </button>
        <button type="button" className="btn ghost" onClick={onCancel}>
          {t("Cancel", "বাতিল")}
        </button>
      </div>
    </form>
  );
}

function Services() {
  const { t, lang } = useI18n();
  const cats = useLoad(() => get("/admin/categories"));
  const list = useLoad(() => get("/admin/services"));
  const [editing, setEditing] = useState<any>(null);
  const a = useAction();
  const toggle = (s: any) => a.run(async () => (await patch(`/admin/services/${s.id}`, { is_active: !s.is_active }), list.reload()));
  const catName = (id: string) => {
    const c = cats.data?.find((x: any) => x.id === id);
    return c ? (lang === "en" ? c.name_en : c.name_bn) : "";
  };
  const done = () => (setEditing(null), list.reload());

  return (
    <>
      {editing ? (
        <ServiceForm initial={editing === "new" ? undefined : editing} categories={cats.data || []} onSaved={done} onCancel={() => setEditing(null)} />
      ) : (
        <button className="btn primary" onClick={() => setEditing("new")} disabled={!cats.data?.length}>
          + {t("Add service", "সেবা যোগ করুন")}
        </button>
      )}
      <ErrorBox error={a.error} />
      <Loaded state={list}>
        {(rows: any[]) =>
          rows.length === 0 ? (
            <Empty>{t("No services yet. Add the services you offer.", "এখনো কোনো সেবা নেই। আপনার সেবাগুলো যোগ করুন।")}</Empty>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>{t("Service", "সেবা")}</th>
                    <th>{t("Category", "বিভাগ")}</th>
                    <th>{t("Price", "দাম")}</th>
                    <th>{t("Shown", "দৃশ্যমান")}</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((s) => (
                    <tr key={s.id} className={s.is_active ? "" : "dim"}>
                      <td>
                        {s.name_bn}
                        <br />
                        <small className="muted">{s.name_en}</small>
                      </td>
                      <td>{catName(s.category_id)}</td>
                      <td>{priceText(s, t)}</td>
                      <td>
                        <label className="switch">
                          <input type="checkbox" checked={s.is_active} onChange={() => toggle(s)} />
                          <span />
                        </label>
                      </td>
                      <td>
                        <button className="btn ghost small" onClick={() => setEditing(s)}>
                          {t("Edit", "সম্পাদনা")}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        }
      </Loaded>
    </>
  );
}

function CategoryRow({ c, onSaved }: { c: any; onSaved: () => void }) {
  const { t } = useI18n();
  const [type, setType] = useState(c.commission_type);
  const [value, setValue] = useState(String(Number(c.commission_value)));
  const a = useAction();
  const dirty = type !== c.commission_type || Number(value) !== Number(c.commission_value);
  return (
    <tr className={c.is_active ? "" : "dim"}>
      <td>
        {c.name_bn}
        <br />
        <small className="muted">{c.name_en}</small>
      </td>
      <td>
        <div className="row gap nowrap">
          <input type="number" min="0" className="w80" value={value} onChange={(e) => setValue(e.target.value)} />
          <select value={type} onChange={(e) => setType(e.target.value)}>
            <option value="percent">%</option>
            <option value="flat">{t("৳ flat", "৳ নির্দিষ্ট")}</option>
          </select>
        </div>
        <ErrorBox error={a.error} />
      </td>
      <td>
        <label className="switch">
          <input type="checkbox" checked={c.is_active} onChange={() => a.run(async () => (await patch(`/admin/categories/${c.id}`, { is_active: !c.is_active }), onSaved()))} />
          <span />
        </label>
      </td>
      <td>
        {dirty && (
          <button className="btn primary small" disabled={a.busy} onClick={() => a.run(async () => (await patch(`/admin/categories/${c.id}`, { commission_type: type, commission_value: value }), onSaved()))}>
            {t("Save", "সংরক্ষণ")}
          </button>
        )}
      </td>
    </tr>
  );
}

function Categories() {
  const { t } = useI18n();
  const list = useLoad(() => get("/admin/categories"));
  const [f, setF] = useState({ slug: "", name_bn: "", name_en: "", commission_type: "percent", commission_value: "10" });
  const a = useAction();
  const set = (k: string) => (e: any) => setF({ ...f, [k]: e.target.value });
  return (
    <>
      <p className="muted">{t("Commission is taken from each completed job in the category.", "প্রতিটি সম্পন্ন কাজ থেকে বিভাগ অনুযায়ী কমিশন নেওয়া হয়।")}</p>
      <Loaded state={list}>
        {(rows: any[]) => (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>{t("Category", "বিভাগ")}</th>
                  <th>{t("Commission", "কমিশন")}</th>
                  <th>{t("Shown", "দৃশ্যমান")}</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {rows.map((c) => (
                  <CategoryRow key={c.id + c.updated_at} c={c} onSaved={list.reload} />
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Loaded>
      <form
        className="card stack"
        onSubmit={(e) => {
          e.preventDefault();
          a.run(async () => {
            await post("/admin/categories", f);
            setF({ slug: "", name_bn: "", name_en: "", commission_type: "percent", commission_value: "10" });
            list.reload();
          });
        }}
      >
        <b>{t("New category", "নতুন বিভাগ")}</b>
        <div className="row gap">
          <label>
            {t("Name (Bangla)", "নাম (বাংলা)")}
            <input value={f.name_bn} onChange={set("name_bn")} required />
          </label>
          <label>
            {t("Name (English)", "নাম (ইংরেজি)")}
            <input value={f.name_en} onChange={(e) => setF({ ...f, name_en: e.target.value, slug: e.target.value.toLowerCase().trim().replace(/[^a-z0-9]+/g, "-") })} required />
          </label>
        </div>
        <ErrorBox error={a.error} />
        <button className="btn ghost" disabled={a.busy}>
          + {t("Add category", "বিভাগ যোগ করুন")}
        </button>
      </form>
    </>
  );
}

function Areas() {
  const { t } = useI18n();
  const list = useLoad(() => get("/admin/areas"));
  const [f, setF] = useState({ name_bn: "", name_en: "" });
  const a = useAction();
  return (
    <>
      <p className="muted">{t("Customers choose one of these areas when booking.", "বুকিংয়ের সময় গ্রাহক এই এলাকাগুলোর একটি বেছে নেন।")}</p>
      <ErrorBox error={a.error} />
      <Loaded state={list}>
        {(rows: any[]) =>
          rows.length === 0 ? (
            <Empty>{t("No areas yet. Customers cannot book until you add at least one.", "এখনো এলাকা নেই। অন্তত একটি এলাকা যোগ না করা পর্যন্ত গ্রাহক বুক করতে পারবেন না।")}</Empty>
          ) : (
            <div className="list">
              {rows.map((r) => (
                <div key={r.id} className={`item row between ${r.is_active ? "" : "dim"}`}>
                  <span>
                    {r.name_bn} <small className="muted">/ {r.name_en}</small>
                  </span>
                  <label className="switch">
                    <input type="checkbox" checked={r.is_active} onChange={() => a.run(async () => (await patch(`/admin/areas/${r.id}`, { is_active: !r.is_active }), list.reload()))} />
                    <span />
                  </label>
                </div>
              ))}
            </div>
          )
        }
      </Loaded>
      <form
        className="card row gap"
        onSubmit={(e) => {
          e.preventDefault();
          a.run(async () => {
            await post("/admin/areas", f);
            setF({ name_bn: "", name_en: "" });
            list.reload();
          });
        }}
      >
        <label>
          {t("Name (Bangla)", "নাম (বাংলা)")}
          <input value={f.name_bn} onChange={(e) => setF({ ...f, name_bn: e.target.value })} required />
        </label>
        <label>
          {t("Name (English)", "নাম (ইংরেজি)")}
          <input value={f.name_en} onChange={(e) => setF({ ...f, name_en: e.target.value })} required />
        </label>
        <button className="btn primary" disabled={a.busy}>
          + {t("Add area", "এলাকা যোগ করুন")}
        </button>
      </form>
    </>
  );
}
