// Home rent (SRS UC-13..15): browse, detail + enquire, my listings, post/edit.
import { FormEvent, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api, fileUrl, get, patch, post, qs } from "../api";
import { useAuth } from "../auth";
import { useI18n } from "../i18n";
import { currentPosition, DEFAULT_CENTER, LatLng, MapView } from "../MapView";
import { Gallery, PhotoPicker } from "../photos";
import { Empty, ErrorBox, Loaded, money, Pager, useAction, useLoad, when } from "../ui";

export function useRentLabels() {
  const { t } = useI18n();
  const types: Record<string, string> = {
    flat: t("Flat", "ফ্ল্যাট"),
    house: t("House", "বাড়ি"),
    room: t("Room", "রুম"),
    sublet: t("Sublet", "সাবলেট"),
    shop: t("Shop", "দোকান"),
    office: t("Office", "অফিস"),
  };
  const tenants: Record<string, string> = {
    family: t("Family", "পরিবার"),
    bachelor: t("Bachelor", "ব্যাচেলর"),
    any: t("Anyone", "যে কেউ"),
  };
  const statuses: Record<string, string> = {
    pending: t("Waiting for approval", "অনুমোদনের অপেক্ষায়"),
    approved: t("Live", "প্রকাশিত"),
    rejected: t("Needs changes", "পরিবর্তন দরকার"),
    rented: t("Rented", "ভাড়া হয়ে গেছে"),
    archived: t("Deleted", "মুছে ফেলা"),
  };
  return { types, tenants, statuses };
}

export function ListingCard({ l, to }: { l: any; to: string }) {
  const { t } = useI18n();
  const { types, tenants, statuses } = useRentLabels();
  return (
    <Link to={to} className="listing-card">
      <div className="cover">
        {l.photos[0] ? <img src={fileUrl(l.photos[0])} alt="" loading="lazy" /> : <span>🏠</span>}
        {l.photos.length > 1 && <small className="count">📷 {l.photos.length}</small>}
      </div>
      <div className="body">
        <div className="row between">
          <b className="price">
            {money(l.rent_amount)}
            <small className="muted">/{t("month", "মাস")}</small>
          </b>
          {l.status !== "approved" && <span className={`badge l-${l.status}`}>{statuses[l.status]}</span>}
        </div>
        <div className="clamp">{l.title}</div>
        <small className="muted">
          {types[l.property_type]} · {l.bedrooms} {t("bed", "বেড")} · {l.bathrooms} {t("bath", "বাথ")} · {tenants[l.tenant_type]}
        </small>
        <small className="muted">📍 {l.area_name}</small>
      </div>
    </Link>
  );
}

export function RentBrowse() {
  const { t } = useI18n();
  const { types, tenants } = useRentLabels();
  const areas = useLoad(() => get("/areas"));
  const [f, setF] = useState({ area_id: "", type: "", tenant_type: "", max_rent: "", bedrooms: "" });
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/rentals${qs({ ...f, page })}`), [JSON.stringify(f), page]);
  const set = (k: string) => (e: any) => (setF({ ...f, [k]: e.target.value }), setPage(1));
  return (
    <section>
      <div className="row between">
        <h2>{t("Homes for rent", "ভাড়ার বাসা")}</h2>
        <Link to="/rent/mine" className="btn ghost small">
          🏠 {t("My listings", "আমার বিজ্ঞাপন")}
        </Link>
      </div>
      <Link to="/rent/new" className="cta">
        ➕ {t("Have a home to rent out? List it free", "ভাড়া দেওয়ার বাসা আছে? বিনামূল্যে বিজ্ঞাপন দিন")}
      </Link>
      <div className="filters grid-filters">
        <select value={f.area_id} onChange={set("area_id")}>
          <option value="">{t("All areas", "সব এলাকা")}</option>
          {(areas.data || []).map((a: any) => (
            <option key={a.id} value={a.id}>
              {a.name}
            </option>
          ))}
        </select>
        <select value={f.type} onChange={set("type")}>
          <option value="">{t("Any type", "যেকোনো ধরন")}</option>
          {Object.entries(types).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
        <select value={f.tenant_type} onChange={set("tenant_type")}>
          <option value="">{t("For anyone", "সবার জন্য")}</option>
          <option value="family">{tenants.family}</option>
          <option value="bachelor">{tenants.bachelor}</option>
        </select>
        <select value={f.bedrooms} onChange={set("bedrooms")}>
          <option value="">{t("Any bedrooms", "যেকোনো বেড")}</option>
          {[1, 2, 3, 4].map((n) => (
            <option key={n} value={n}>
              {n}+ {t("bed", "বেড")}
            </option>
          ))}
        </select>
        <input type="number" min="0" placeholder={t("Max rent ৳", "সর্বোচ্চ ভাড়া ৳")} value={f.max_rent} onChange={set("max_rent")} />
      </div>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("No homes match. Try fewer filters.", "কোনো বাসা মেলেনি। কম ফিল্টার দিয়ে দেখুন।")}</Empty>
          ) : (
            <>
              <div className="listing-grid">
                {d.data.map((l: any) => (
                  <ListingCard key={l.id} l={l} to={`/rent/${l.id}`} />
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

export function ListingDetail() {
  const { id } = useParams();
  const { t } = useI18n();
  const { me } = useAuth();
  const nav = useNavigate();
  const { types, tenants, statuses } = useRentLabels();
  const l = useLoad(() => get(`/rentals/${id}`), [id]);
  const [message, setMessage] = useState("");
  const a = useAction();
  const isOwner = l.data && me && l.data.owner_id === me.id;
  const isAdmin = me?.role === "admin";
  const enquiries = useLoad(() => (isOwner ? get(`/me/rentals/${id}/enquiries`) : Promise.resolve([])), [id, isOwner]);

  const enquire = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => {
      const r = await post(`/rentals/${id}/enquiries`, { message });
      l.setData({ ...l.data, contact_phone: r.contact_phone, has_enquired: true });
    });
  };

  return (
    <section className="narrow">
      <button className="back link" onClick={() => nav(-1)}>
        ‹ {t("Back", "ফিরে যান")}
      </button>
      <Loaded state={l}>
        {(x: any) => (
          <>
            <Gallery urls={x.photos} big />
            <div className="card stack">
              {x.status !== "approved" && (
                <div className={x.status === "rejected" ? "error" : "notice"}>
                  {statuses[x.status]}
                  {x.rejection_reason && `: ${x.rejection_reason}`}
                </div>
              )}
              <div className="price big">
                {money(x.rent_amount)}
                <small className="muted"> /{t("month", "মাস")}</small>
              </div>
              <h2>{x.title}</h2>
              <div className="facts">
                <span>🏠 {types[x.property_type]}</span>
                <span>🛏️ {x.bedrooms} {t("bedrooms", "বেডরুম")}</span>
                <span>🚿 {x.bathrooms} {t("bathrooms", "বাথরুম")}</span>
                {x.size_sqft && <span>📐 {x.size_sqft} sq ft</span>}
                <span>👪 {tenants[x.tenant_type]}</span>
              </div>
              <div>
                {t("Advance", "অগ্রিম")}: <b>{money(x.advance_amount)}</b> · {t("Available from", "যেদিন থেকে")}: <b>{x.available_from}</b>
              </div>
              <div>
                📍 {x.address}, {x.area_name}
              </div>
              {x.description && <p className="pre">{x.description}</p>}
              <small className="muted">
                {t("Posted", "প্রকাশ")} {when(x.created_at)} · 👁 {x.view_count}
              </small>
              <MapView pins={[{ lat: x.lat, lng: x.lng, color: "#2563eb" }]} height={220} />
            </div>

            {!isOwner && !isAdmin && x.status === "approved" && (
              <div className="card stack">
                {x.contact_phone ? (
                  <>
                    <b>{t("Owner's number", "মালিকের নম্বর")}</b>
                    <a className="btn primary wide big" href={`tel:${x.contact_phone}`}>
                      📞 {x.contact_phone}
                    </a>
                  </>
                ) : (
                  <form className="stack" onSubmit={enquire}>
                    <b>{t("Interested?", "আগ্রহী?")}</b>
                    <textarea
                      placeholder={t("Message to the owner (optional), e.g. when can I visit?", "মালিককে বার্তা (ঐচ্ছিক), যেমন: কবে দেখতে আসতে পারি?")}
                      value={message}
                      onChange={(e) => setMessage(e.target.value)}
                      rows={2}
                    />
                    <ErrorBox error={a.error} />
                    <button className="btn primary wide big" disabled={a.busy}>
                      {t("Show owner's number", "মালিকের নম্বর দেখুন")}
                    </button>
                    <small className="muted">{t("The owner will see that you are interested.", "মালিক জানতে পারবেন যে আপনি আগ্রহী।")}</small>
                  </form>
                )}
              </div>
            )}

            {isOwner && <OwnerTools x={x} onChange={l.setData} enquiries={enquiries.data || []} />}
          </>
        )}
      </Loaded>
    </section>
  );
}

function OwnerTools({ x, onChange, enquiries }: { x: any; onChange: (v: any) => void; enquiries: any[] }) {
  const { t } = useI18n();
  const nav = useNavigate();
  const a = useAction();
  return (
    <>
      <div className="card stack">
        <b>{t("Your listing", "আপনার বিজ্ঞাপন")}</b>
        <div className="row gap">
          {x.status !== "rented" && (
            <Link to={`/rent/${x.id}/edit`} className="btn ghost">
              ✏️ {t("Edit", "সম্পাদনা")}
            </Link>
          )}
          {x.status === "approved" && (
            <button className="btn ghost" disabled={a.busy} onClick={() => a.run(async () => onChange(await post(`/me/rentals/${x.id}/mark-rented`)))}>
              ✅ {t("Mark as rented", "ভাড়া হয়ে গেছে")}
            </button>
          )}
          <button
            className="btn danger ghost"
            disabled={a.busy}
            onClick={() =>
              confirm(t("Delete this listing?", "বিজ্ঞাপনটি মুছবেন?")) &&
              a.run(async () => {
                await api("DELETE", `/me/rentals/${x.id}`);
                nav("/rent/mine", { replace: true });
              })
            }
          >
            🗑️ {t("Delete", "মুছুন")}
          </button>
        </div>
        <small className="muted">{t("Editing sends the listing to the admin for approval again.", "সম্পাদনা করলে বিজ্ঞাপনটি আবার অ্যাডমিনের অনুমোদনে যাবে।")}</small>
        <ErrorBox error={a.error} />
      </div>
      <div className="card">
        <b>
          {t("People interested", "আগ্রহী ব্যক্তিরা")} ({enquiries.length})
        </b>
        {enquiries.length === 0 ? (
          <p className="muted">{t("No enquiries yet.", "এখনো কেউ যোগাযোগ করেননি।")}</p>
        ) : (
          <div className="list">
            {enquiries.map((e) => (
              <div key={e.id} className="item row between">
                <div>
                  <b>{e.customer_name}</b> <small className="muted">{when(e.created_at)}</small>
                  {e.message && <div>{e.message}</div>}
                </div>
                <a className="btn primary small" href={`tel:${e.customer_phone}`}>
                  📞 {t("Call", "কল")}
                </a>
              </div>
            ))}
          </div>
        )}
      </div>
    </>
  );
}

export function MyListings() {
  const { t } = useI18n();
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/me/rentals${qs({ page })}`), [page]);
  return (
    <section>
      <Link to="/rent" className="back">
        ‹ {t("Homes for rent", "ভাড়ার বাসা")}
      </Link>
      <div className="row between">
        <h2>{t("My listings", "আমার বিজ্ঞাপন")}</h2>
        <Link to="/rent/new" className="btn primary">
          + {t("New listing", "নতুন বিজ্ঞাপন")}
        </Link>
      </div>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("You have no listings. Post your home for free.", "আপনার কোনো বিজ্ঞাপন নেই। বিনামূল্যে বাসার বিজ্ঞাপন দিন।")}</Empty>
          ) : (
            <>
              <div className="listing-grid">
                {d.data.map((l: any) => (
                  <div key={l.id}>
                    <ListingCard l={l} to={`/rent/${l.id}`} />
                    <small className="muted">
                      👁 {l.view_count} · 🙋 {l.enquiry_count} {t("interested", "আগ্রহী")}
                    </small>
                  </div>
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

export function ListingForm() {
  const { id } = useParams();
  const { t } = useI18n();
  const nav = useNavigate();
  const { types, tenants } = useRentLabels();
  const areas = useLoad(() => get("/areas"));
  const existing = useLoad(() => (id ? get(`/rentals/${id}`) : Promise.resolve(null)), [id]);
  if (id && !existing.data) return <Loaded state={existing}>{() => null}</Loaded>;
  return <ListingFormInner key={id || "new"} initial={existing.data} areas={areas.data || []} types={types} tenants={tenants} onDone={(lid: string) => nav(`/rent/${lid}`, { replace: true })} t={t} />;
}

function ListingFormInner({ initial, areas, types, tenants, onDone, t }: any) {
  const today = new Date().toISOString().slice(0, 10);
  const [f, setF] = useState<any>(
    initial
      ? {
          title: initial.title,
          property_type: initial.property_type,
          tenant_type: initial.tenant_type,
          bedrooms: String(initial.bedrooms),
          bathrooms: String(initial.bathrooms),
          size_sqft: initial.size_sqft ? String(initial.size_sqft) : "",
          rent_amount: String(Number(initial.rent_amount)),
          advance_amount: String(Number(initial.advance_amount)),
          available_from: initial.available_from,
          area_id: initial.area_id,
          address: initial.address,
          description: initial.description || "",
          contact_phone: initial.contact_phone || "",
        }
      : { title: "", property_type: "flat", tenant_type: "any", bedrooms: "2", bathrooms: "1", size_sqft: "", rent_amount: "", advance_amount: "", available_from: today, area_id: "", address: "", description: "", contact_phone: "" }
  );
  const [pin, setPin] = useState<LatLng | null>(initial ? { lat: initial.lat, lng: initial.lng } : null);
  const [center, setCenter] = useState<LatLng>(initial ? { lat: initial.lat, lng: initial.lng } : DEFAULT_CENTER);
  const [photos, setPhotos] = useState<string[]>(initial?.photos || []);
  const a = useAction();
  const set = (k: string) => (e: any) => setF({ ...f, [k]: e.target.value });

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!pin) return a.setError(t("Tap the map to mark the home's location.", "ম্যাপে ট্যাপ করে বাসার অবস্থান চিহ্নিত করুন।"));
    const body = {
      ...f,
      bedrooms: Number(f.bedrooms || 0),
      bathrooms: Number(f.bathrooms || 0),
      size_sqft: f.size_sqft ? Number(f.size_sqft) : null,
      advance_amount: f.advance_amount || "0",
      contact_phone: f.contact_phone || null,
      location: pin,
      photo_urls: photos,
    };
    a.run(async () => {
      const r = initial ? await patch(`/me/rentals/${initial.id}`, body) : await post("/rentals", body);
      onDone(r.id);
    });
  };

  return (
    <section className="narrow">
      <form className="stack" onSubmit={submit}>
        <h2>{initial ? t("Edit listing", "বিজ্ঞাপন সম্পাদনা") : t("List your home for rent", "বাসা ভাড়ার বিজ্ঞাপন দিন")}</h2>
        <div className="notice">{t("The admin checks every listing before it goes live (usually within a day).", "প্রতিটি বিজ্ঞাপন প্রকাশের আগে অ্যাডমিন যাচাই করেন (সাধারণত এক দিনের মধ্যে)।")}</div>

        <div className="card stack">
          <div className="step-title">
            <span>1</span> {t("Photos", "ছবি")}
          </div>
          <PhotoPicker value={photos} onChange={setPhotos} max={10} />
        </div>

        <div className="card stack">
          <div className="step-title">
            <span>2</span> {t("About the home", "বাসার বিবরণ")}
          </div>
          <label>
            {t("Title", "শিরোনাম")}
            <input placeholder={t("e.g. 2-bed flat near the market", "যেমন: বাজারের কাছে ২ বেডের ফ্ল্যাট")} value={f.title} onChange={set("title")} required />
          </label>
          <div className="row gap">
            <label>
              {t("Type", "ধরন")}
              <select value={f.property_type} onChange={set("property_type")}>
                {Object.entries(types).map(([k, v]: any) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </select>
            </label>
            <label>
              {t("For", "কার জন্য")}
              <select value={f.tenant_type} onChange={set("tenant_type")}>
                {Object.entries(tenants).map(([k, v]: any) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </select>
            </label>
          </div>
          <div className="row gap">
            <label>
              {t("Bedrooms", "বেডরুম")}
              <input type="number" min="0" value={f.bedrooms} onChange={set("bedrooms")} />
            </label>
            <label>
              {t("Bathrooms", "বাথরুম")}
              <input type="number" min="0" value={f.bathrooms} onChange={set("bathrooms")} />
            </label>
            <label>
              {t("Size (sq ft)", "আয়তন (বর্গফুট)")}
              <input type="number" min="0" value={f.size_sqft} onChange={set("size_sqft")} />
            </label>
          </div>
          <label>
            {t("Description", "বিবরণ")}
            <textarea rows={3} placeholder={t("Floor, lift, gas, water, parking…", "তলা, লিফট, গ্যাস, পানি, পার্কিং…")} value={f.description} onChange={set("description")} />
          </label>
        </div>

        <div className="card stack">
          <div className="step-title">
            <span>3</span> {t("Rent", "ভাড়া")}
          </div>
          <div className="row gap">
            <label>
              {t("Monthly rent (৳)", "মাসিক ভাড়া (৳)")}
              <input type="number" min="1" value={f.rent_amount} onChange={set("rent_amount")} required />
            </label>
            <label>
              {t("Advance (৳)", "অগ্রিম (৳)")}
              <input type="number" min="0" value={f.advance_amount} onChange={set("advance_amount")} />
            </label>
            <label>
              {t("Available from", "যেদিন থেকে")}
              <input type="date" value={f.available_from} onChange={set("available_from")} required />
            </label>
          </div>
        </div>

        <div className="card stack">
          <div className="step-title">
            <span>4</span> {t("Location & contact", "অবস্থান ও যোগাযোগ")}
          </div>
          <label>
            {t("Area", "এলাকা")}
            <select value={f.area_id} onChange={set("area_id")} required>
              <option value="">{t("Choose area", "এলাকা নির্বাচন")}</option>
              {areas.map((x: any) => (
                <option key={x.id} value={x.id}>
                  {x.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            {t("Address", "ঠিকানা")}
            <input value={f.address} onChange={set("address")} required />
          </label>
          <div className="row between">
            <small className="muted">{t("Tap the map to mark the home.", "ম্যাপে ট্যাপ করে বাসা চিহ্নিত করুন।")}</small>
            <button
              type="button"
              className="btn ghost small"
              onClick={() =>
                currentPosition()
                  .then((p) => (setPin(p), setCenter(p)))
                  .catch((e) => a.setError(e.message))
              }
            >
              📍 {t("I'm at the home", "আমি বাসায় আছি")}
            </button>
          </div>
          <MapView pins={pin ? [pin] : []} center={center} onPick={setPin} />
          <label>
            {t("Contact number (optional; your number if empty)", "যোগাযোগ নম্বর (ঐচ্ছিক; খালি রাখলে আপনার নম্বর)")}
            <input inputMode="tel" placeholder="01XXXXXXXXX" value={f.contact_phone} onChange={set("contact_phone")} />
          </label>
        </div>

        <ErrorBox error={a.error} />
        <button className="btn primary wide big" disabled={a.busy}>
          {initial ? t("Save & send for approval", "সংরক্ষণ ও অনুমোদনে পাঠান") : t("Submit listing", "বিজ্ঞাপন জমা দিন")}
        </button>
      </form>
    </section>
  );
}
