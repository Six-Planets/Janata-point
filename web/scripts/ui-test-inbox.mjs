// Browser test of the chat module (customer chat, team inbox, agent page) with a mock Claude on :9999.
import { chromium } from "playwright";
import http from "node:http";

const BASE = process.argv[2] || "http://localhost:5173";
const SHOTS = process.argv[3] || ".";
const errors = [];
let step = 0;
const log = (m) => console.log(`  ${++step}. ${m}`);
const textOf = (c) => (typeof c === "string" ? c : (c || []).filter((b) => b.type === "text").map((b) => b.text).join("\n"));

// mock Claude
let n = 0;
const rep = (content, stop = "end_turn") => ({ id: "m" + ++n, type: "message", role: "assistant", model: "claude-opus-5-5", content, stop_reason: stop, usage: { input_tokens: 800, output_tokens: 90, cache_read_input_tokens: 5000, cache_creation_input_tokens: 0 } });
const mock = http.createServer((req, res) => {
  let b = "";
  req.on("data", (c) => (b += c));
  req.on("end", () => {
    const j = JSON.parse(b);
    const sys = j.system.map((x) => x.text).join("\n");
    const sid = sys.match(/service_id ([0-9a-f-]{36})/)?.[1];
    const last = j.messages.at(-1);
    let out;
    if (j.tool_choice?.type === "none") out = rep([{ type: "text", text: "• গ্রাহক ফ্যান মেরামতের খোঁজ নিচ্ছেন\n• এখনো বুকিং হয়নি\n• পরের ধাপ: এলাকা ও ঠিকানা জানা" }]);
    else if (Array.isArray(last.content) && last.content.some((x) => x.type === "tool_result")) out = rep([{ type: "text", text: "কোনটি আপনার দরকার, জানালে আমি বুক করে দিতে পারি 😊" }]);
    else {
      const u = j.messages.filter((m) => m.role === "user").map((m) => textOf(m.content)).at(-1) || "";
      if (u.includes("এটি নিতে চাই")) out = rep([{ type: "tool_use", id: "t" + ++n, name: "send_choices", input: { question: "কখন আসলে সুবিধা হবে?", options: ["যত দ্রুত সম্ভব", "আজ বিকেলে", "আগামীকাল"] } }], "tool_use");
      else if (u.includes("ফ্যান")) out = rep([{ type: "tool_use", id: "t" + ++n, name: "show_services", input: { service_ids: [sid], intro_text: "আপনার জন্য এই সেবাটি:" } }], "tool_use");
      else out = rep([{ type: "text", text: "ওয়ালাইকুম আসসালাম! জনতা সার্ভিস পয়েন্টে স্বাগতম। কীভাবে সাহায্য করতে পারি?" }]);
    }
    res.writeHead(200, { "content-type": "application/json" }).end(JSON.stringify(out));
  });
});
await new Promise((r) => mock.listen(9999, "0.0.0.0", r));

const browser = await chromium.launch();
async function as(role, mobile) {
  const c = await browser.newContext({ viewport: mobile ? { width: 390, height: 844 } : { width: 1440, height: 900 } });
  await c.addInitScript(() => localStorage.setItem("jsp_lang", "en"));
  const p = await c.newPage();
  p.on("pageerror", (e) => errors.push(`[${role}] ${e.message}`));
  p.on("console", (m) => m.type() === "error" && !/openstreetmap|fonts\.g/.test(m.text()) && errors.push(`[${role}] console: ${m.text()}`));
  p.setDefaultTimeout(20000);
  await p.goto(BASE, { waitUntil: "domcontentloaded" });
  await p.getByRole("button", { name: role, exact: true }).click();
  return p;
}
const shot = (p, name) => p.screenshot({ path: `${SHOTS}/${name}.png` });

try {
  const admin = await as("Admin", false);
  await admin.getByRole("heading", { name: "Dashboard" }).waitFor();
  // make sure the agent starts in practice mode for this run
  await admin.evaluate(async () => {
    const t = JSON.parse(localStorage.getItem("jsp_tokens")).access_token;
    const h = { authorization: `Bearer ${t}`, "content-type": "application/json" };
    await fetch("/v1/admin/agent/settings", { method: "PATCH", headers: h, body: JSON.stringify({ practice_mode: true }) });
    // Reset the demo customer (earlier API tests switch their AI off / hand them to the team).
    const l = await (await fetch("/v1/admin/inbox?status=all&q=Demo%20Customer", { headers: h })).json();
    for (const c of l.data) {
      await fetch(`/v1/admin/inbox/${c.id}/handler`, { method: "POST", headers: h, body: JSON.stringify({ handler: "ai" }) });
      await fetch(`/v1/admin/contacts/${c.contact_id}`, { method: "PATCH", headers: h, body: JSON.stringify({ ai_enabled: true }) });
      await fetch(`/v1/admin/inbox/${c.id}`, { method: "PATCH", headers: h, body: JSON.stringify({ status: "open", needs_human: false }) });
    }
  });
  await admin.getByRole("link", { name: /AI agent/ }).click();
  await admin.getByText("Practice mode is ON.").waitFor();
  log("Agent page: setup shows practice mode ON");
  await shot(admin, "chat-01-agent-setup");

  await admin.getByRole("button", { name: "Test chat" }).click();
  await admin.getByPlaceholder("Write as a customer…").fill("আমার ফ্যান ঠিক করতে চাই");
  await admin.getByRole("button", { name: "Send" }).click();
  await admin.locator(".svc-card").first().waitFor();
  log("Test chat: AI answered with a service card");
  await admin.locator(".svc-card").first().getByRole("button", { name: "I want this" }).click();
  await admin.locator(".bubble.choices .chip").first().waitFor();
  log("Tapping 'I want this' → AI sends tap-to-answer choices");
  await shot(admin, "chat-02-test-chat");

  await admin.getByRole("button", { name: "Setup" }).click();
  await admin.getByText("AI agent on").waitFor();
  await admin.locator("label", { hasText: "Practice mode" }).locator("input").uncheck();
  await admin.getByText("LIVE — answering customers.").waitFor();
  log("Practice mode switched off → LIVE");

  const cust = await as("Customer", true);
  await cust.getByRole("link", { name: /Chat/ }).click();
  await cust.getByPlaceholder("Write a message…").waitFor();
  await cust.getByPlaceholder("Write a message…").fill("আসসালামু আলাইকুম");
  await cust.getByRole("button", { name: "Send" }).click();
  await cust.locator(".bubble.ai").filter({ hasText: "ওয়ালাইকুম আসসালাম" }).first().waitFor();
  log("Customer chat: AI greets back");
  await cust.getByPlaceholder("Write a message…").fill("ফ্যান নষ্ট");
  await cust.getByRole("button", { name: "Send" }).click();
  await cust.locator(".svc-card").first().waitFor();
  log("Customer sees service cards with a button");
  await shot(cust, "chat-03-customer");

  await admin.locator("nav.tabs").getByRole("link", { name: /Inbox/ }).click();
  await admin.locator(".conv", { hasText: "Demo Customer" }).first().click();
  await admin.getByText("AI is answering this chat.").waitFor();
  log("Team inbox: conversation open with the customer panel");
  await admin.getByRole("button", { name: /Summary/ }).click();
  await admin.locator(".assist-box").getByText("পরের ধাপ").waitFor();
  log("AI helper summary shown to the team");
  await admin.getByRole("button", { name: /Take over/ }).click();
  await admin.getByText("The team is handling this chat").waitFor();
  await admin.getByPlaceholder("Reply…").fill("আমি রাকিব, আপনাকে সাহায্য করছি।");
  await admin.getByRole("button", { name: "Send" }).click();
  await admin.locator(".bubble.staff").filter({ hasText: "রাকিব" }).waitFor();
  log("Team member took over and replied");
  await shot(admin, "chat-04-inbox");
  await cust.locator(".bubble").filter({ hasText: "রাকিব" }).waitFor({ timeout: 10000 });
  log("Customer sees the team's reply in the same chat");
  await admin.getByRole("button", { name: /Give back to AI/ }).click();
  await admin.getByText("AI is answering this chat.").waitFor();
  log("Handed back to the AI");
  await admin.getByRole("button", { name: "Cost & stats" }).click().catch(async () => {
    await admin.getByRole("link", { name: /AI agent/ }).click();
    await admin.getByRole("button", { name: "Cost & stats" }).click();
  });
  await admin.getByText("Avg per AI reply").waitFor();
  log("Cost page lists every AI run");
  await shot(admin, "chat-05-usage");
} catch (e) {
  errors.push("FLOW FAILED at step " + (step + 1) + ": " + e.message.split("\n")[0]);
}
await browser.close();
mock.close();
console.log(errors.length ? "\nERRORS:\n" + errors.join("\n") : "\nChat UI flow passed with no errors");
process.exit(errors.length ? 1 : 0);
