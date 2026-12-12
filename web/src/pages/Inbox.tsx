// Chat module: customer chat with the AI agent, the team's unified inbox, and the agent's control room.
import { FormEvent, useCallback, useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { del, downloadFile, fileUrl, get, patch, post, qs } from "../api";
import { useI18n } from "../i18n";
import { Gallery, PhotoPicker } from "../photos";
import { Empty, ErrorBox, Loaded, money, useAction, useInterval, useLoad, when } from "../ui";

// ---------------- Shared: one conversation ----------------

type Msg = {
  id: string;
  direction: "in" | "out" | "internal";
  author: "customer" | "ai" | "staff" | "system";
  author_name?: string | null;
  channel: string;
  kind: string;
  body: string;
  attachments: { type: string; url: string }[];
  meta: any;
  error?: string | null;
  created_at: string;
};

const CHANNEL: Record<string, string> = { app: "📱", messenger: "💬", fb_comment: "🗨️", internal: "" };

function Bubble({ m, view, onAction }: { m: Msg; view: "customer" | "team"; onAction?: (payload: string) => void }) {
  const { t } = useI18n();
  if (m.direction === "internal") {
    return (
      <div className={`chat-event ${m.kind === "note" ? "note" : ""}`}>
        {m.kind === "note" ? "📝 " : "• "}
        {m.body}
        {m.author_name && <span className="muted"> — {m.author_name}</span>} <small className="muted">{when(m.created_at)}</small>
      </div>
    );
  }
  const mine = view === "customer" ? m.direction === "in" : m.direction === "out";
  const who =
    m.author === "ai" ? t("AI agent", "এআই এজেন্ট") : m.author === "staff" ? m.author_name || t("Team", "টিম") : m.author === "system" ? t("System", "সিস্টেম") : "";
  return (
    <div className={`bubble-row ${mine ? "mine" : ""}`}>
      <div className={`bubble ${m.author} ${m.kind}`}>
        {view === "team" && m.direction === "out" && (
          <small className="who">
            {m.author === "ai" ? "🤖" : m.author === "staff" ? "🧑‍💼" : "⚙️"} {who} {m.kind === "comment_reply" && `· ${t("public comment reply", "পাবলিক কমেন্টে উত্তর")}`}
          </small>
        )}
        {m.attachments?.length > 0 && <Gallery urls={m.attachments.map((a) => a.url)} />}
        {m.body && <div className="pre">{m.body}</div>}
        {m.kind === "cards" && (
          <div className="cards-row">
            {(m.meta.cards || []).map((c: any) => (
              <div key={c.service_id} className="svc-card">
                {c.app_image ? <img src={fileUrl(c.app_image)} alt="" /> : <div className="img-ph">🛠️</div>}
                <b>{c.title}</b>
                <small>{c.subtitle}</small>
                {view === "customer" && onAction ? (
                  <button className="btn primary small" onClick={() => onAction(`WANT:${c.service_id}`)}>
                    {t("I want this", "এটি নিতে চাই")}
                  </button>
                ) : (
                  <span className="muted small">[{t("I want this", "এটি নিতে চাই")}]</span>
                )}
              </div>
            ))}
          </div>
        )}
        {m.kind === "choices" && (
          <div className="chips">
            {(m.meta.options || []).map((o: string) =>
              view === "customer" && onAction ? (
                <button key={o} className="chip" onClick={() => onAction(`CHOICE:${o}`)}>
                  {o}
                </button>
              ) : (
                <span key={o} className="chip">
                  {o}
                </span>
              )
            )}
          </div>
        )}
        <small className="meta">
          {view === "team" && CHANNEL[m.channel]} {when(m.created_at)}
          {m.error && <span className="err"> · ⚠️ {t("not delivered", "পৌঁছায়নি")}: {m.error}</span>}
        </small>
      </div>
    </div>
  );
}

function useAutoScroll(dep: unknown) {
  const end = useRef<HTMLDivElement>(null);
  // Braces matter: newer browsers return a Promise from scrollIntoView, and React treats an
  // effect's return value as its clean-up function.
  useEffect(() => {
    end.current?.scrollIntoView({ block: "end" });
  }, [dep]);
  return end;
}

function Composer({ placeholder, onSend, allowPhotos, busy }: { placeholder: string; onSend: (text: string, photos: string[]) => Promise<unknown>; allowPhotos?: boolean; busy?: boolean }) {
  const { t } = useI18n();
  const [text, setText] = useState("");
  const [photos, setPhotos] = useState<string[]>([]);
  const [showPhotos, setShowPhotos] = useState(false);
  const a = useAction();
  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!text.trim() && !photos.length) return;
    a.run(async () => {
      await onSend(text, photos);
      setText("");
      setPhotos([]);
      setShowPhotos(false);
    });
  };
  return (
    <form className="composer" onSubmit={submit}>
      {showPhotos && <PhotoPicker value={photos} onChange={setPhotos} max={3} />}
      <ErrorBox error={a.error} />
      <div className="row gap nowrap">
        {allowPhotos && (
          <button type="button" className="btn ghost" title={t("Add photo", "ছবি")} onClick={() => setShowPhotos(!showPhotos)}>
            📷
          </button>
        )}
        <textarea
          rows={1}
          value={text}
          placeholder={placeholder}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey) {
              e.preventDefault();
              submit(e as any);
            }
          }}
        />
        <button className="btn primary" disabled={a.busy || busy}>
          {t("Send", "পাঠান")}
        </button>
      </div>
    </form>
  );
}

// ---------------- Customer: chat with us ----------------

export function CustomerChat() {
  const { t } = useI18n();
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [typing, setTyping] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const last = useRef<string | null>(null);

  const load = useCallback(async () => {
    try {
      const d = await get(`/me/inbox${qs({ since: last.current })}`);
      setTyping(d.typing);
      if (d.messages.length) {
        last.current = d.messages[d.messages.length - 1].created_at;
        setMsgs((old) => {
          const seen = new Set(old.map((m) => m.id));
          return [...old, ...d.messages.filter((m: Msg) => !seen.has(m.id))];
        });
      }
      setError(null);
    } catch (e: any) {
      setError(e.message);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  useInterval(load, 3000, true);
  const end = useAutoScroll(msgs.length + (typing ? 1 : 0));

  const send = async (text: string, photos: string[], payload?: string) => {
    await post("/me/inbox/messages", { text, photo_urls: photos, payload });
    setTyping(true);
    await load();
  };

  return (
    <section className="chat-page">
      <div className="chat-head">
        <b>💬 {t("Chat with Janata Service Point", "জনতা সার্ভিস পয়েন্টের সাথে চ্যাট")}</b>
        <small className="muted">{t("Ask anything, book a service, check your order. Our AI answers instantly; the team can join anytime.", "যেকোনো প্রশ্ন করুন, সেবা বুক করুন, অর্ডারের খবর নিন। এআই সাথে সাথে উত্তর দেয়; দরকারে টিম যোগ দেয়।")}</small>
      </div>
      <ErrorBox error={error} />
      <div className="chat-scroll">
        {msgs.length === 0 && (
          <div className="chat-hello">
            <p>{t("Say hello 👋 or try:", "হ্যালো বলুন 👋 অথবা চেষ্টা করুন:")}</p>
            <div className="chips">
              {[t("I need a fan repaired", "আমার ফ্যান ঠিক করতে হবে"), t("Where is my worker?", "আমার মিস্ত্রি কোথায়?"), t("Flat for rent under 15000", "১৫০০০ এর মধ্যে বাসা ভাড়া")].map((s) => (
                <button key={s} className="chip" onClick={() => send(s, [])}>
                  {s}
                </button>
              ))}
            </div>
          </div>
        )}
        {msgs.map((m) => (
          <Bubble key={m.id} m={m} view="customer" onAction={(p) => send("", [], p)} />
        ))}
        {typing && (
          <div className="bubble-row">
            <div className="bubble ai typing">
              <span />
              <span />
              <span />
            </div>
          </div>
        )}
        <div ref={end} />
      </div>
      <Composer placeholder={t("Write a message…", "মেসেজ লিখুন…")} allowPhotos onSend={(tx, ph) => send(tx, ph)} />
    </section>
  );
}

// ---------------- Team: unified inbox ----------------

const FILTERS: [string, string, string][] = [
  ["", "All open", "সব খোলা"],
  ["needs_human", "Needs you", "আপনাকে দরকার"],
  ["mine", "Mine", "আমার"],
  ["ai", "AI handling", "এআই দেখছে"],
  ["human", "Team handling", "টিম দেখছে"],
];

export function AdminInbox() {
  const { id } = useParams();
  const { t } = useI18n();
  const nav = useNavigate();
  const [filter, setFilter] = useState("");
  const [status, setStatus] = useState("open");
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const list = useLoad(() => get(`/admin/inbox${qs({ status, filter, q: search, per_page: 50 })}`), [status, filter, search]);
  const counts = useLoad(() => get("/admin/inbox/counts"));
  useInterval(() => (list.reload(), counts.reload()), 8000, true);

  return (
    <section className={`inbox ${id ? "has-open" : ""}`}>
      <div className="inbox-list">
        <div className="row between">
          <h2>{t("Inbox", "ইনবক্স")}</h2>
          <Link to="/agent" className="btn ghost small">
            🤖 {t("Agent", "এজেন্ট")}
          </Link>
        </div>
        <form
          className="row gap nowrap"
          onSubmit={(e) => {
            e.preventDefault();
            setSearch(q);
          }}
        >
          <input placeholder={t("Name, phone, booking code or any word…", "নাম, ফোন, বুকিং কোড বা যেকোনো শব্দ…")} value={q} onChange={(e) => setQ(e.target.value)} />
          <button className="btn ghost">🔍</button>
        </form>
        <div className="seg small">
          {FILTERS.map(([k, en, bn]) => (
            <button key={k} className={filter === k ? "on" : ""} onClick={() => setFilter(k)}>
              {t(en, bn)}
              {k === "needs_human" && counts.data?.needs_human ? <span className="dot inline">{counts.data.needs_human}</span> : null}
              {k === "mine" && counts.data?.mine ? <span className="count">{counts.data.mine}</span> : null}
            </button>
          ))}
        </div>
        <div className="row gap small">
          {["open", "snoozed", "done"].map((s) => (
            <label key={s} className="radio">
              <input type="radio" checked={status === s} onChange={() => setStatus(s)} />
              {s === "open" ? t("Open", "খোলা") : s === "snoozed" ? t("Snoozed", "পরে দেখব") : t("Done", "শেষ")}
            </label>
          ))}
        </div>
        <Loaded state={list}>
          {(d: any) =>
            d.data.length === 0 ? (
              <Empty>{status === "open" ? t("Inbox zero 🎉 Nobody is waiting.", "ইনবক্স খালি 🎉 কেউ অপেক্ষায় নেই।") : t("Nothing here.", "কিছু নেই।")}</Empty>
            ) : (
              <div className="conv-list">
                {d.data.map((c: any) => (
                  <button key={c.id} className={`conv ${c.id === id ? "on" : ""} ${c.needs_human ? "attention" : ""}`} onClick={() => nav(`/inbox/${c.id}`)}>
                    <div className="row between nowrap">
                      <b className="clamp1">
                        {CHANNEL[c.last_channel]} {c.contact_name || t("Unknown", "অজানা")}
                      </b>
                      <small className="muted">{when(c.last_message_at)}</small>
                    </div>
                    <div className="row between nowrap">
                      <span className="muted clamp1">{c.last_preview}</span>
                      {c.unread > 0 && <span className="dot inline">{c.unread}</span>}
                    </div>
                    <div className="row gap small">
                      <span className={`tag ${c.handler}`}>{c.handler === "ai" ? "🤖 AI" : "🧑‍💼 " + t("Team", "টিম")}</span>
                      {!c.ai_enabled && <span className="tag off">{t("AI off", "এআই বন্ধ")}</span>}
                      {c.needs_human && <span className="tag warn">⚠️ {c.handoff_reason?.slice(0, 40)}</span>}
                      {c.open_tickets > 0 && <span className="tag">🎫 {c.open_tickets}</span>}
                      {c.assigned_name && <span className="tag">👤 {c.assigned_name}</span>}
                    </div>
                  </button>
                ))}
              </div>
            )
          }
        </Loaded>
      </div>
      <div className="inbox-chat">{id ? <TeamConversation key={id} id={id} onChanged={list.reload} /> : <Empty>{t("Pick a chat on the left.", "বাঁ দিক থেকে একটি চ্যাট বেছে নিন।")}</Empty>}</div>
    </section>
  );
}

function TeamConversation({ id, onChanged }: { id: string; onChanged: () => void }) {
  const { t } = useI18n();
  const nav = useNavigate();
  const d = useLoad(() => get(`/admin/inbox/${id}`), [id]);
  useInterval(d.reload, 4000, true);
  const end = useAutoScroll(d.data?.messages?.length);
  const a = useAction();
  const [assist, setAssist] = useState<string | null>(null);
  const [ask, setAsk] = useState("");
  const [noteOpen, setNoteOpen] = useState(false);
  const [note, setNote] = useState("");
  const admins = useLoad(() => get(`/admin/users${qs({ role: "admin", per_page: 100 })}`));

  const act = (fn: () => Promise<unknown>) => a.run(async () => (await fn(), await d.reload(), onChanged()));
  const runAssist = (mode: string, question?: string) =>
    a.run(async () => {
      setAssist("…");
      const r = await post(`/admin/inbox/${id}/assist`, { mode, question });
      setAssist(r.text);
    });

  if (!d.data) return <Loaded state={d}>{() => null}</Loaded>;
  const { conversation: c, contact: k, messages, bookings, tickets, stats, typing } = d.data;
  const snooze = (hours: number) => act(() => patch(`/admin/inbox/${id}`, { status: "snoozed", snoozed_until: new Date(Date.now() + hours * 3600e3).toISOString() }));

  return (
    <div className="team-conv">
      <div className="conv-main">
        <div className="conv-head">
          <button className="link back-mobile" onClick={() => nav("/inbox")}>
            ‹
          </button>
          <div className="grow">
            <b>{k.name || t("Unknown", "অজানা")}</b>{" "}
            <small className="muted">
              {k.phone || ""} {CHANNEL[c.last_channel]} {c.last_channel}
            </small>
          </div>
          {c.handler === "ai" ? (
            <button className="btn primary small" onClick={() => act(() => post(`/admin/inbox/${id}/handler`, { handler: "human", minutes: null }))}>
              🧑‍💼 {t("Take over", "নিজে উত্তর দিন")}
            </button>
          ) : (
            <button className="btn ghost small" onClick={() => act(() => post(`/admin/inbox/${id}/handler`, { handler: "ai" }))}>
              🤖 {t("Give back to AI", "এআই-কে দিন")}
            </button>
          )}
          {c.status !== "done" ? (
            <button className="btn ghost small" onClick={() => act(() => patch(`/admin/inbox/${id}`, { status: "done" }))}>
              ✅ {t("Done", "শেষ")}
            </button>
          ) : (
            <button className="btn ghost small" onClick={() => act(() => patch(`/admin/inbox/${id}`, { status: "open" }))}>
              ↩ {t("Reopen", "আবার খুলুন")}
            </button>
          )}
        </div>
        <div className="status-strip">
          {c.handler === "ai" ? (
            <span>🤖 {t("AI is answering this chat.", "এআই এই চ্যাটের উত্তর দিচ্ছে।")}</span>
          ) : (
            <span>
              🧑‍💼 {t("The team is handling this chat; the AI stays quiet", "টিম এই চ্যাট দেখছে; এআই চুপ থাকবে")}
              {c.human_until ? ` ${t("until", "পর্যন্ত")} ${when(c.human_until)}` : ""}.
            </span>
          )}
          {c.needs_human && (
            <span className="warn-text">
              {" "}
              ⚠️ {c.handoff_reason}{" "}
              <button className="link" onClick={() => act(() => patch(`/admin/inbox/${id}`, { needs_human: false }))}>
                {t("clear", "মুছুন")}
              </button>
            </span>
          )}
          <small className="muted"> {t("Tip: type a single dot (.) to pause or resume the AI.", "টিপ: এআই থামাতে/চালু করতে শুধু একটি ডট (.) লিখুন।")}</small>
        </div>
        <ErrorBox error={a.error} />
        <div className="chat-scroll">
          {messages.map((m: Msg) => (
            <Bubble key={m.id} m={m} view="team" />
          ))}
          {typing && (
            <div className="bubble-row mine">
              <div className="bubble ai typing">
                <span />
                <span />
                <span />
              </div>
            </div>
          )}
          <div ref={end} />
        </div>
        {assist && (
          <div className="assist-box">
            <div className="row between">
              <b>✨ {t("AI helper", "এআই সহকারী")}</b>
              <button className="link" onClick={() => setAssist(null)}>
                ✕
              </button>
            </div>
            <div className="pre">{assist}</div>
          </div>
        )}
        <div className="row gap small assist-row">
          <button className="btn ghost small" disabled={a.busy} onClick={() => runAssist("summary")}>
            ✨ {t("Summary", "সারাংশ")}
          </button>
          <button className="btn ghost small" disabled={a.busy} onClick={() => runAssist("suggest")}>
            ✍️ {t("Suggest a reply", "উত্তর লিখে দিন")}
          </button>
          <form
            className="row gap nowrap grow"
            onSubmit={(e) => {
              e.preventDefault();
              if (ask.trim()) runAssist("ask", ask);
            }}
          >
            <input placeholder={t("Ask the AI about this chat…", "এই চ্যাট নিয়ে এআই-কে প্রশ্ন…")} value={ask} onChange={(e) => setAsk(e.target.value)} />
          </form>
          <button className="btn ghost small" onClick={() => setNoteOpen(!noteOpen)}>
            📝 {t("Note", "নোট")}
          </button>
        </div>
        {noteOpen && (
          <form
            className="row gap nowrap"
            onSubmit={(e) => {
              e.preventDefault();
              act(async () => {
                await post(`/admin/inbox/${id}/notes`, { text: note });
                setNote("");
                setNoteOpen(false);
              });
            }}
          >
            <input placeholder={t("Internal note (customer never sees it)", "ভেতরের নোট (গ্রাহক দেখবেন না)")} value={note} onChange={(e) => setNote(e.target.value)} />
            <button className="btn ghost small">{t("Save", "সংরক্ষণ")}</button>
          </form>
        )}
        {assist && !assist.startsWith("•") && assist !== "…" && (
          <button className="btn ghost small" onClick={() => act(() => post(`/admin/inbox/${id}/messages`, { text: assist }).then(() => setAssist(null)))}>
            📤 {t("Send the suggested reply", "প্রস্তাবিত উত্তর পাঠান")}
          </button>
        )}
        <Composer
          placeholder={c.handler === "ai" ? t("Reply as the team (pauses the AI)…", "টিম হিসেবে উত্তর দিন (এআই থামবে)…") : t("Reply…", "উত্তর লিখুন…")}
          onSend={async (text) => {
            await post(`/admin/inbox/${id}/messages`, { text });
            await d.reload();
            onChanged();
          }}
        />
      </div>

      <aside className="conv-side">
        <ContactCard k={k} onSaved={d.reload} />
        <div className="card stack">
          <b>{t("Chat", "চ্যাট")}</b>
          <label>
            {t("Assigned to", "দায়িত্বে")}
            <select
              value={c.assigned_to || ""}
              onChange={(e) => act(() => patch(`/admin/inbox/${id}`, e.target.value ? { assigned_to: e.target.value } : { unassign: true }))}
            >
              <option value="">{t("Nobody", "কেউ না")}</option>
              {(admins.data?.data || []).map((u: any) => (
                <option key={u.id} value={u.id}>
                  {u.name || u.phone}
                </option>
              ))}
            </select>
          </label>
          <div>
            <small className="muted">{t("Remind me later (snooze)", "পরে মনে করিয়ে দিন")}</small>
            <div className="row gap">
              <button className="btn ghost small" onClick={() => snooze(1)}>
                1h
              </button>
              <button className="btn ghost small" onClick={() => snooze(4)}>
                4h
              </button>
              <button className="btn ghost small" onClick={() => snooze(24)}>
                {t("Tomorrow", "কাল")}
              </button>
            </div>
            {c.status === "snoozed" && <small className="muted">⏰ {when(c.snoozed_until)}</small>}
          </div>
        </div>
        <div className="card stack">
          <b>
            {t("Orders", "অর্ডার")} <small className="muted">({stats.bookings} · ✅ {stats.completed} · ✖ {stats.cancelled})</small>
          </b>
          {bookings.length === 0 && <small className="muted">{t("No bookings yet.", "এখনো বুকিং নেই।")}</small>}
          {bookings.map((b: any) => (
            <Link key={b.id} to={`/bookings/${b.id}`} className="mini-row">
              <b>{b.code}</b> {b.service} <span className={`badge s-${b.status}`}>{b.status}</span>
              {b.worker_name && <small className="muted"> · {b.worker_name}</small>}
              {b.final_amount && <small> · {money(b.final_amount)}</small>}
            </Link>
          ))}
        </div>
        <div className="card stack">
          <b>{t("Tickets", "টিকেট")}</b>
          {tickets.length === 0 && <small className="muted">{t("None.", "নেই।")}</small>}
          {tickets.map((tk: any) => (
            <TicketRow key={tk.id} tk={tk} onChanged={d.reload} />
          ))}
        </div>
      </aside>
    </div>
  );
}

function ContactCard({ k, onSaved }: { k: any; onSaved: () => void }) {
  const { t } = useI18n();
  const [f, setF] = useState({ name: k.name || "", phone: k.phone || "", salutation: k.salutation || "none", notes: k.notes || "" });
  const a = useAction();
  return (
    <form
      className="card stack"
      onSubmit={(e) => {
        e.preventDefault();
        a.run(async () => (await patch(`/admin/contacts/${k.id}`, f), onSaved()));
      }}
    >
      <b>{t("Customer", "গ্রাহক")}</b>
      <input value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} placeholder={t("Name", "নাম")} />
      <input value={f.phone} onChange={(e) => setF({ ...f, phone: e.target.value })} placeholder="01XXXXXXXXX" />
      <select value={f.salutation} onChange={(e) => setF({ ...f, salutation: e.target.value })}>
        <option value="none">{t("Address as: not set", "সম্বোধন: ঠিক নেই")}</option>
        <option value="sir">{t("Sir", "স্যার")}</option>
        <option value="madam">{t("Ma'am", "ম্যাম")}</option>
      </select>
      <textarea rows={3} value={f.notes} onChange={(e) => setF({ ...f, notes: e.target.value })} placeholder={t("Team notes", "টিমের নোট")} />
      <small className="muted">
        {k.fb_psid ? "💬 Messenger · " : ""}
        {k.user_id ? t("Has app account", "অ্যাপ অ্যাকাউন্ট আছে") : t("No app account", "অ্যাপ অ্যাকাউন্ট নেই")}
        {k.is_tester ? " · 🧪 test" : ""}
      </small>
      <label className="radio">
        <input type="checkbox" checked={k.ai_enabled} onChange={(e) => a.run(async () => (await patch(`/admin/contacts/${k.id}`, { ai_enabled: e.target.checked }), onSaved()))} />
        {t("AI answers this person (turn off for spam — no AI cost)", "এআই এই ব্যক্তিকে উত্তর দেবে (স্প্যাম হলে বন্ধ করুন — কোনো খরচ নেই)")}
      </label>
      <ErrorBox error={a.error} />
      <button className="btn ghost small" disabled={a.busy}>
        {t("Save", "সংরক্ষণ")}
      </button>
    </form>
  );
}

function TicketRow({ tk, onChanged }: { tk: any; onChanged: () => void }) {
  const { t } = useI18n();
  const a = useAction();
  return (
    <div className="mini-row">
      <b>{tk.code}</b> <span className="tag">{tk.category}</span> {tk.summary}
      <div className="row gap">
        <select value={tk.status} onChange={(e) => a.run(async () => (await patch(`/admin/tickets/${tk.id}`, { status: e.target.value }), onChanged()))}>
          <option value="open">{t("Open", "খোলা")}</option>
          <option value="in_progress">{t("In progress", "চলছে")}</option>
          <option value="resolved">{t("Resolved", "সমাধান")}</option>
        </select>
        <small className="muted">{when(tk.created_at)}</small>
      </div>
      <ErrorBox error={a.error} />
    </div>
  );
}

// ---------------- Team: the agent's control room ----------------

export function AgentPage() {
  const { t } = useI18n();
  const [tab, setTab] = useState<"setup" | "facebook" | "knowledge" | "unanswered" | "tickets" | "usage" | "test">("setup");
  const tabs: [typeof tab, string][] = [
    ["setup", t("Setup", "সেটআপ")],
    ["facebook", "Facebook"],
    ["test", t("Test chat", "টেস্ট চ্যাট")],
    ["knowledge", t("Knowledge book", "নলেজ বুক")],
    ["unanswered", t("Unanswered", "উত্তর হয়নি")],
    ["tickets", t("Tickets", "টিকেট")],
    ["usage", t("Cost & stats", "খরচ ও হিসাব")],
  ];
  return (
    <section>
      <div className="row between">
        <h2>🤖 {t("AI agent", "এআই এজেন্ট")}</h2>
        <Link to="/inbox" className="btn ghost small">
          💬 {t("Inbox", "ইনবক্স")}
        </Link>
      </div>
      <div className="seg">
        {tabs.map(([k, label]) => (
          <button key={k} className={tab === k ? "on" : ""} onClick={() => setTab(k)}>
            {label}
          </button>
        ))}
      </div>
      {tab === "setup" && <AgentSetup />}
      {tab === "facebook" && <FacebookPanel />}
      {tab === "test" && <TestChat />}
      {tab === "knowledge" && <Knowledge />}
      {tab === "unanswered" && <Unanswered />}
      {tab === "tickets" && <Tickets />}
      {tab === "usage" && <Usage />}
    </section>
  );
}

function AgentSetup() {
  const { t } = useI18n();
  const s = useLoad(() => get("/admin/agent/settings"));
  const [instr, setInstr] = useState<string | null>(null);
  const a = useAction();
  // Optimistic: switches move at once; the server's answer (or a reload on error) settles it.
  const save = (body: any) => {
    const prev = s.data;
    if (prev) s.setData({ ...prev, settings: { ...prev.settings, ...body } });
    return a.run(async () => {
      try {
        s.setData(await patch("/admin/agent/settings", body));
      } catch (e) {
        s.setData(prev);
        throw e;
      }
    });
  };
  return (
    <Loaded state={s}>
      {(d: any) => (
        <div className="stack">
          {!d.configured && (
            <div className="error">
              {t("The AI is not connected: set ANTHROPIC_API_KEY on the server. Until then every chat goes to the team.", "এআই সংযুক্ত নয়: সার্ভারে ANTHROPIC_API_KEY দিন। ততক্ষণ সব চ্যাট টিমের কাছে যাবে।")}
            </div>
          )}
          <div className="card stack">
            <label className="radio">
              <input type="checkbox" checked={d.settings.enabled} onChange={(e) => save({ enabled: e.target.checked })} />
              <b>{t("AI agent on", "এআই এজেন্ট চালু")}</b>
            </label>
            <label className="radio">
              <input type="checkbox" checked={d.settings.practice_mode} onChange={(e) => save({ practice_mode: e.target.checked })} />
              <span>
                <b>{t("Practice mode", "প্র্যাকটিস মোড")}</b> — {t("the AI answers only your test chat, not real customers. Turn off to go live.", "এআই শুধু আপনার টেস্ট চ্যাটে উত্তর দেবে, আসল গ্রাহকদের না। লাইভ করতে বন্ধ করুন।")}
              </span>
            </label>
            {d.settings.practice_mode ? <div className="notice">🧪 {t("Practice mode is ON.", "প্র্যাকটিস মোড চালু।")}</div> : <div className="ok">🟢 {t("LIVE — answering customers.", "লাইভ — গ্রাহকদের উত্তর দিচ্ছে।")}</div>}
            <small className="muted">
              {t("Model", "মডেল")}: {d.model} · {t("effort", "এফোর্ট")}: {d.effort} · Facebook: {d.facebook_connected ? "✅" : t("not connected (dry run)", "সংযুক্ত নয় (ড্রাই রান)")}
              {d.facebook_connected && !d.facebook_signature_check && ` · ⚠️ ${t("set FB_APP_SECRET", "FB_APP_SECRET দিন")}`}
            </small>
          </div>
          <div className="card stack">
            <b>{t("Your instructions to the agent", "এজেন্টের জন্য আপনার নির্দেশনা")}</b>
            <small className="muted">
              {t(
                "Write in plain language, like briefing a new salesperson: offers, timings, what to always/never say, how to answer common questions.",
                "সাধারণ ভাষায় লিখুন, যেন নতুন একজন সেলসম্যানকে বোঝাচ্ছেন: অফার, সময়, কী সবসময় বলবে/কখনো বলবে না, সাধারণ প্রশ্নের উত্তর কীভাবে দেবে।"
              )}
            </small>
            <textarea rows={8} value={instr ?? d.settings.instructions} onChange={(e) => setInstr(e.target.value)} placeholder={t("e.g. We work every day 9am–9pm. Always mention our workers are verified. Never promise same-day service after 6pm.", "যেমন: আমরা প্রতিদিন সকাল ৯টা–রাত ৯টা কাজ করি। সবসময় বলবেন আমাদের কর্মীরা যাচাই করা। সন্ধ্যা ৬টার পর একই দিনে সেবার প্রতিশ্রুতি দেবেন না।")} />
            <button className="btn primary" disabled={a.busy || instr === null} onClick={() => save({ instructions: instr }).then(() => setInstr(null))}>
              {t("Save instructions", "নির্দেশনা সংরক্ষণ")}
            </button>
          </div>
          <div className="card row gap">
            <label>
              {t("Team takeover lasts (minutes)", "টিম টেকওভার কতক্ষণ (মিনিট)")}
              <input type="number" min={1} max={1440} defaultValue={d.settings.human_timeout_minutes} onBlur={(e) => save({ human_timeout_minutes: Number(e.target.value) })} />
            </label>
            <label>
              {t("Comment reminder after (minutes, 0 = off)", "কমেন্টে মনে করানো (মিনিট, ০ = বন্ধ)")}
              <input type="number" min={0} max={4320} defaultValue={d.settings.comment_followup_minutes} onBlur={(e) => save({ comment_followup_minutes: Number(e.target.value) })} />
            </label>
          </div>
          <ErrorBox error={a.error} />
        </div>
      )}
    </Loaded>
  );
}

function FacebookPanel() {
  const { t } = useI18n();
  const s = useLoad(() => get("/admin/facebook/status"));
  const a = useAction();
  const mark = (v: boolean | null) => (v === null || v === undefined ? "❔" : v ? "✅" : "❌");
  return (
    <Loaded state={s}>
      {(d: any) => (
        <div className="stack">
          <div className={`card stack ${d.problems.length ? "warn" : ""}`}>
            <div className="row between">
              <b>{d.connected ? `✅ ${t("Connected to", "সংযুক্ত")}: ${d.page?.name} (${d.page?.id})` : `❌ ${t("Facebook Page not connected", "ফেসবুক পেজ সংযুক্ত নয়")}`}</b>
              <button className="btn ghost small" onClick={s.reload}>
                ↻ {t("Check again", "আবার দেখুন")}
              </button>
            </div>
            {d.token?.type && (
              <small className="muted">
                {t("Token", "টোকেন")}: {d.token.type} · {d.token.is_valid ? t("valid", "বৈধ") : t("invalid", "অবৈধ")} ·{" "}
                {d.token.expires_at === 0 ? t("never expires", "মেয়াদ শেষ হয় না") : `${t("expires", "মেয়াদ")} ${new Date(d.token.expires_at * 1000).toLocaleString()}`}
              </small>
            )}
            {d.problems.map((p: string) => (
              <div key={p} className="error">
                {p}
              </div>
            ))}
            {d.problems.length === 0 && <div className="ok">{t("Everything is set up.", "সব ঠিকঠাক সেট করা আছে।")}</div>}
          </div>

          <div className="card stack">
            <b>{t("Permissions", "পারমিশন")}</b>
            <small className="muted">
              {t(
                "In your Meta app add two use cases: “Engage with customers on Messenger from Meta” and “Manage everything on your Page”. Add these permissions inside them, then generate a new Page token.",
                "মেটা অ্যাপে দুটি ইউজ কেস যোগ করুন: “Engage with customers on Messenger from Meta” এবং “Manage everything on your Page”। এগুলোর ভেতরে নিচের পারমিশন যোগ করে নতুন পেজ টোকেন তৈরি করুন।"
              )}
            </small>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th></th>
                    <th>{t("Permission", "পারমিশন")}</th>
                    <th>{t("Use case", "ইউজ কেস")}</th>
                    <th>{t("Needed for", "যে কাজে লাগে")}</th>
                  </tr>
                </thead>
                <tbody>
                  {d.permissions.map((p: any) => (
                    <tr key={p.permission}>
                      <td>{mark(p.granted)}</td>
                      <td>
                        <code>{p.permission}</code>
                      </td>
                      <td>{p.use_case === "Messenger" ? "Engage with customers on Messenger" : "Manage everything on your Page"}</td>
                      <td>{p.why}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="card stack">
            <b>{t("Webhook", "ওয়েবহুক")}</b>
            <small className="muted">
              {t("Callback URL", "কলব্যাক URL")}: <code>https://{t("your-domain", "আপনার-ডোমেইন")}{d.webhook_path}</code> · {t("Verify token = FB_VERIFY_TOKEN", "ভেরিফাই টোকেন = FB_VERIFY_TOKEN")} ·{" "}
              {d.signature_check ? `✅ ${t("signature check on", "সিগনেচার যাচাই চালু")}` : `❌ ${t("set FB_APP_SECRET", "FB_APP_SECRET দিন")}`}
            </small>
            <div className="row gap">
              {d.webhook_fields.map((f: any) => (
                <span key={f.field} className="tag">
                  {mark(f.subscribed)} {f.field}
                </span>
              ))}
            </div>
            <ErrorBox error={a.error} />
            <button className="btn primary" disabled={a.busy || !d.connected} onClick={() => a.run(async () => s.setData(await post("/admin/facebook/subscribe")))}>
              🔗 {t("Connect Page (subscribe to messages, buttons, echoes and comments)", "পেজ সংযুক্ত করুন (মেসেজ, বাটন, ইকো ও কমেন্ট)")}
            </button>
          </div>
        </div>
      )}
    </Loaded>
  );
}

function TestChat() {
  const { t } = useI18n();
  const [conv, setConv] = useState<string | null>(null);
  const a = useAction();
  useEffect(() => {
    a.run(async () => setConv((await post("/admin/agent/test")).conversation_id));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  const d = useLoad(() => (conv ? get(`/admin/inbox/${conv}`) : Promise.resolve(null)), [conv]);
  useInterval(d.reload, 2500, !!conv);
  const end = useAutoScroll(d.data?.messages?.length);
  const send = (text: string, photos: string[], payload?: string) =>
    post(`/admin/agent/test/${conv}/messages`, { text, photo_urls: photos, payload }).then(d.reload);
  return (
    <div className="card chat-page test">
      <small className="muted">{t("Write as if you were a customer. This chat is always answered, even in practice mode.", "গ্রাহক হিসেবে লিখুন। প্র্যাকটিস মোডেও এই চ্যাটে উত্তর আসবে।")}</small>
      <ErrorBox error={a.error} />
      <div className="chat-scroll">
        {(d.data?.messages || []).map((m: Msg) => (
          <Bubble key={m.id} m={m} view="customer" onAction={(p) => send("", [], p)} />
        ))}
        {d.data?.typing && (
          <div className="bubble-row">
            <div className="bubble ai typing">
              <span />
              <span />
              <span />
            </div>
          </div>
        )}
        <div ref={end} />
      </div>
      {conv && <Composer placeholder={t("Write as a customer…", "গ্রাহক হিসেবে লিখুন…")} allowPhotos onSend={(tx, ph) => send(tx, ph)} />}
    </div>
  );
}

type KbRow = {
  id: string;
  category: string;
  question: string;
  answer: string;
  language: "bn" | "en" | "both";
  tags: string[];
  active: boolean;
  source: "manual" | "unanswered" | "import";
  updated_at: string;
};
type ImportResult = { added: number; updated: number; errors: { line: number; message: string }[]; dry_run: boolean };

/** Knowledge book as an editable table: search, filter, inline edit, CSV export/import, JSONL for AI training (UC-25). */
function Knowledge() {
  const { t } = useI18n();
  const list = useLoad<KbRow[]>(() => get("/admin/agent/knowledge"));
  const a = useAction();
  const [q, setQ] = useState("");
  const [cat, setCat] = useState("");
  const [show, setShow] = useState<"all" | "on" | "off">("all");
  const [draft, setDraft] = useState<null | { category: string; question: string; answer: string; language: string; tags: string }>(null);
  const [imp, setImp] = useState<null | { name: string; csv: string; preview: ImportResult }>(null);
  const fileRef = useRef<HTMLInputElement>(null);

  const rows = list.data || [];
  const categories = Array.from(new Set(rows.map((r) => r.category))).sort((x, y) => x.localeCompare(y));
  const needle = q.trim().toLowerCase();
  const shown = rows.filter(
    (r) =>
      (!cat || r.category === cat) &&
      (show === "all" || (show === "on" ? r.active : !r.active)) &&
      (!needle || [r.question, r.answer, r.category, r.tags.join(" ")].some((x) => x.toLowerCase().includes(needle)))
  );

  const save = (id: string, body: Partial<Omit<KbRow, "tags">> & { tags?: string[] }) =>
    a.run(async () => {
      await patch(`/admin/agent/knowledge/${id}`, body);
      list.reload();
    });
  const today = new Date().toISOString().slice(0, 10);

  const pickFile = async (f: File | undefined) => {
    if (!f) return;
    const csv = await f.text();
    await a.run(async () => {
      const preview = await post<ImportResult>("/admin/agent/knowledge/import", { csv, dry_run: true });
      setImp({ name: f.name, csv, preview });
    });
    if (fileRef.current) fileRef.current.value = "";
  };

  return (
    <div className="stack">
      <div className="card stack">
        <div className="row between wrap">
          <b>{t("Knowledge book", "নলেজ বুক")}</b>
          <span className="muted">
            {rows.length} {t("rows", "টি সারি")} · {rows.filter((r) => r.active).length} {t("active", "চালু")} · {categories.length} {t("categories", "ক্যাটাগরি")}
          </span>
        </div>
        <div className="row wrap" style={{ gap: 8 }}>
          <button className="btn primary" onClick={() => setDraft({ category: cat || "General", question: "", answer: "", language: "bn", tags: "" })}>
            + {t("Add row", "সারি যোগ করুন")}
          </button>
          <button className="btn" disabled={a.busy} onClick={() => a.run(() => downloadFile("/admin/agent/knowledge/export?format=csv", `janata-knowledge-book-${today}.csv`))}>
            ⬇ {t("Export CSV", "CSV এক্সপোর্ট")}
          </button>
          <button
            className="btn"
            disabled={a.busy}
            title={t("Active rows as JSONL chat examples for fine-tuning", "চালু সারিগুলো AI প্রশিক্ষণের JSONL ফরম্যাটে")}
            onClick={() => a.run(() => downloadFile("/admin/agent/knowledge/export?format=jsonl", `janata-knowledge-training-${today}.jsonl`))}
          >
            ⬇ {t("Export for AI training (JSONL)", "AI প্রশিক্ষণের জন্য এক্সপোর্ট (JSONL)")}
          </button>
          <button className="btn" disabled={a.busy} onClick={() => fileRef.current?.click()}>
            ⬆ {t("Import CSV", "CSV ইমপোর্ট")}
          </button>
          <input ref={fileRef} type="file" accept=".csv,text/csv" hidden onChange={(e) => pickFile(e.target.files?.[0])} />
        </div>
        <div className="row wrap" style={{ gap: 8 }}>
          <input style={{ flex: "1 1 220px" }} placeholder={t("Search question, answer, tag…", "প্রশ্ন, উত্তর, ট্যাগ খুঁজুন…")} value={q} onChange={(e) => setQ(e.target.value)} />
          <select value={cat} onChange={(e) => setCat(e.target.value)}>
            <option value="">{t("All categories", "সব ক্যাটাগরি")}</option>
            {categories.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
          <select value={show} onChange={(e) => setShow(e.target.value as "all" | "on" | "off")}>
            <option value="all">{t("Active and off", "চালু ও বন্ধ")}</option>
            <option value="on">{t("Active only", "শুধু চালু")}</option>
            <option value="off">{t("Switched off", "বন্ধ")}</option>
          </select>
        </div>
        <span className="muted">
          {t(
            "Edit any cell and click outside it to save. CSV columns: id, category, question, answer, language (bn/en/both), tags, active (yes/no). Rows with an id update that row; rows without one are added.",
            "যেকোনো ঘর বদলে বাইরে ক্লিক করলেই সেভ হবে। CSV কলাম: id, category, question, answer, language (bn/en/both), tags, active (yes/no)। id থাকলে সেই সারি বদলাবে, না থাকলে নতুন সারি যোগ হবে।"
          )}
        </span>
        <ErrorBox error={a.error} />
      </div>

      {imp && (
        <div className="card stack">
          <b>
            {t("Import", "ইমপোর্ট")}: {imp.name}
          </b>
          <span>
            {t(`Will add ${imp.preview.added} and update ${imp.preview.updated} rows.`, `${imp.preview.added}টি নতুন যোগ হবে, ${imp.preview.updated}টি বদলাবে।`)}
            {imp.preview.errors.length > 0 && ` ${t(`${imp.preview.errors.length} rows have problems and will be skipped:`, `${imp.preview.errors.length}টি সারিতে সমস্যা, বাদ যাবে:`)}`}
          </span>
          {imp.preview.errors.length > 0 && (
            <ul className="muted" style={{ margin: 0 }}>
              {imp.preview.errors.slice(0, 20).map((e) => (
                <li key={e.line}>
                  {t("Line", "লাইন")} {e.line}: {e.message}
                </li>
              ))}
            </ul>
          )}
          <div className="row" style={{ gap: 8 }}>
            <button
              className="btn primary"
              disabled={a.busy || imp.preview.added + imp.preview.updated === 0}
              onClick={() =>
                a.run(async () => {
                  const r = await post<ImportResult>("/admin/agent/knowledge/import", { csv: imp.csv });
                  setImp(null);
                  list.reload();
                  alert(t(`Imported: ${r.added} added, ${r.updated} updated.`, `ইমপোর্ট হয়েছে: ${r.added}টি যোগ, ${r.updated}টি বদল।`));
                })
              }
            >
              {t("Import now", "এখনই ইমপোর্ট করুন")}
            </button>
            <button className="btn" onClick={() => setImp(null)}>
              {t("Cancel", "বাতিল")}
            </button>
          </div>
        </div>
      )}

      <datalist id="kb-categories">
        {categories.map((c) => (
          <option key={c} value={c} />
        ))}
      </datalist>

      <Loaded state={list}>
        {() => (
          <div className="table-wrap">
            <table className="kb-table">
              <thead>
                <tr>
                  <th style={{ width: 130 }}>{t("Category", "ক্যাটাগরি")}</th>
                  <th>{t("Question", "প্রশ্ন")}</th>
                  <th>{t("Answer", "উত্তর")}</th>
                  <th style={{ width: 80 }}>{t("Lang", "ভাষা")}</th>
                  <th style={{ width: 140 }}>{t("Tags", "ট্যাগ")}</th>
                  <th style={{ width: 60 }}>{t("On", "চালু")}</th>
                  <th style={{ width: 90 }}>{t("Source", "উৎস")}</th>
                  <th style={{ width: 40 }} />
                </tr>
              </thead>
              <tbody>
                {draft && (
                  <tr className="kb-draft">
                    <td>
                      <input list="kb-categories" value={draft.category} onChange={(e) => setDraft({ ...draft, category: e.target.value })} />
                    </td>
                    <td>
                      <textarea rows={2} autoFocus placeholder={t("e.g. Do you work on Fridays?", "যেমন: শুক্রবার কি কাজ করেন?")} value={draft.question} onChange={(e) => setDraft({ ...draft, question: e.target.value })} />
                    </td>
                    <td>
                      <textarea rows={2} placeholder={t("Answer", "উত্তর")} value={draft.answer} onChange={(e) => setDraft({ ...draft, answer: e.target.value })} />
                    </td>
                    <td>
                      <select value={draft.language} onChange={(e) => setDraft({ ...draft, language: e.target.value })}>
                        <option value="bn">bn</option>
                        <option value="en">en</option>
                        <option value="both">both</option>
                      </select>
                    </td>
                    <td>
                      <input placeholder="ac, price" value={draft.tags} onChange={(e) => setDraft({ ...draft, tags: e.target.value })} />
                    </td>
                    <td colSpan={3}>
                      <div className="row" style={{ gap: 6 }}>
                        <button
                          className="btn primary small"
                          disabled={a.busy}
                          onClick={() =>
                            a.run(async () => {
                              await post("/admin/agent/knowledge", { ...draft, tags: draft.tags.split(",").map((x) => x.trim()).filter(Boolean) });
                              setDraft(null);
                              list.reload();
                            })
                          }
                        >
                          {t("Save", "সেভ")}
                        </button>
                        <button className="btn small" onClick={() => setDraft(null)}>
                          ✕
                        </button>
                      </div>
                    </td>
                  </tr>
                )}
                {shown.length === 0 && !draft && (
                  <tr>
                    <td colSpan={8}>
                      <Empty>
                        {rows.length
                          ? t("No rows match the filters.", "ফিল্টারে কোনো সারি মেলেনি।")
                          : t("Empty. Add your business rules, timings, policies… or import a CSV.", "খালি। আপনার নিয়ম, সময়, নীতি যোগ করুন… বা CSV ইমপোর্ট করুন।")}
                      </Empty>
                    </td>
                  </tr>
                )}
                {shown.map((r) => (
                  <tr key={`${r.id}-${r.updated_at}`} className={r.active ? "" : "dim"}>
                    <td>
                      <input list="kb-categories" defaultValue={r.category} onBlur={(e) => e.target.value.trim() !== r.category && save(r.id, { category: e.target.value })} />
                    </td>
                    <td>
                      <textarea rows={2} defaultValue={r.question} onBlur={(e) => e.target.value.trim() !== r.question && save(r.id, { question: e.target.value })} />
                    </td>
                    <td>
                      <textarea rows={3} defaultValue={r.answer} onBlur={(e) => e.target.value.trim() !== r.answer && save(r.id, { answer: e.target.value })} />
                    </td>
                    <td>
                      <select value={r.language} onChange={(e) => save(r.id, { language: e.target.value as KbRow["language"] })}>
                        <option value="bn">bn</option>
                        <option value="en">en</option>
                        <option value="both">both</option>
                      </select>
                    </td>
                    <td>
                      <input
                        defaultValue={r.tags.join(", ")}
                        onBlur={(e) => {
                          const tags = e.target.value.split(",").map((x) => x.trim()).filter(Boolean);
                          if (tags.join(",") !== r.tags.join(",")) save(r.id, { tags });
                        }}
                      />
                    </td>
                    <td>
                      <label className="switch">
                        <input type="checkbox" checked={r.active} onChange={() => save(r.id, { active: !r.active })} />
                        <span />
                      </label>
                    </td>
                    <td className="muted">
                      {r.source === "unanswered" ? t("Taught", "শেখানো") : r.source === "import" ? t("Imported", "ইমপোর্ট") : t("Manual", "নিজে লেখা")}
                    </td>
                    <td>
                      <button
                        className="btn small"
                        title={t("Delete row", "সারি মুছুন")}
                        onClick={() => confirm(t("Delete this row?", "এই সারিটি মুছবেন?")) && a.run(async () => (await del(`/admin/agent/knowledge/${r.id}`), list.reload()))}
                      >
                        🗑
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Loaded>
    </div>
  );
}

function Unanswered() {
  const { t } = useI18n();
  const list = useLoad(() => get("/admin/agent/unanswered"));
  return (
    <Loaded state={list}>
      {(rows: any[]) =>
        rows.length === 0 ? (
          <Empty>{t("The agent could answer everything so far. 👍", "এজেন্ট এখন পর্যন্ত সব প্রশ্নের উত্তর দিতে পেরেছে। 👍")}</Empty>
        ) : (
          <div className="list">
            {rows.map((q) => (
              <TeachRow key={q.id} q={q} onDone={list.reload} />
            ))}
          </div>
        )
      }
    </Loaded>
  );
}

function TeachRow({ q, onDone }: { q: any; onDone: () => void }) {
  const { t } = useI18n();
  const [ans, setAns] = useState("");
  const a = useAction();
  return (
    <div className="item stack">
      <div className="row between">
        <b>{q.question}</b>
        <span className="tag">×{q.times}</span>
      </div>
      <small className="muted">
        {when(q.last_seen_at)}
        {q.last_conversation_id && (
          <>
            {" · "}
            <Link to={`/inbox/${q.last_conversation_id}`}>{t("open chat", "চ্যাট দেখুন")}</Link>
          </>
        )}
      </small>
      <div className="row gap nowrap">
        <input placeholder={t("Write the answer once — the agent will use it from now on", "একবার উত্তর লিখুন — এরপর এজেন্ট নিজেই বলবে")} value={ans} onChange={(e) => setAns(e.target.value)} />
        <button className="btn primary small" disabled={a.busy || !ans.trim()} onClick={() => a.run(async () => (await post(`/admin/agent/unanswered/${q.id}/resolve`, { answer: ans }), onDone()))}>
          {t("Teach", "শেখান")}
        </button>
        <button className="btn ghost small" disabled={a.busy} onClick={() => a.run(async () => (await post(`/admin/agent/unanswered/${q.id}/resolve`, {}), onDone()))}>
          {t("Dismiss", "বাদ দিন")}
        </button>
      </div>
      <ErrorBox error={a.error} />
    </div>
  );
}

function Tickets() {
  const { t } = useI18n();
  const [status, setStatus] = useState("active");
  const list = useLoad(() => get(`/admin/tickets${qs({ status, per_page: 100 })}`), [status]);
  return (
    <div className="stack">
      <div className="seg small">
        {[
          ["active", t("Open", "খোলা")],
          ["resolved", t("Resolved", "সমাধান")],
          ["", t("All", "সব")],
        ].map(([k, l]) => (
          <button key={k} className={status === k ? "on" : ""} onClick={() => setStatus(k)}>
            {l}
          </button>
        ))}
      </div>
      <Loaded state={list}>
        {(d: any) =>
          d.data.length === 0 ? (
            <Empty>{t("No tickets.", "কোনো টিকেট নেই।")}</Empty>
          ) : (
            <div className="list">
              {d.data.map((tk: any) => (
                <div key={tk.id} className="item stack">
                  <div className="row between">
                    <b>
                      {tk.code} · {tk.contact_name}
                    </b>
                    <small className="muted">
                      {when(tk.created_at)} · {tk.created_by_ai ? "🤖" : "🧑‍💼"} {tk.assigned_name && `· 👤 ${tk.assigned_name}`}
                    </small>
                  </div>
                  <TicketRow tk={tk} onChanged={list.reload} />
                  {tk.conversation_id && <Link to={`/inbox/${tk.conversation_id}`}>{t("Open chat", "চ্যাট খুলুন")} →</Link>}
                </div>
              ))}
            </div>
          )
        }
      </Loaded>
    </div>
  );
}

function Usage() {
  const { t } = useI18n();
  const u = useLoad(() => get("/admin/agent/usage"));
  return (
    <Loaded state={u}>
      {(d: any) => (
        <div className="stack">
          <div className="stats">
            <div className="stat accent">
              <small>{t("AI cost (30 days)", "এআই খরচ (৩০ দিন)")}</small>
              <b>৳{d.cost_bdt}</b>
              <small className="muted">${d.cost_usd}</small>
            </div>
            <div className="stat">
              <small>{t("Avg per AI reply", "প্রতি উত্তরে গড়")}</small>
              <b>৳{d.avg_cost_per_reply_bdt}</b>
            </div>
            <div className="stat">
              <small>{t("Customer messages", "গ্রাহকের মেসেজ")}</small>
              <b>{d.customer_messages}</b>
            </div>
            <div className="stat">
              <small>{t("AI replies", "এআই উত্তর")}</small>
              <b>{d.ai_messages}</b>
            </div>
            <div className="stat">
              <small>{t("Team replies", "টিমের উত্তর")}</small>
              <b>{d.team_messages}</b>
            </div>
            <div className="stat">
              <small>{t("Handed to team", "টিমে পাঠানো")}</small>
              <b>{d.handoffs}</b>
            </div>
            <div className="stat">
              <small>{t("Bookings taken by AI", "এআই-এর নেওয়া বুকিং")}</small>
              <b>{d.bookings_by_ai}</b>
            </div>
            <div className={`stat ${d.errors > 0 ? "warn" : ""}`}>
              <small>{t("Errors", "ত্রুটি")}</small>
              <b>{d.errors}</b>
            </div>
          </div>
          <small className="muted">
            {t("Every AI run below, with its exact tokens and cost (1 USD = ", "নিচে প্রতিটি এআই রান, সঠিক টোকেন ও খরচসহ (১ ডলার = ")}
            {d.usd_to_bdt} BDT).
          </small>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>{t("When", "কখন")}</th>
                  <th>{t("Chat", "চ্যাট")}</th>
                  <th>{t("Result", "ফলাফল")}</th>
                  <th>{t("Tools", "টুল")}</th>
                  <th>{t("Tokens in/out/cached", "টোকেন ইন/আউট/ক্যাশ")}</th>
                  <th>{t("Cost", "খরচ")}</th>
                </tr>
              </thead>
              <tbody>
                {d.lines.map((r: any) => (
                  <tr key={r.id}>
                    <td>
                      <small>{when(r.created_at)}</small>
                    </td>
                    <td>{r.conversation_id ? <Link to={`/inbox/${r.conversation_id}`}>{r.contact_name || "—"}</Link> : "—"}</td>
                    <td>
                      {r.purpose === "assist" ? "✨ " : ""}
                      {r.status}
                      {r.error && <small className="err"> {r.error}</small>}
                    </td>
                    <td>
                      <small>{r.tools_used.join(", ")}</small>
                    </td>
                    <td>
                      <small>
                        {r.input_tokens}/{r.output_tokens}/{r.cache_read_tokens}
                      </small>
                    </td>
                    <td>৳{(Number(r.cost_usd) * d.usd_to_bdt).toFixed(2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </Loaded>
  );
}
