import { FormEvent, useCallback, useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { ApiError, fileUrl, get, patch, post, qs } from "../api";
import { useI18n } from "../i18n";
import { currentPosition, DEFAULT_CENTER, LatLng, MapView, Pin } from "../MapView";
import { Avatar, Gallery, PhotoPicker } from "../photos";
import { Badge, Empty, ErrorBox, Loaded, Pager, priceText, Stars, useAction, useInterval, useLoad, when, money } from "../ui";

const ICONS: Record<string, string> = { "home-repair": "🔧", cleaning: "🧹", paperwork: "📄" };

const ACTIVE = ["requested", "assigned", "on_the_way", "in_progress"];

/** Banner for bookings that are still going on. */
function ActiveBookings() {
  const { t } = useI18n();
  const list = useLoad(() => get(`/bookings${qs({ per_page: 10 })}`));
  useInterval(list.reload, 20000, true);
  const active = (list.data?.data || []).filter((b: any) => ACTIVE.includes(b.status));
  if (!active.length) return null;
  return (
    <div className="stack">
      {active.map((b: any) => (
        <Link key={b.id} to={`/bookings/${b.id}`} className="active-card">
          <div>
            <small>{t("Your booking", "আপনার বুকিং")}</small>
            <b>{b.service.name}</b>
            <div className="steps mini">
              {ACTIVE.map((s, i) => (
                <span key={s} className={ACTIVE.indexOf(b.status) >= i ? "on" : ""} />
              ))}
            </div>
          </div>
          <Badge status={b.status} />
        </Link>
      ))}
    </div>
  );
}

export function CustomerHome() {
  const { t } = useI18n();
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const cats = useLoad(() => get("/categories"));
  const results = useLoad(() => (search ? get(`/services${qs({ q: search, per_page: 50 })}`) : Promise.resolve(null)), [search]);

  return (
    <section>
      <ActiveBookings />
      <div className="hero">
        <h2>{t("What do you need today?", "আজ আপনার কী দরকার?")}</h2>
        <form
          className="search"
          onSubmit={(e) => {
            e.preventDefault();
            setSearch(q.trim());
          }}
        >
          <input placeholder={t("Search: fan, plumber, cleaning…", "খুঁজুন: ফ্যান, প্লাম্বার, পরিষ্কার…")} value={q} onChange={(e) => setQ(e.target.value)} />
          <button className="btn primary">{t("Search", "খুঁজুন")}</button>
        </form>
      </div>

      {search ? (
        <>
          <div className="row between">
            <h3>{t("Results", "ফলাফল")}</h3>
            <button className="btn ghost small" onClick={() => (setSearch(""), setQ(""))}>
              {t("Clear", "মুছুন")}
            </button>
          </div>
          <Loaded state={results}>{(d: any) => <ServiceList items={d.data} />}</Loaded>
        </>
      ) : (
        <>
          <h3>{t("Categories", "বিভাগ")}</h3>
          <Loaded state={cats}>
            {(list: any[]) => (
              <div className="grid">
                {list.map((c) => (
                  <Link key={c.id} to={`/category/${c.id}`} className="tile">
                    <span className="icon">{ICONS[c.slug] || "🛠️"}</span>
                    <b>{c.name}</b>
                    <small className="muted">
                      {c.service_count} {t("services", "টি সেবা")}
                    </small>
                  </Link>
                ))}
                <Link to="/rent" className="tile">
                  <span className="icon">🏠</span>
                  <b>{t("Home rent", "বাসা ভাড়া")}</b>
                  <small className="muted">{t("Find or list a home", "বাসা খুঁজুন বা দিন")}</small>
                </Link>
              </div>
            )}
          </Loaded>
        </>
      )}
    </section>
  );
}

function ServiceList({ items }: { items: any[] }) {
  const { t } = useI18n();
  if (!items.length) return <Empty>{t("No services found.", "কোনো সেবা পাওয়া যায়নি।")}</Empty>;
  return (
    <div className="list">
      {items.map((s) => (
        <Link key={s.id} to={`/service/${s.id}`} className="item with-img">
          {s.image_url ? <img src={fileUrl(s.image_url)} alt="" /> : <span className="img-ph">🛠️</span>}
          <div className="grow">
            <div className="row between">
              <b>{s.name}</b>
              <span className="price">{priceText(s, t)}</span>
            </div>
            {s.description && <div className="muted clamp">{s.description}</div>}
            {s.rating_count > 0 && (
              <small>
                <Stars value={s.avg_rating} /> ({s.rating_count})
              </small>
            )}
          </div>
        </Link>
      ))}
    </div>
  );
}

export function CategoryServices() {
  const { id } = useParams();
  const { t } = useI18n();
  const cats = useLoad(() => get("/categories"));
  const list = useLoad(() => get(`/services${qs({ category_id: id, per_page: 100 })}`), [id]);
  const cat = cats.data?.find((c: any) => c.id === id);
  return (
    <section>
      <Link to="/" className="back">
        ‹ {t("All categories", "সব বিভাগ")}
      </Link>
      <h2>{cat?.name || ""}</h2>
      <Loaded state={list}>{(d: any) => <ServiceList items={d.data} />}</Loaded>
    </section>
  );
}

export function ServiceDetail() {
  const { id } = useParams();
  const { t } = useI18n();
  const svc = useLoad(() => get(`/services/${id}`), [id]);
  const reviews = useLoad(() => get(`/services/${id}/reviews`), [id]);
  return (
    <section className="narrow">
      <Loaded state={svc}>
        {(s: any) => (
          <>
            <Link to={`/category/${s.category_id}`} className="back">
              ‹ {t("Back", "ফিরে যান")}
            </Link>
            <div className="card stack">
              {s.image_url && <img className="hero-img" src={fileUrl(s.image_url)} alt="" />}
              <h2>{s.name}</h2>
              <div className="price big">
                {priceText(s, t)} {s.price_unit && <small className="muted">/ {s.price_unit}</small>}
              </div>
              {s.description && <p>{s.description}</p>}
              {s.included?.length > 0 && (
                <>
                  <b>{t("What's included", "যা অন্তর্ভুক্ত")}</b>
                  <ul className="checks">
                    {s.included.map((x: string) => (
                      <li key={x}>{x}</li>
                    ))}
                  </ul>
                </>
              )}
              {s.price_type === "range" && (
                <p className="muted">{t("The final price depends on the work. The worker tells you before starting.", "চূড়ান্ত দাম কাজের উপর নির্ভর করে। কাজ শুরুর আগে কর্মী জানাবেন।")}</p>
              )}
              <p className="muted">{t("Pay the worker in cash after the job.", "কাজ শেষে কর্মীকে নগদে পরিশোধ করুন।")}</p>
              <Link to={`/book/${s.id}`} className="btn primary wide">
                {t("Book now", "এখনই বুক করুন")}
              </Link>
            </div>
            <h3>{t("Reviews", "রিভিউ")}</h3>
            <Loaded state={reviews}>
              {(d: any) =>
                d.data.length === 0 ? (
                  <Empty>{t("No reviews yet.", "এখনো রিভিউ নেই।")}</Empty>
                ) : (
                  <div className="list">
                    {d.data.map((r: any) => (
                      <div key={r.id} className="item">
                        <Stars value={r.rating} /> <b>{r.customer_name}</b>
                        {r.comment && <div>{r.comment}</div>}
                        <small className="muted">{when(r.created_at)}</small>
                      </div>
                    ))}
                  </div>
                )
              }
            </Loaded>
          </>
        )}
      </Loaded>
    </section>
  );
}

type Prefill = { area_id?: string; address?: string; location?: LatLng };

export function BookService() {
  const { serviceId } = useParams();
  const { t } = useI18n();
  const nav = useNavigate();
  const prefill = (useLocation().state || {}) as Prefill;
  const svc = useLoad(() => get(`/services/${serviceId}`), [serviceId]);
  const areas = useLoad(() => get("/areas"));
  const past = useLoad(() => get(`/bookings${qs({ per_page: 30 })}`));
  const [areaId, setAreaId] = useState(prefill.area_id || "");
  const [pin, setPin] = useState<LatLng | null>(prefill.location || null);
  const [center, setCenter] = useState<LatLng>(prefill.location || DEFAULT_CENTER);
  const [address, setAddress] = useState(prefill.address || "");
  const [later, setLater] = useState(false);
  const [scheduled, setScheduled] = useState("");
  const [note, setNote] = useState("");
  const [photos, setPhotos] = useState<string[]>([]);
  const a = useAction();
  const locate = useAction();

  // Previous addresses, newest first, one per address text.
  const previous: any[] = [];
  for (const b of past.data?.data || []) {
    if (!previous.some((p) => p.address === b.address)) previous.push(b);
  }

  const useMyLocation = () =>
    locate.run(async () => {
      const p = await currentPosition();
      setPin(p);
      setCenter(p);
    });

  useEffect(() => {
    if (!prefill.location) useMyLocation();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const usePrevious = (b: any) => {
    setAreaId(b.area.id);
    setAddress(b.address);
    setPin(b.location);
    setCenter(b.location);
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!pin) return a.setError(t("Tap the map to mark your house.", "ম্যাপে ট্যাপ করে আপনার বাসা চিহ্নিত করুন।"));
    a.run(async () => {
      const b = await post("/bookings", {
        service_id: serviceId,
        area_id: areaId,
        address,
        location: pin,
        scheduled_for: later && scheduled ? new Date(scheduled).toISOString() : null,
        note,
        photo_urls: photos,
      });
      nav(`/bookings/${b.id}`, { replace: true, state: { justBooked: true } });
    });
  };

  return (
    <section className="narrow">
      <Loaded state={svc}>
        {(s: any) => (
          <form className="stack" onSubmit={submit}>
            <div className="card row between">
              <div>
                <small className="muted">{t("Booking", "বুকিং")}</small>
                <h2>{s.name}</h2>
              </div>
              <div className="price">{priceText(s, t)}</div>
            </div>

            <div className="card stack">
              <div className="step-title">
                <span>1</span> {t("Where?", "কোথায়?")}
              </div>
              {previous.length > 0 && (
                <div>
                  <small className="muted">{t("Use a previous address", "আগের ঠিকানা ব্যবহার করুন")}</small>
                  <div className="chips">
                    {previous.slice(0, 4).map((b) => (
                      <button type="button" key={b.id} className={`chip ${address === b.address ? "on" : ""}`} onClick={() => usePrevious(b)}>
                        📍 {b.address}
                      </button>
                    ))}
                  </div>
                </div>
              )}
              <label>
                {t("Area", "এলাকা")}
                <select value={areaId} onChange={(e) => setAreaId(e.target.value)} required>
                  <option value="">{t("Choose your area", "এলাকা নির্বাচন করুন")}</option>
                  {(areas.data || []).map((x: any) => (
                    <option key={x.id} value={x.id}>
                      {x.name}
                    </option>
                  ))}
                </select>
              </label>
              <div>
                <div className="row between">
                  <b>{t("Your location on the map", "ম্যাপে আপনার অবস্থান")}</b>
                  <button type="button" className="btn ghost small" onClick={useMyLocation} disabled={locate.busy}>
                    📍 {t("Use my location", "আমার অবস্থান")}
                  </button>
                </div>
                <small className="muted">{t("Tap the map to move the pin to your house.", "পিনটি আপনার বাসায় সরাতে ম্যাপে ট্যাপ করুন।")}</small>
                <MapView pins={pin ? [pin] : []} center={center} onPick={setPin} />
                <ErrorBox error={locate.error} />
              </div>
              <label>
                {t("Address (house, road, landmark)", "ঠিকানা (বাসা, রোড, পরিচিত স্থান)")}
                <textarea value={address} onChange={(e) => setAddress(e.target.value)} required rows={2} />
              </label>
            </div>

            <div className="card stack">
              <div className="step-title">
                <span>2</span> {t("When?", "কখন?")}
              </div>
              <div className="seg">
                <button type="button" className={!later ? "on" : ""} onClick={() => setLater(false)}>
                  ⚡ {t("As soon as possible", "যত দ্রুত সম্ভব")}
                </button>
                <button type="button" className={later ? "on" : ""} onClick={() => setLater(true)}>
                  🗓️ {t("Pick a time", "সময় বাছুন")}
                </button>
              </div>
              {later && <input type="datetime-local" value={scheduled} onChange={(e) => setScheduled(e.target.value)} required />}
            </div>

            <div className="card stack">
              <div className="step-title">
                <span>3</span> {t("Tell us more (optional)", "আরও জানান (ঐচ্ছিক)")}
              </div>
              <textarea placeholder={t("e.g. Kitchen tap is leaking", "যেমন: রান্নাঘরের কল দিয়ে পানি পড়ছে")} value={note} onChange={(e) => setNote(e.target.value)} rows={2} />
              <small className="muted">{t("Photos help the worker bring the right tools.", "ছবি দিলে কর্মী সঠিক যন্ত্রপাতি আনতে পারেন।")}</small>
              <PhotoPicker value={photos} onChange={setPhotos} max={3} />
            </div>

            <div className="notice">💵 {t("You pay the worker in cash after the job.", "কাজ শেষে কর্মীকে নগদে পরিশোধ করবেন।")}</div>
            <ErrorBox error={a.error} />
            <button className="btn primary wide big" disabled={a.busy}>
              {t("Confirm booking", "বুকিং নিশ্চিত করুন")}
            </button>
          </form>
        )}
      </Loaded>
    </section>
  );
}

export function MyBookings() {
  const { t } = useI18n();
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/bookings${qs({ page })}`), [page]);
  return (
    <section>
      <h2>{t("My bookings", "আমার বুকিং")}</h2>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>
              {t("No bookings yet.", "এখনো কোনো বুকিং নেই।")} <Link to="/">{t("Find a service", "সেবা খুঁজুন")}</Link>
            </Empty>
          ) : (
            <>
              <div className="list">
                {d.data.map((b: any) => (
                  <Link key={b.id} to={`/bookings/${b.id}`} className="item">
                    <div className="row between">
                      <b>{b.service.name}</b>
                      <Badge status={b.status} />
                    </div>
                    <small className="muted">
                      {b.code} · {when(b.created_at)}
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

export function Timeline({ history }: { history: any[] }) {
  return (
    <ol className="timeline">
      {history.map((h, i) => (
        <li key={i}>
          <Badge status={h.to} /> <small className="muted">{when(h.at)}</small>
          {h.note && <div className="muted">{h.note}</div>}
        </li>
      ))}
    </ol>
  );
}

/** 4-step progress bar for a booking. */
export function Steps({ status }: { status: string }) {
  const { t } = useI18n();
  const labels = [t("Requested", "অনুরোধ"), t("Assigned", "নিয়োগ"), t("On the way", "পথে"), t("Working", "কাজ চলছে"), t("Done", "সম্পন্ন")];
  const order = ["requested", "assigned", "on_the_way", "in_progress", "completed"];
  const at = order.indexOf(status);
  if (status === "cancelled") return null;
  return (
    <ol className="steps">
      {labels.map((l, i) => (
        <li key={l} className={i < at ? "done" : i === at ? "now" : ""}>
          <span />
          <small>{l}</small>
        </li>
      ))}
    </ol>
  );
}

export function CustomerBooking() {
  const { id } = useParams();
  const { t } = useI18n();
  const nav = useNavigate();
  const justBooked = !!(useLocation().state as any)?.justBooked;
  const b = useLoad(() => get(`/bookings/${id}`), [id]);
  const [workerLoc, setWorkerLoc] = useState<any>(null);
  const status = b.data?.status;
  const active = ACTIVE.includes(status);
  const tracking = status === "on_the_way" || status === "in_progress";

  const track = useCallback(() => {
    get(`/bookings/${id}/tracking`).then((r) => setWorkerLoc(r.worker_location)).catch(() => {});
  }, [id]);
  useEffect(() => {
    if (tracking) track();
  }, [tracking, track]);
  useInterval(track, 10000, tracking);
  useInterval(b.reload, 15000, active);

  return (
    <section className="narrow">
      <Link to="/bookings" className="back">
        ‹ {t("My bookings", "আমার বুকিং")}
      </Link>
      <Loaded state={b}>
        {(x: any) => {
          const pins: Pin[] = [{ ...x.location, color: "#2563eb", label: t("You", "আপনি") }];
          if (workerLoc) pins.push({ lat: workerLoc.lat, lng: workerLoc.lng, color: "#16a34a", label: x.worker?.name || t("Worker", "কর্মী") });
          const bookAgain = () => nav(`/book/${x.service.id}`, { state: { area_id: x.area.id, address: x.address, location: x.location } });
          return (
            <>
              {justBooked && x.status === "requested" && (
                <div className="ok card">✅ {t("Booking received! We'll assign a worker soon.", "বুকিং পেয়েছি! শীঘ্রই কর্মী নিয়োগ দেওয়া হবে।")}</div>
              )}
              <div className="card stack">
                <div className="row between">
                  <h2>{x.service.name}</h2>
                  <Badge status={x.status} />
                </div>
                <Steps status={x.status} />
                <div className="muted">
                  {x.code} · {x.area.name}
                </div>
                <div>📍 {x.address}</div>
                <div>
                  {t("Price", "দাম")}: <b>{x.final_amount ? money(x.final_amount) : priceText(x.price, t)}</b>
                  {x.final_amount && <span className="muted"> · {t("paid in cash", "নগদে পরিশোধিত")}</span>}
                </div>
                {x.scheduled_for && (
                  <div>
                    🗓️ {t("Scheduled", "নির্ধারিত সময়")}: {when(x.scheduled_for)}
                  </div>
                )}
                {x.note && <div className="notice">📝 {x.note}</div>}
                <Gallery urls={x.photos || []} />
              </div>

              {x.status === "requested" && <div className="notice">⏳ {t("We are finding a worker for you. You will be notified.", "আপনার জন্য কর্মী খোঁজা হচ্ছে। আপনাকে জানানো হবে।")}</div>}

              {x.worker && (
                <div className="card row between">
                  <div className="row gap">
                    <Avatar url={x.worker.photo_url} name={x.worker.name} />
                    <div>
                      <small className="muted">{t("Your worker", "আপনার কর্মী")}</small>
                      <div>
                        <b>{x.worker.name}</b> {Number(x.worker.avg_rating) > 0 && <Stars value={x.worker.avg_rating} />}
                      </div>
                    </div>
                  </div>
                  {x.worker.phone && (
                    <a className="btn primary" href={`tel:${x.worker.phone}`}>
                      📞 {t("Call", "কল")}
                    </a>
                  )}
                </div>
              )}

              {tracking && (
                <div className="card">
                  <b>{t("Live location", "লাইভ অবস্থান")}</b>{" "}
                  <small className="muted">
                    {workerLoc ? `${t("updated", "আপডেট")} ${when(workerLoc.updated_at)}` : t("Waiting for the worker's location…", "কর্মীর অবস্থানের অপেক্ষা…")}
                  </small>
                  <MapView pins={pins} height={300} />
                </div>
              )}

              {(x.status === "requested" || x.status === "assigned") && <CancelBox id={x.id} onDone={b.reload} />}
              {x.status === "completed" && <ReviewBox id={x.id} />}
              {(x.status === "completed" || x.status === "cancelled") && (
                <button className="btn primary ghost wide" onClick={bookAgain}>
                  🔁 {t("Book again", "আবার বুক করুন")}
                </button>
              )}

              <details className="card">
                <summary>
                  <b>{t("History", "ইতিহাস")}</b>
                </summary>
                <Timeline history={x.history || []} />
              </details>

              {x.status !== "requested" && <ComplaintBox id={x.id} />}
            </>
          );
        }}
      </Loaded>
    </section>
  );
}

function CancelBox({ id, onDone }: { id: string; onDone: () => void }) {
  const { t } = useI18n();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  const a = useAction();
  if (!open)
    return (
      <button className="btn danger ghost wide" onClick={() => setOpen(true)}>
        {t("Cancel booking", "বুকিং বাতিল করুন")}
      </button>
    );
  return (
    <form
      className="card stack"
      onSubmit={(e) => {
        e.preventDefault();
        a.run(async () => {
          await post(`/bookings/${id}/cancel`, { reason });
          onDone();
        });
      }}
    >
      <label>
        {t("Why are you cancelling?", "কেন বাতিল করছেন?")}
        <input value={reason} onChange={(e) => setReason(e.target.value)} required />
      </label>
      <ErrorBox error={a.error} />
      <div className="row gap">
        <button className="btn danger" disabled={a.busy}>
          {t("Cancel booking", "বুকিং বাতিল করুন")}
        </button>
        <button type="button" className="btn ghost" onClick={() => setOpen(false)}>
          {t("Keep it", "রেখে দিন")}
        </button>
      </div>
    </form>
  );
}

function ReviewBox({ id }: { id: string }) {
  const { t } = useI18n();
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState("");
  const [done, setDone] = useState<null | "new" | "exists">(null);
  const a = useAction();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => {
      try {
        await post(`/bookings/${id}/review`, { rating, comment });
        setDone("new");
      } catch (err) {
        if (err instanceof ApiError && err.code === "REVIEW_EXISTS") {
          await patch(`/bookings/${id}/review`, { rating, comment });
          setDone("exists");
        } else throw err;
      }
    });
  };

  if (done) return <div className="ok card">{t("Thank you for your rating!", "রেটিং দেওয়ার জন্য ধন্যবাদ!")}</div>;
  return (
    <form className="card stack" onSubmit={submit}>
      <b>{t("Rate your worker", "কর্মীকে রেটিং দিন")}</b>
      <div className="rate">
        {[1, 2, 3, 4, 5].map((n) => (
          <button type="button" key={n} className={n <= rating ? "on" : ""} onClick={() => setRating(n)}>
            ★
          </button>
        ))}
      </div>
      <textarea placeholder={t("Comment (optional)", "মন্তব্য (ঐচ্ছিক)")} value={comment} onChange={(e) => setComment(e.target.value)} rows={2} />
      <ErrorBox error={a.error} />
      <button className="btn primary" disabled={a.busy}>
        {t("Submit rating", "রেটিং দিন")}
      </button>
    </form>
  );
}

function ComplaintBox({ id }: { id: string }) {
  const { t } = useI18n();
  const [open, setOpen] = useState(false);
  const [type, setType] = useState("late");
  const [description, setDescription] = useState("");
  const [photos, setPhotos] = useState<string[]>([]);
  const [sent, setSent] = useState(false);
  const a = useAction();
  if (sent) return <div className="ok card">{t("Complaint sent. The admin will contact you.", "অভিযোগ পাঠানো হয়েছে। অ্যাডমিন যোগাযোগ করবেন।")}</div>;
  if (!open)
    return (
      <button className="btn ghost wide" onClick={() => setOpen(true)}>
        ⚠️ {t("Report a problem", "সমস্যা জানান")}
      </button>
    );
  return (
    <form
      className="card stack"
      onSubmit={(e) => {
        e.preventDefault();
        a.run(async () => {
          await post(`/bookings/${id}/complaints`, { type, description, photo_urls: photos });
          setSent(true);
        });
      }}
    >
      <label>
        {t("Problem", "সমস্যা")}
        <select value={type} onChange={(e) => setType(e.target.value)}>
          <option value="late">{t("Worker was late", "কর্মী দেরি করেছেন")}</option>
          <option value="poor_work">{t("Poor work", "কাজ ভালো হয়নি")}</option>
          <option value="overcharge">{t("Overcharged", "বেশি টাকা নিয়েছেন")}</option>
          <option value="behaviour">{t("Bad behaviour", "খারাপ ব্যবহার")}</option>
          <option value="other">{t("Other", "অন্যান্য")}</option>
        </select>
      </label>
      <label>
        {t("What happened?", "কী হয়েছে?")}
        <textarea value={description} onChange={(e) => setDescription(e.target.value)} required rows={3} />
      </label>
      <PhotoPicker value={photos} onChange={setPhotos} max={3} />
      <ErrorBox error={a.error} />
      <button className="btn primary" disabled={a.busy}>
        {t("Send", "পাঠান")}
      </button>
    </form>
  );
}