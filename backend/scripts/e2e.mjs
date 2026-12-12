// End-to-end smoke test for the Janata Service Point API.
// Usage: node e2e.mjs <baseUrl> <backendDir>
import { execSync } from "node:child_process";

const BASE = (process.argv[2] || "http://localhost:8088") + "/v1";
const DIR = process.argv[3];
let pass = 0, fail = 0;
const ok = (cond, label, extra = "") => {
  if (cond) { pass++; console.log("  PASS", label); }
  else { fail++; console.log("  FAIL", label, extra); }
};

async function call(method, path, { token, body, lang } = {}) {
  const headers = { "content-type": "application/json" };
  if (token) headers.authorization = `Bearer ${token}`;
  if (lang) headers["accept-language"] = lang;
  const r = await fetch(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  const text = await r.text();
  let json; try { json = text ? JSON.parse(text) : null; } catch { json = text; }
  return { status: r.status, json };
}

function latestOtp(phone) {
  const logs = execSync("docker compose logs api --no-color --tail 200", { cwd: DIR }).toString();
  const lines = logs.split("\n").filter(l => l.includes(phone) && l.includes("code:"));
  const m = lines.at(-1)?.match(/code: (\d{6})/);
  if (!m) throw new Error("OTP not found in logs for " + phone);
  return m[1];
}

async function login(local) {
  const phone = "+88" + local;
  const r1 = await call("POST", "/auth/otp/request", { body: { phone: local } });
  if (r1.status !== 204 && r1.status !== 200) throw new Error(`otp request ${r1.status} ${JSON.stringify(r1.json)}`);
  // With SMS_PROVIDER=log the API returns the code; otherwise read it from the log.
  let code = r1.json?.dev_code;
  if (!code) { await new Promise(r => setTimeout(r, 300)); code = latestOtp(phone); }
  const r2 = await call("POST", "/auth/otp/verify", { body: { phone: local, code } });
  if (r2.status !== 200) throw new Error(`otp verify ${r2.status} ${JSON.stringify(r2.json)}`);
  return r2.json;
}

const rnd = () => String(Math.floor(Math.random() * 1e8)).padStart(8, "0");

console.log("1. Auth");
const wrong = await call("POST", "/auth/otp/request", { body: { phone: "12345" } });
ok(wrong.status === 400 && wrong.json.error.code === "INVALID_PHONE", "invalid phone rejected");
const admin = await login("01700000000");
ok(admin.user.role === "admin", "admin logs in with OTP");
const A = admin.access_token;
const refreshed = await call("POST", "/auth/refresh", { body: { refresh_token: admin.refresh_token } });
ok(refreshed.status === 200, "refresh token works");
const reused = await call("POST", "/auth/refresh", { body: { refresh_token: admin.refresh_token } });
ok(reused.status === 401, "old refresh token is revoked after rotation");

console.log("2. Catalog setup (admin)");
const area = await call("POST", "/admin/areas", { token: A, body: { name_bn: "ওয়ার্ড ১", name_en: "Ward 1" } });
ok(area.status === 201, "create area", JSON.stringify(area.json));
const cats = await call("GET", "/admin/categories", { token: A });
const repair = cats.json.find(c => c.slug === "home-repair");
ok(!!repair && repair.commission_value === "10.00", "seeded category with 10% commission", JSON.stringify(cats.json));
const badSvc = await call("POST", "/admin/services", { token: A, body: { category_id: repair.id, name_bn: "x", name_en: "x", price_type: "range", price_min: "500", price_max: "100" } });
ok(badSvc.status === 400, "range with max < min rejected");
const svc = await call("POST", "/admin/services", { token: A, body: {
  category_id: repair.id, name_bn: "ফ্যান মেরামত", name_en: "Fan Repair",
  description_en: "Ceiling and table fans", description_bn: "সিলিং ও টেবিল ফ্যান",
  included_en: ["Inspection", "Minor wiring"], included_bn: ["পরীক্ষা", "ছোট ওয়্যারিং"],
  price_type: "range", price_min: "300", price_max: "800", price_unit_en: "per visit", price_unit_bn: "প্রতি ভিজিট" } });
ok(svc.status === 201, "create service", JSON.stringify(svc.json));
const pubBn = await call("GET", `/services/${svc.json.id}`);
const pubEn = await call("GET", `/services/${svc.json.id}`, { lang: "en" });
ok(pubBn.json.name === "ফ্যান মেরামত" && pubEn.json.name === "Fan Repair", "catalog returns Bangla by default, English on request");
const search = await call("GET", "/services?q=fan", { lang: "en" });
ok(search.json.total >= 1, "search services");

console.log("3. Worker registration (admin)");
const workerPhone = "0181" + rnd().slice(1);
const worker = await call("POST", "/admin/workers", { token: A, body: {
  phone: workerPhone, name: "Karim", nid_number: "19" + rnd(), home_area_id: area.json.id, service_ids: [svc.json.id] } });
ok(worker.status === 201 && worker.json.service_ids.length === 1, "create worker with skill", JSON.stringify(worker.json));
const dup = await call("POST", "/admin/workers", { token: A, body: { phone: workerPhone, name: "Dup" } });
ok(dup.status === 409, "same phone cannot be registered twice");

console.log("4. Customer books");
const cust = await login("0191" + rnd().slice(1));
ok(cust.user.role === "customer" && cust.is_new, "new phone becomes a customer");
const C = cust.access_token;
await call("PATCH", "/me", { token: C, body: { name: "Rahim", language: "en" } });
const forbidden = await call("GET", "/admin/workers", { token: C });
ok(forbidden.status === 403, "customer cannot use admin endpoints");
const booking = await call("POST", "/bookings", { token: C, lang: "en", body: {
  service_id: svc.json.id, area_id: area.json.id, address: "House 12, Road 3",
  location: { lat: 24.0, lng: 90.4 }, note: "Fan makes noise" } });
ok(booking.status === 201 && booking.json.status === "requested" && /^JSP-\d+$/.test(booking.json.code), "booking created with code", JSON.stringify(booking.json));
ok(booking.json.commission_amount === undefined, "customer does not see commission");
const B = booking.json.id;
const adminNotes = await call("GET", "/notifications", { token: A });
ok(adminNotes.json.data.some(n => n.data.booking_id === B), "admin notified of new booking");

console.log("5. Admin assigns");
const sugg = await call("GET", `/admin/bookings/${B}/suggested-workers`, { token: A });
ok(sugg.json.some(w => w.id === worker.json.id), "worker appears in suggestions");
const assigned = await call("POST", `/admin/bookings/${B}/assign`, { token: A, body: { worker_id: worker.json.id } });
ok(assigned.status === 200 && assigned.json.status === "assigned", "assign worker", JSON.stringify(assigned.json));
const custView = await call("GET", `/bookings/${B}`, { token: C });
ok(custView.json.worker?.phone?.startsWith("+880"), "customer sees worker phone while job is active");

console.log("6. Worker does the job");
const wk = await login(workerPhone);
ok(wk.user.role === "worker", "worker logs in");
const W = wk.access_token;
const jobs = await call("GET", "/worker/jobs?status=active", { token: W });
ok(jobs.json.total === 1, "worker sees the assigned job");
const early = await call("POST", "/worker/location", { token: W, body: { lat: 24.01, lng: 90.41 } });
ok(early.status === 409, "no location sharing before the trip starts");
const skip = await call("POST", `/worker/jobs/${B}/status`, { token: W, body: { to: "in_progress" } });
ok(skip.status === 409, "worker cannot skip on_the_way");
const otw = await call("POST", `/worker/jobs/${B}/status`, { token: W, body: { to: "on_the_way" } });
ok(otw.status === 200 && otw.json.status === "on_the_way", "on the way");
const lateCancel = await call("POST", `/bookings/${B}/cancel`, { token: C, body: { reason: "changed mind" } });
ok(lateCancel.status === 409 && lateCancel.json.error.code === "CANCEL_NOT_ALLOWED", "customer cannot cancel once worker is on the way");
const loc = await call("POST", "/worker/location", { token: W, body: { lat: 24.01, lng: 90.41, accuracy_m: 8 } });
ok(loc.status === 204, "worker shares location");
const track = await call("GET", `/bookings/${B}/tracking`, { token: C });
ok(track.json.worker_location?.lat === 24.01, "customer tracks worker live", JSON.stringify(track.json));
await call("POST", `/worker/jobs/${B}/status`, { token: W, body: { to: "in_progress" } });
const tooHigh = await call("POST", `/worker/jobs/${B}/complete`, { token: W, body: { final_amount: "900" } });
ok(tooHigh.status === 400 && tooHigh.json.error.code === "AMOUNT_OUT_OF_RANGE", "amount outside 300-800 rejected");
const done = await call("POST", `/worker/jobs/${B}/complete`, { token: W, body: { final_amount: "500" } });
ok(done.status === 200 && done.json.status === "completed" && done.json.commission_amount === "50.00", "complete with ৳500 -> ৳50 commission", JSON.stringify(done.json));

console.log("7. Review, complaint, money");
const rev = await call("POST", `/bookings/${B}/review`, { token: C, body: { rating: 5, comment: "Great" } });
ok(rev.status === 201, "customer rates worker");
const rev2 = await call("POST", `/bookings/${B}/review`, { token: C, body: { rating: 4 } });
ok(rev2.status === 409, "only one review per booking");
const w2 = await call("GET", `/admin/workers/${worker.json.id}`, { token: A });
ok(w2.json.avg_rating === "5.00" && w2.json.completed_jobs === 1, "worker rating and job count updated");
const earn = await call("GET", "/worker/earnings", { token: W });
ok(earn.json.due === "50.00" && earn.json.gross_collected === "500.00", "worker owes ৳50", JSON.stringify(earn.json));
const settle = await call("POST", `/admin/workers/${worker.json.id}/settlements`, { token: A, body: { amount: "50", method: "bkash", reference: "TX123" } });
ok(settle.status === 201 && settle.json.due === "0.00", "settlement clears the due", JSON.stringify(settle.json));
const comp = await call("POST", `/bookings/${B}/complaints`, { token: C, body: { type: "late", description: "Came 1 hour late" } });
ok(comp.status === 201, "customer raises complaint");
const resolved = await call("PATCH", `/admin/complaints/${comp.json.id}`, { token: A, body: { status: "resolved", resolution_note: "Warned the worker" } });
ok(resolved.status === 200 && resolved.json.status === "resolved", "admin resolves complaint");
const fix = await call("PATCH", `/admin/bookings/${B}/payment`, { token: A, body: { final_amount: "600" } });
ok(fix.json.commission_amount === "60.00" && fix.json.audit.length >= 2, "admin corrects amount, commission recalculated, audited", JSON.stringify(fix.json.audit));

console.log("8. Access control");
const other = await login("0171" + rnd().slice(1));
const peek = await call("GET", `/bookings/${B}`, { token: other.access_token });
ok(peek.status === 404, "another customer cannot see this booking");
const noTok = await call("GET", "/bookings");
ok(noTok.status === 401, "no token -> 401");
const custNotes = await call("GET", "/notifications", { token: C });
ok(custNotes.json.data.length >= 4 && custNotes.json.data[0].title.match(/[A-Za-z]/), "customer got notifications in English", JSON.stringify(custNotes.json.data.map(n => n.title)));

console.log("9. Photos");
// 2x2 red PNG
const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAIAAAD91JpzAAAAFklEQVR4nGP8z8DAwMDAxMDAwMDAAAANHQEDasKb6QAAAABJRU5ErkJggg==", "base64");
async function upload(token, bytes, type, name) {
  const fd = new FormData();
  fd.append("file", new Blob([bytes], { type }), name);
  const r = await fetch(BASE + "/uploads", { method: "POST", headers: { authorization: `Bearer ${token}` }, body: fd });
  return { status: r.status, json: await r.json().catch(() => null) };
}
const up = await upload(C, PNG, "image/png", "a.png");
ok(up.status === 201 && /^\/v1\/files\/[0-9a-f-]+\.jpg$/.test(up.json.url), "upload PNG -> stored as JPEG", JSON.stringify(up));
const img = await fetch(BASE.replace(/\/v1$/, "") + up.json.url);
ok(img.status === 200 && img.headers.get("content-type") === "image/jpeg", "uploaded photo is served");
const bad = await upload(C, Buffer.from("not an image"), "image/png", "x.png");
ok(bad.status === 400, "non-image upload rejected", JSON.stringify(bad));
const noAuth = await fetch(BASE + "/uploads", { method: "POST", body: new FormData() });
ok(noAuth.status === 401, "upload needs login");

console.log("10. Home rent");
const listingBody = {
  title: "2-bed flat near market", property_type: "flat", tenant_type: "family", bedrooms: 2, bathrooms: 1,
  rent_amount: "12000", advance_amount: "24000", available_from: "2027-01-01", area_id: area.json.id,
  address: "Road 4", location: { lat: 24.0, lng: 90.4 }, description: "3rd floor, gas, lift", photo_urls: [up.json.url],
};
const lst = await call("POST", "/rentals", { token: C, body: listingBody });
ok(lst.status === 201 && lst.json.status === "pending" && lst.json.photos.length === 1, "customer posts a listing (pending)", JSON.stringify(lst.json));
const L = lst.json.id;
const hidden = await call("GET", `/rentals/${L}`, { token: other.access_token });
ok(hidden.status === 404, "pending listing is not public");
const pend = await call("GET", "/admin/rentals?status=pending", { token: A });
ok(pend.json.data.some((x) => x.id === L), "admin sees it in the review queue");
const noReason = await call("POST", `/admin/rentals/${L}/reject`, { token: A, body: {} });
ok(noReason.status === 400, "reject needs a reason");
const appr = await call("POST", `/admin/rentals/${L}/approve`, { token: A });
ok(appr.json.status === "approved", "admin approves");
const browse = await call("GET", `/rentals?tenant_type=family&max_rent=15000&bedrooms=2`);
ok(browse.json.data.some((x) => x.id === L), "approved listing shows in filtered browse");
const tooCheap = await call("GET", `/rentals?max_rent=5000`);
ok(!tooCheap.json.data.some((x) => x.id === L), "rent filter excludes it");
const pub = await call("GET", `/rentals/${L}`, { token: other.access_token });
ok(pub.status === 200 && pub.json.contact_phone === null, "phone hidden before enquiry");
const enq = await call("POST", `/rentals/${L}/enquiries`, { token: other.access_token, body: { message: "Can I visit Friday?" } });
ok(enq.status === 201 && enq.json.contact_phone?.startsWith("+880"), "enquiry reveals owner phone");
const enqs = await call("GET", `/me/rentals/${L}/enquiries`, { token: C });
ok(enqs.json.length === 1 && enqs.json[0].message === "Can I visit Friday?", "owner sees the enquiry");
const ownEnq = await call("POST", `/rentals/${L}/enquiries`, { token: C, body: {} });
ok(ownEnq.status === 400, "owner cannot enquire on own listing");
const edited = await call("PATCH", `/me/rentals/${L}`, { token: C, body: { ...listingBody, rent_amount: "11000" } });
ok(edited.json.status === "pending" && edited.json.rent_amount === "11000.00", "edit sends it back to pending");
const rej = await call("POST", `/admin/rentals/${L}/reject`, { token: A, body: { reason: "Add a kitchen photo" } });
ok(rej.json.status === "rejected" && rej.json.rejection_reason === "Add a kitchen photo", "admin rejects with reason");
await call("PATCH", `/me/rentals/${L}`, { token: C, body: listingBody });
await call("POST", `/admin/rentals/${L}/approve`, { token: A });
const rented = await call("POST", `/me/rentals/${L}/mark-rented`, { token: C });
ok(rented.json.status === "rented", "owner marks it rented");
const notEditable = await call("PATCH", `/me/rentals/${L}`, { token: C, body: listingBody });
ok(notEditable.status === 409, "rented listing cannot be edited");

console.log("11. Reports & alerts");
const sum = await call("GET", "/admin/reports/summary", { token: A });
ok(sum.status === 200 && sum.json.completed >= 1 && Number(sum.json.commission) >= 60, "summary report", JSON.stringify(sum.json));
const daily = await call("GET", "/admin/reports/daily", { token: A });
ok(Array.isArray(daily.json) && daily.json.length === 30, "daily report covers 30 days");
const svcRep = await call("GET", "/admin/reports/services", { token: A });
ok(svcRep.json.some((r) => r.service_id === svc.json.id && r.completed >= 1), "services report");
const wRep = await call("GET", "/admin/reports/workers", { token: A });
ok(wRep.json.some((r) => r.worker_id === worker.json.id && r.jobs_completed === 1), "workers report");
const csvR = await fetch(BASE + "/admin/reports/services.csv", { headers: { authorization: `Bearer ${A}` } });
const csvText = await csvR.text();
ok(csvR.headers.get("content-type")?.startsWith("text/csv") && csvText.includes("service_id,service,bookings"), "CSV download", csvText.slice(0, 80));
const custRep = await call("GET", "/admin/reports/summary", { token: C });
ok(custRep.status === 403, "customers cannot see reports");
const unread = await call("GET", "/notifications/unread-count", { token: C });
ok(typeof unread.json.count === "number" && unread.json.count > 0, "unread alert count");

console.log(`\n${pass} passed, ${fail} failed`);
process.exit(fail ? 1 : 0);
