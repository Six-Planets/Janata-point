// End-to-end test of the unified inbox + AI agent WITHOUT spending money:
// starts a mock Claude Messages API on :9999 that returns scripted tool calls,
// and checks every request the backend sends (headers, caching, strict tools, context).
//
// Run the API with: ANTHROPIC_API_KEY=test-key, ANTHROPIC_BASE_URL=http://host.docker.internal:9999,
// AI_DEBOUNCE_MS=600, DEV_LOGIN=true. Then: node e2e-inbox.mjs http://localhost:3000
import http from "node:http";

const BASE = (process.argv[2] || "http://localhost:3000") + "/v1";
let pass = 0, fail = 0;
const ok = (c, label, extra = "") => (c ? (pass++, console.log("  PASS", label)) : (fail++, console.log("  FAIL", label, extra)));
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

// ---------------- mock Claude ----------------
const requests = [];
const violations = [];
const textOf = (content) => (typeof content === "string" ? content : (content || []).filter((b) => b.type === "text").map((b) => b.text).join("\n"));
function check(req, headers) {
  const v = (m) => violations.push(m);
  if (headers["x-api-key"] !== "test-key") v("missing x-api-key");
  if (headers["anthropic-version"] !== "2026-10-21") v("wrong anthropic-version " + headers["anthropic-version"]);
  if (!String(headers["anthropic-beta"] || "").includes("server-side-fallback-2026-07-01")) v("missing fallback beta");
  if (req.fallbacks !== "default") v("fallbacks not default");
  if (!req.output_config?.effort) v("no effort");
  if (req.thinking) v("thinking param should be omitted on Opus 5.5");
  if (req.temperature !== undefined) v("temperature sent");
  const sys = req.system;
  if (!Array.isArray(sys) || sys.at(-1)?.cache_control?.ttl !== "1h") v("system last block lacks 1h cache_control");
  if (!/service_id [0-9a-f-]{36}/.test(sys?.map((b) => b.text).join("\n") || "")) v("catalog missing from system");
  if (/\d{1,2}:\d{2} (AM|PM)/.test(sys?.map((b) => b.text).join("\n"))) v("time inside system prompt (breaks cache)");
  for (const t of req.tools || []) {
    if (t.strict !== true || t.input_schema?.additionalProperties !== false) v("tool not strict: " + t.name);
  }
  if (req.tool_choice && req.tool_choice.type !== "none") v("forced tool_choice " + req.tool_choice.type);
  const msgs = req.messages;
  if (msgs[0]?.role !== "user") v("first message not user");
  const ctxIdx = msgs.findIndex((m) => m.role === "system");
  if (ctxIdx < 1) v("no mid-conversation context message");
  else {
    if (msgs[ctxIdx - 1].role !== "user") v("context message must follow a user message");
    if (!textOf(msgs[ctxIdx].content).includes("<context>")) v("context message lacks <context>");
    // The cached history must carry a breakpoint (on its last block; an assist request appends the
    // team member's question after it, uncached).
    const marked = msgs.slice(0, ctxIdx).some((m) => Array.isArray(m.content) && m.content.some((b) => b.cache_control));
    if (!marked) v("history lacks a cache_control breakpoint");
    if (!req.tool_choice) {
      const lastUser = msgs[ctxIdx - 1].content;
      if (!Array.isArray(lastUser) || !lastUser.at(-1)?.cache_control) v("history tail lacks cache_control");
    }
  }
  for (let i = 1; i < msgs.length; i++) {
    if (msgs[i].role === msgs[i - 1].role && msgs[i].role !== "system") v(`two ${msgs[i].role} turns in a row at ${i}`);
  }
}

let n = 0;
const reply = (content, stop = "end_turn") => ({
  id: "msg_mock_" + ++n, type: "message", role: "assistant", model: "claude-opus-5-5", content, stop_reason: stop,
  usage: { input_tokens: 900, output_tokens: 120, cache_read_input_tokens: 6000, cache_creation_input_tokens: 0 },
});
const text = (t) => reply([{ type: "text", text: t }]);
const tool = (name, input) => reply([{ type: "tool_use", id: "toolu_" + ++n, name, input }], "tool_use");

function script(req) {
  const msgs = req.messages;
  const sysText = req.system.map((b) => b.text).join("\n");
  const serviceId = sysText.match(/service_id ([0-9a-f-]{36})/)?.[1];
  const areaId = sysText.match(/area_id ([0-9a-f-]{36})/)?.[1];
  const ctx = textOf(msgs.find((m) => m.role === "system")?.content);
  const last = msgs.at(-1);
  // Continuing after tool results
  if (last.role === "user" && Array.isArray(last.content) && last.content.some((b) => b.type === "tool_result")) {
    const r = last.content.find((b) => b.type === "tool_result");
    if (String(r.content).startsWith("Public reply posted")) return text("আপনার কমেন্টের জন্য ধন্যবাদ! ফ্যান মেরামত ৳৩০০–৳৮০০। কোন এলাকায় আছেন?");
    if (String(r.content).includes("ticket")) return text("দুঃখিত, আমাদের একজন টিম মেম্বার শীঘ্রই আপনাকে উত্তর দেবেন।");
    return text("ধন্যবাদ! আর কিছু লাগলে জানাবেন।");
  }
  if (req.tool_choice?.type === "none") return text("• গ্রাহক ফ্যান মেরামত চান\n• বুকিং হয়েছে");
  const userText = msgs.filter((m) => m.role === "user").map((m) => textOf(m.content)).at(-1) || "";
  const hasImage = (msgs.filter((m) => m.role === "user").at(-1)?.content || []).some?.((b) => b.type === "image");
  if (ctx.includes("PUBLIC comment") && ctx.includes("Already replied publicly to this comment: no")) return tool("reply_to_comment", { text: "ধন্যবাদ! বিস্তারিত ইনবক্সে পাঠিয়েছি 📩" });
  if (hasImage) return tool("show_services", { service_ids: [serviceId], intro_text: "ছবি দেখে মনে হচ্ছে এটা লাগবে:" });
  if (userText.includes("অভিযোগ")) return tool("handoff_to_human", { category: "complaint", summary: "Customer complains the worker was late", open_ticket: true });
  if (userText.includes("বুক করুন")) return tool("create_booking", { service_id: serviceId, area_id: areaId, address: "House 5, Road 2", phone: "01912345678", customer_name: "Rahim", preferred_time: "2026-12-20T17:00:00+06:00", note: "Fan noise" });
  if (userText.includes("এটি নিতে চাই")) return tool("send_choices", { question: "কখন আসলে সুবিধা?", options: ["যত দ্রুত সম্ভব", "বিকেলে"] });
  if (userText.includes("ফ্যান")) return tool("show_services", { service_ids: [serviceId], intro_text: "এই সেবাটি দেখুন:" });
  if (userText.includes("unknown policy")) return tool("log_unanswered_question", { question: "Do you work on Fridays?" });
  return text("ওয়ালাইকুম আসসালাম! কীভাবে সাহায্য করতে পারি?");
}

const mock = http.createServer((req, res) => {
  let body = "";
  req.on("data", (c) => (body += c));
  req.on("end", () => {
    const j = JSON.parse(body || "{}");
    requests.push(j);
    check(j, req.headers);
    const out = script(j);
    res.writeHead(200, { "content-type": "application/json" }).end(JSON.stringify(out));
  });
});
await new Promise((r) => mock.listen(9999, "0.0.0.0", r));

// ---------------- API helpers ----------------
async function call(method, path, { token, body } = {}) {
  const headers = { "content-type": "application/json" };
  if (token) headers.authorization = `Bearer ${token}`;
  const r = await fetch(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  const t = await r.text();
  let json; try { json = t ? JSON.parse(t) : null; } catch { json = t; }
  return { status: r.status, json };
}
const devLogin = async (role) => (await call("POST", "/auth/dev-login", { body: { role } })).json.access_token;
async function until(fn, label, ms = 12000) {
  const end = Date.now() + ms;
  while (Date.now() < end) {
    const v = await fn();
    if (v) return v;
    await sleep(400);
  }
  console.log("  (timed out waiting for: " + label + ")");
  return null;
}
const fb = (body) => call("POST", "/webhooks/facebook", { body });

try {
  console.log("1. Setup");
  const A = await devLogin("admin");
  const tag = String(Date.now()).slice(-5);
  const area = await call("POST", "/admin/areas", { token: A, body: { name_bn: `ওয়ার্ড ${tag}`, name_en: `Ward ${tag}` } });
  const cats = await call("GET", "/admin/categories", { token: A });
  const svc = await call("POST", "/admin/services", { token: A, body: { category_id: cats.json[0].id, name_bn: `ফ্যান মেরামত ${tag}`, name_en: `Fan Repair ${tag}`, price_type: "range", price_min: "300", price_max: "800" } });
  ok(area.status === 201 && svc.status === 201, "area + service created");
  await call("PATCH", "/admin/agent/settings", { token: A, body: { practice_mode: true, instructions: "" } });
  const cfg = await call("GET", "/admin/agent/settings", { token: A });
  ok(cfg.json.configured === true && cfg.json.settings.practice_mode === true, "agent configured; practice mode on", JSON.stringify(cfg.json));

  console.log("2. Practice mode protects real customers");
  // A brand-new customer every run (OTP login; the test server returns the code).
  const phone = "0191" + String(Math.floor(Math.random() * 1e7)).padStart(7, "0");
  const otp = await call("POST", "/auth/otp/request", { body: { phone } });
  const login = await call("POST", "/auth/otp/verify", { body: { phone, code: otp.json.dev_code } });
  const C = login.json.access_token;
  await call("PATCH", "/me", { token: C, body: { name: "Rahim " + tag } });
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "আসসালামু আলাইকুম" } });
  const flagged = await until(async () => {
    const l = await call("GET", "/admin/inbox?filter=needs_human", { token: A });
    return l.json.data.find((r) => r.handoff_reason?.includes("Practice mode"));
  }, "practice flag");
  ok(!!flagged, "real customer is NOT answered in practice mode; chat flagged for the team");
  const T = await call("POST", "/admin/agent/test", { token: A });
  await call("POST", `/admin/agent/test/${T.json.conversation_id}/messages`, { token: A, body: { text: "হ্যালো" } });
  const testReply = await until(async () => {
    const d = await call("GET", `/admin/inbox/${T.json.conversation_id}`, { token: A });
    return d.json.messages.find((m) => m.author === "ai");
  }, "test chat reply");
  ok(!!testReply, "owner's test chat IS answered in practice mode");
  await call("PATCH", "/admin/agent/settings", { token: A, body: { practice_mode: false, instructions: "Always mention that our workers are verified." } });

  console.log("3. App customer: greeting, cards, button, booking");
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "আবার আসসালামু আলাইকুম" } });
  ok(await until(async () => (await call("GET", "/me/inbox", { token: C })).json.messages.filter((m) => m.author === "ai").length >= 1, "greeting"), "AI greets the app customer");
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "আমার ফ্যান ঠিক করতে চাই" } });
  const cards = await until(async () => (await call("GET", "/me/inbox", { token: C })).json.messages.find((m) => m.kind === "cards"), "cards");
  ok(cards && /^[0-9a-f-]{36}$/.test(cards.meta.cards[0].service_id) && cards.meta.cards[0].subtitle.includes("৳"), "AI sends service cards (service id + price)", JSON.stringify(cards?.meta));
  ok(cards && cards.body.includes("দেখুন"), "cards carry the intro line");
  await call("POST", "/me/inbox/messages", { token: C, body: { payload: `WANT:${svc.json.id}` } });
  const choices = await until(async () => (await call("GET", "/me/inbox", { token: C })).json.messages.find((m) => m.kind === "choices"), "choices");
  ok(choices && choices.meta.options.length === 2, "card button → AI asks with tap-to-answer choices");
  const inboxNow = await call("GET", "/me/inbox", { token: C });
  ok(inboxNow.json.messages.some((m) => m.body.startsWith("আমি এটি নিতে চাই")), "button tap stored as a readable message");
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "ঠিক আছে, বুক করুন" } });
  const bill = await until(async () => (await call("GET", "/me/inbox", { token: C })).json.messages.find((m) => m.kind === "bill"), "bill");
  ok(bill && /JSP-\d+/.test(bill.body) && bill.body.includes("নগদে"), "booking created by the AI; bill sent in chat", bill?.body);
  const myB = await call("GET", "/bookings", { token: C });
  ok(myB.json.data.some((b) => b.code === bill?.meta?.code && b.note?.includes("AI agent")), "booking is real (in /bookings, marked as AI-made)");

  console.log("4. Photo recognition");
  const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAIAAAD91JpzAAAAFklEQVR4nGP8z8DAwMDAxMDAwMDAAAANHQEDasKb6QAAAABJRU5ErkJggg==", "base64");
  const fd = new FormData(); fd.append("file", new Blob([PNG], { type: "image/png" }), "x.png");
  const up = await (await fetch(BASE + "/uploads", { method: "POST", headers: { authorization: `Bearer ${C}` }, body: fd })).json();
  const before = requests.length;
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "", photo_urls: [up.url] } });
  await until(async () => requests.length > before, "image request");
  const imgReq = requests.slice(before).find((r) => r.messages.some((m) => Array.isArray(m.content) && m.content.some((b) => b.type === "image")));
  ok(imgReq && imgReq.messages.flatMap((m) => (Array.isArray(m.content) ? m.content : [])).find((b) => b.type === "image").source.type === "base64", "customer photo sent to Claude as an image (base64)");

  console.log("5. Messenger");
  const psid = "PSID" + tag;
  await fb({ object: "page", entry: [{ id: "PAGE1", messaging: [{ sender: { id: psid }, recipient: { id: "PAGE1" }, message: { mid: "m-" + tag, text: "hello " + tag } }] }] });
  const fbConv = await until(async () => {
    const l = await call("GET", `/admin/inbox?q=hello%20${tag}`, { token: A });
    return l.json.data[0];
  }, "messenger conversation");
  ok(!!fbConv, "Messenger message appears in the unified inbox");
  const fbReply = await until(async () => (await call("GET", `/admin/inbox/${fbConv.id}`, { token: A })).json.messages.find((m) => m.author === "ai"), "fb ai reply");
  ok(fbReply && fbReply.channel === "messenger" && !fbReply.error, "AI replied on Messenger (dry run, no error)", JSON.stringify(fbReply));
  await fb({ object: "page", entry: [{ id: "PAGE1", messaging: [{ sender: { id: psid }, message: { mid: "m-" + tag, text: "hello " + tag } }] }] });
  await sleep(1500);
  const dd = await call("GET", `/admin/inbox/${fbConv.id}`, { token: A });
  ok(dd.json.messages.filter((m) => m.direction === "in").length === 1, "duplicate webhook delivery ignored");

  console.log("6. Team takeover with '.'");
  let r = await call("POST", `/admin/inbox/${fbConv.id}/messages`, { token: A, body: { text: "." } });
  ok(r.json.handler === "human" && r.json.human_until, "'.' pauses the AI (with auto-return time)");
  const aiBefore = dd.json.messages.filter((m) => m.author === "ai").length;
  await fb({ object: "page", entry: [{ id: "PAGE1", messaging: [{ sender: { id: psid }, message: { mid: "m2-" + tag, text: "দাম কত?" } }] }] });
  await sleep(2500);
  const d2 = await call("GET", `/admin/inbox/${fbConv.id}`, { token: A });
  ok(d2.json.messages.filter((m) => m.author === "ai").length === aiBefore, "AI stays silent while the team handles the chat");
  r = await call("POST", `/admin/inbox/${fbConv.id}/messages`, { token: A, body: { text: "ভাই, ৩০০ টাকা থেকে শুরু।" } });
  ok(r.status === 201, "staff reply sent");
  r = await call("POST", `/admin/inbox/${fbConv.id}/messages`, { token: A, body: { text: "." } });
  ok(r.json.handler === "ai", "second '.' hands the chat back to the AI");
  await fb({ object: "page", entry: [{ id: "PAGE1", messaging: [{ sender: { id: "PAGE1" }, recipient: { id: psid }, message: { mid: "echo-" + tag, text: "From Business Suite", is_echo: true } }] }] });
  const echoed = await until(async () => {
    const d = await call("GET", `/admin/inbox/${fbConv.id}`, { token: A });
    return d.json.conversation.handler === "human" && d.json.messages.some((m) => m.body === "From Business Suite" && m.author === "staff");
  }, "echo");
  ok(!!echoed, "reply typed in Meta Business Suite is recorded and pauses the AI");
  await call("POST", `/admin/inbox/${fbConv.id}/handler`, { token: A, body: { handler: "ai" } });

  console.log("7. Page comment → public reply + private inbox message");
  await fb({ object: "page", entry: [{ id: "PAGE1", changes: [{ field: "feed", value: { item: "comment", verb: "add", comment_id: "c" + tag, post_id: "p" + tag, parent_id: "p" + tag, from: { id: "F" + tag, name: "Karim " + tag }, message: "দাম কত?" } }] }] });
  const cConv = await until(async () => (await call("GET", `/admin/inbox?q=Karim%20${tag}`, { token: A })).json.data[0], "comment conv");
  const cd = await until(async () => {
    const d = await call("GET", `/admin/inbox/${cConv.id}`, { token: A });
    const pub = d.json.messages.find((m) => m.kind === "comment_reply");
    const priv = d.json.messages.find((m) => m.direction === "out" && m.meta?.private_reply_to === "c" + tag);
    return pub && priv ? d.json : null;
  }, "comment replies");
  ok(!!cd, "AI replied publicly under the comment AND privately in the inbox");
  ok(cd && cd.conversation.comment_followup_at, "comment follow-up reminder scheduled");

  console.log("8. Complaint → hand-off + ticket");
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "আমার একটা অভিযোগ আছে, মিস্ত্রি দেরি করেছে" } });
  const myConv0 = (await call("GET", "/me/inbox", { token: C })).json.conversation_id;
  const ticket = await until(async () => (await call("GET", "/admin/tickets?status=active", { token: A })).json.data.find((t) => t.created_by_ai && t.category === "complaint" && t.conversation_id === myConv0), "ticket");
  ok(!!ticket, "AI opened a complaint ticket");
  const cl = await call("GET", "/admin/inbox?filter=needs_human", { token: A });
  const myConvId = (await call("GET", "/me/inbox", { token: C })).json.conversation_id;
  ok(cl.json.data.some((c) => c.id === myConvId && c.handoff_reason?.startsWith("[complaint]") && c.handler === "human"), "chat handed to the team, AI paused", JSON.stringify((await call("GET", `/admin/inbox/${myConvId}`, { token: A })).json.conversation));
  const counts = await call("GET", "/admin/inbox/counts", { token: A });
  ok(counts.json.needs_human >= 1 && counts.json.open_tickets >= 1, "inbox counts for badges");

  console.log("9. Team tools: assist, notes, snooze, assign, AI off");
  const convId = myConvId;
  const as = await call("POST", `/admin/inbox/${convId}/assist`, { token: A, body: { mode: "summary" } });
  ok(as.status === 200 && as.json.text.includes("•"), "AI assistant summarises the chat for the team");
  ok(requests.at(-1).tool_choice?.type === "none", "assist request disables tools");
  await call("POST", `/admin/inbox/${convId}/notes`, { token: A, body: { text: "Call him after 5pm" } });
  const snooze = await call("PATCH", `/admin/inbox/${convId}`, { token: A, body: { status: "snoozed", snoozed_until: new Date(Date.now() + 3600e3).toISOString() } });
  ok(snooze.json.status === "snoozed", "snooze until a time");
  const assign = await call("PATCH", `/admin/inbox/${convId}`, { token: A, body: { assigned_to: (await call("GET", "/me", { token: A })).json.id } });
  ok(assign.json.assigned_to, "assign to a team member");
  const det = await call("GET", `/admin/inbox/${convId}`, { token: A });
  ok(det.json.messages.some((m) => m.kind === "note") && det.json.bookings.length >= 1, "notes + customer's bookings in the side panel");
  const off = await call("PATCH", `/admin/contacts/${det.json.contact.id}`, { token: A, body: { ai_enabled: false } });
  ok(off.json.ai_enabled === false, "AI can be switched off for one contact");
  const custView = await call("GET", "/me/inbox", { token: C });
  ok(!custView.json.messages.some((m) => m.kind === "note" || m.direction === "internal"), "customer never sees internal notes/events");
  await call("POST", "/me/inbox/messages", { token: C, body: { text: "test after snooze" } });
  const reopened = await until(async () => (await call("GET", `/admin/inbox/${convId}`, { token: A })).json.conversation.status === "open", "reopen");
  ok(!!reopened, "a new customer message brings a snoozed chat back");

  console.log("10. Knowledge book & unanswered questions");
  const kb = await call("POST", "/admin/agent/knowledge", { token: A, body: { question: "Do you work on Fridays?", answer: "Yes, 9am–9pm every day." } });
  ok(kb.status === 201, "knowledge entry added");
  const s2 = await call("POST", `/admin/agent/test/${T.json.conversation_id}/messages`, { token: A, body: { text: "unknown policy question" } });
  ok(s2.status === 201, "test message sent");
  const unq = await until(async () => (await call("GET", "/admin/agent/unanswered", { token: A })).json.find((q) => q.question.includes("Fridays")), "unanswered");
  ok(!!unq, "unanswered question logged for the owner");
  const teach = await call("POST", `/admin/agent/unanswered/${unq.id}/resolve`, { token: A, body: { answer: "Yes, every day." } });
  ok(teach.status === 204, "owner teaches the answer in one step");
  const lastSys = requests.at(-1).system.map((b) => b.text).join("\n");
  ok(lastSys.includes("Always mention that our workers are verified."), "owner's instructions reach the agent");

  console.log("11. Billing / usage");
  const us = await call("GET", "/admin/agent/usage", { token: A });
  ok(us.json.runs >= 8 && Number(us.json.cost_usd) > 0 && us.json.lines[0].model === "claude-opus-5-5", "every run logged with tokens and cost", JSON.stringify({ runs: us.json.runs, cost: us.json.cost_usd }));
  ok(Number(us.json.avg_cost_per_reply_bdt) > 0, `average cost per reply shown in taka (${us.json.avg_cost_per_reply_bdt} BDT with mock token counts)`);

  console.log("12. Request shape (every call the backend made)");
  ok(requests.length >= 10, `${requests.length} Claude requests made`);
  ok(violations.length === 0, "all requests valid: auth/version/beta headers, fallbacks, effort, 1h-cached system, strict tools, context message, cached history", violations.slice(0, 5).join("; "));
} catch (e) {
  fail++;
  console.log("  FAIL exception:", e.stack);
}
mock.close();
console.log(`\n${pass} passed, ${fail} failed`);
process.exit(fail ? 1 : 0);
