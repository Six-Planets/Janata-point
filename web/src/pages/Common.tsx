import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { get, patch, post, qs } from "../api";
import { useAuth } from "../auth";
import { Lang, useI18n } from "../i18n";
import { SinglePhoto } from "../photos";
import { Empty, ErrorBox, Loaded, Pager, useAction, useLoad, when } from "../ui";

export function Notifications() {
  const { t } = useI18n();
  const { me } = useAuth();
  const nav = useNavigate();
  const [page, setPage] = useState(1);
  const list = useLoad(() => get(`/notifications${qs({ page })}`), [page]);

  const open = async (n: any) => {
    if (!n.read_at) await post(`/notifications/${n.id}/read`).catch(() => {});
    window.dispatchEvent(new Event("jsp:unread"));
    const id = n.data?.booking_id;
    const role = me!.role;
    if (n.data?.conversation_id && role === "admin") nav(`/inbox/${n.data.conversation_id}`);
    else if (id) nav(role === "worker" ? `/jobs/${id}` : `/bookings/${id}`);
    else if (n.data?.listing_id) nav(role === "admin" ? "/rentals" : `/rent/${n.data.listing_id}`);
    else if (n.data?.complaint_id && role === "admin") nav("/complaints");
    else if (n.data?.settlement_id && role === "worker") nav("/earnings");
    else list.reload();
  };

  return (
    <section>
      <div className="row between">
        <h2>{t("Notifications", "বার্তা")}</h2>
        <button
          className="btn ghost small"
          onClick={() =>
            post("/notifications/read-all").then(() => {
              list.reload();
              window.dispatchEvent(new Event("jsp:unread"));
            })
          }
        >
          {t("Mark all read", "সব পড়া হয়েছে")}
        </button>
      </div>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("No notifications yet.", "এখনো কোনো বার্তা নেই।")}</Empty>
          ) : (
            <>
              <div className="list">
                {d.data.map((n: any) => (
                  <button key={n.id} className={`item ${n.read_at ? "" : "unread"}`} onClick={() => open(n)}>
                    <b>{n.title}</b>
                    <div>{n.body}</div>
                    <small className="muted">{when(n.created_at)}</small>
                  </button>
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

export function Profile() {
  const { t, setLang } = useI18n();
  const { me, reloadMe, signOut } = useAuth();
  const [name, setName] = useState(me!.name || "");
  const [photo, setPhoto] = useState<string | null>(me!.photo_url);
  const [language, setLanguage] = useState<Lang>(me!.language);
  const [saved, setSaved] = useState(false);
  const a = useAction();

  const save = (e: FormEvent) => {
    e.preventDefault();
    setSaved(false);
    a.run(async () => {
      await patch("/me", { name, language, photo_url: photo ?? "" });
      setLang(language);
      await reloadMe();
      setSaved(true);
    });
  };

  return (
    <section className="narrow">
      <h2>{t("Profile", "প্রোফাইল")}</h2>
      <form className="card stack" onSubmit={save}>
        <SinglePhoto value={photo} onChange={setPhoto} round label={t("Your photo", "আপনার ছবি")} />
        <div className="muted">{me!.phone}</div>
        <label>
          {t("Name", "নাম")}
          <input value={name} onChange={(e) => setName(e.target.value)} required />
        </label>
        <label>
          {t("Language (also for SMS and alerts)", "ভাষা (SMS ও বার্তার জন্যও)")}
          <select value={language} onChange={(e) => setLanguage(e.target.value as Lang)}>
            <option value="bn">বাংলা</option>
            <option value="en">English</option>
          </select>
        </label>
        <ErrorBox error={a.error} />
        {saved && <div className="ok">{t("Saved", "সংরক্ষিত")}</div>}
        <button className="btn primary" disabled={a.busy}>
          {t("Save", "সংরক্ষণ")}
        </button>
      </form>
      <button className="btn danger wide" onClick={signOut}>
        {t("Log out", "লগ আউট")}
      </button>
    </section>
  );
}
