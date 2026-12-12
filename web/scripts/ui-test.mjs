// Drives the real web app as admin, customer and worker. Usage: node ui-test.mjs http://localhost:3000 <shotsDir>
import { chromium } from "playwright";

const BASE = process.argv[2] || "http://localhost:3000";
const SHOTS = process.argv[3] || ".";
const errors = [];
let step = 0;
const rnd = () => String(Math.floor(Math.random() * 1e7)).padStart(7, "0");
const log = (m) => console.log(`  ${++step}. ${m}`);

const browser = await chromium.launch();
async function ctx(name, mobile) {
  const c = await browser.newContext({
    viewport: mobile ? { width: 390, height: 844 } : { width: 1280, height: 860 },
    geolocation: { latitude: 23.811, longitude: 90.413 },
    permissions: ["geolocation"],
  });
  await c.addInitScript(() => localStorage.setItem("jsp_lang", "en"));
  const p = await c.newPage();
  p.on("console", (m) => m.type() === "error" && !m.text().includes("tile.openstreetmap") && errors.push(`[${name}] console: ${m.text()}`));
  p.on("pageerror", (e) => errors.push(`[${name}] pageerror: ${e.message}`));
  p.setDefaultTimeout(15000);
  return p;
}
const shot = (p, n) => p.screenshot({ path: `${SHOTS}/${n}.png`, fullPage: true });

async function login(p, phone, name) {
  await p.goto(BASE);
  await p.getByPlaceholder("01XXXXXXXXX").fill(phone);
  await p.getByRole("button", { name: "Send code" }).click();
  await p.getByText("Test mode").waitFor();
  await p.getByRole("button", { name: "Log in" }).click();
  if (name) {
    await p.getByText("Welcome!").waitFor();
    await p.getByLabel("Your name").fill(name);
    await p.getByRole("button", { name: "Continue" }).click();
  }
}

try {
  // ---------- Admin sets up ----------
  const admin = await ctx("admin", false);
  await login(admin, "01700000000");
  await admin.getByRole("heading", { name: "Dashboard" }).waitFor();
  log("admin logged in, dashboard visible");
  await shot(admin, "01-admin-dashboard");

  const tag = rnd().slice(0, 4);
  await admin.getByRole("link", { name: "Services" }).click();
  await admin.getByRole("button", { name: "Areas" }).click();
  await admin.getByLabel("Name (Bangla)").fill(`ওয়ার্ড ${tag}`);
  await admin.getByLabel("Name (English)").fill(`Ward ${tag}`);
  await admin.getByRole("button", { name: "+ Add area" }).click();
  await admin.getByText(`Ward ${tag}`).waitFor();
  log("admin added an area");

  await admin.getByRole("button", { name: "Services", exact: true }).click();
  await admin.getByRole("button", { name: "+ Add service" }).click();
  await admin.getByLabel("Name (Bangla)").fill(`প্লাম্বিং ${tag}`);
  await admin.getByLabel("Name (English)").fill(`Plumbing ${tag}`);
  await admin.getByLabel("Price type").selectOption("range");
  await admin.getByLabel("Min (৳)").fill("400");
  await admin.getByLabel("Max (৳)").fill("1000");
  await admin.getByLabel("Included, one per line (English)").fill("Leak check\nTap fixing");
  await admin.getByRole("button", { name: "Save" }).click();
  await admin.getByText(`Plumbing ${tag}`).waitFor();
  log("admin added a service with a price range");
  await shot(admin, "02-admin-services");

  const workerPhone = "0181" + rnd();
  await admin.getByRole("link", { name: "Workers" }).click();
  await admin.getByRole("link", { name: "+ Add worker" }).click();
  await admin.getByLabel("Mobile number (used to log in)").fill(workerPhone);
  await admin.getByLabel("Full name").fill(`Jamal ${tag}`);
  await admin.getByLabel("NID number").fill("1990" + rnd());
  await admin.getByLabel(`প্লাম্বিং ${tag}`).or(admin.getByLabel(`Plumbing ${tag}`)).check();
  await admin.getByRole("button", { name: "Register worker" }).click();
  await admin.getByText("Commission balance").waitFor();
  log("admin registered a worker with the plumbing skill");

  // ---------- Customer books ----------
  const cust = await ctx("customer", true);
  await login(cust, "0191" + rnd(), "Rahima");
  await cust.getByText("What do you need today?").waitFor();
  log("new customer signed up and sees the home page");
  await shot(cust, "03-customer-home");
  await cust.getByPlaceholder("Search: fan, plumber, cleaning…").fill(`Plumbing ${tag}`);
  await cust.getByRole("button", { name: "Search" }).click();
  await cust.getByRole("link", { name: new RegExp(`Plumbing ${tag}`) }).click();
  await cust.getByRole("link", { name: "Book now" }).click();
  await cust.getByLabel("Area").selectOption({ label: `Ward ${tag}` });
  await cust.locator(".map").click({ position: { x: 150, y: 120 } });
  await cust.getByLabel("Address (house, road, landmark)").fill("House 5, Road 2, near the school");
  await cust.getByLabel("Note for the worker (optional)").fill("Kitchen tap leaking");
  await shot(cust, "04-customer-book");
  await cust.getByRole("button", { name: "Confirm booking" }).click();
  await cust.getByText("We are finding a worker for you").waitFor();
  const bookingUrl = cust.url();
  log("customer booked: " + bookingUrl.split("/").pop());

  // ---------- Admin assigns ----------
  await admin.getByRole("link", { name: "Dashboard" }).click();
  await admin.getByRole("row", { name: new RegExp(`Plumbing ${tag}`) }).getByRole("link").click();
  await admin.getByText("Assign a worker").waitFor();
  await shot(admin, "05-admin-assign");
  await admin.getByRole("button", { name: "Assign", exact: true }).first().click();
  await admin.locator(".badge", { hasText: "Worker assigned" }).first().waitFor();
  log("admin assigned the worker");

  // ---------- Worker does the job ----------
  const worker = await ctx("worker", true);
  await login(worker, workerPhone);
  await worker.getByRole("link", { name: new RegExp(`Plumbing ${tag}`) }).click();
  log("worker sees and opens the job");
  await worker.getByRole("button", { name: /Start trip/ }).click();
  await worker.getByText(/Sharing your location|Starting location sharing/).waitFor();
  await worker.getByText("Sharing your location").waitFor({ timeout: 10000 });
  log("worker started the trip; location is being shared");
  await shot(worker, "06-worker-on-the-way");

  await cust.goto(bookingUrl);
  await cust.getByText("Live location").waitFor();
  await cust.locator(".leaflet-tooltip", { hasText: `Jamal ${tag}` }).waitFor({ timeout: 15000 });
  log("customer sees the worker on the live map");
  await shot(cust, "07-customer-tracking");

  await worker.getByRole("button", { name: /start work/ }).click();
  await worker.getByLabel("Cash collected (৳)").fill("700");
  await worker.getByRole("button", { name: /Complete job/ }).click();
  await worker.locator(".badge", { hasText: "Completed" }).first().waitFor();
  log("worker completed the job with ৳700 cash");
  await worker.getByRole("link", { name: "Earnings" }).click();
  await worker.getByText("৳70").first().waitFor();
  log("worker earnings show ৳70 commission due");
  await shot(worker, "08-worker-earnings");

  // ---------- Customer rates ----------
  await cust.goto(bookingUrl);
  await cust.getByText("Rate your worker").waitFor();
  await cust.getByRole("button", { name: "Submit rating" }).click();
  await cust.getByText("Thank you for your rating!").waitFor();
  log("customer rated the worker");
  await shot(cust, "09-customer-done");

  // ---------- Admin records the commission payment ----------
  await admin.getByRole("link", { name: "Workers" }).click();
  await admin.getByRole("link", { name: `Jamal ${tag}` }).click();
  await admin.getByLabel("Amount received (৳)").fill("70");
  await admin.getByLabel("Method").selectOption("bkash");
  await admin.getByRole("button", { name: "Record payment" }).click();
  await admin.locator(".stat", { hasText: "Due" }).getByText("৳0").waitFor();
  log("admin recorded the ৳70 payment; due is ৳0");
  await shot(admin, "10-admin-worker-paid");

  // ---------- Bangla ----------
  await cust.getByRole("button", { name: "বাংলা" }).click();
  await cust.getByText("অগ্রগতি").waitFor();
  log("language switch to Bangla works");
  await shot(cust, "11-customer-bangla");
} catch (e) {
  errors.push("FLOW FAILED at step " + (step + 1) + ": " + e.message.split("\n")[0]);
}

await browser.close();
console.log(errors.length ? "\nERRORS:\n" + errors.join("\n") : "\nUI flow passed with no console errors");
process.exit(errors.length ? 1 : 0);
