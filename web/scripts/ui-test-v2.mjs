// v2 UI checks: dev login, bottom nav + badge, booking with photo + previous address, new-job alert,
// home rent post -> admin approve -> browse/enquire, reports page.
import { chromium } from "playwright";
import fs from "node:fs";

const BASE = process.argv[2] || "http://localhost:3000";
const SHOTS = process.argv[3] || ".";
const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAIAAAD91JpzAAAAFklEQVR4nGP8z8DAwMDAxMDAwMDAAAANHQEDasKb6QAAAABJRU5ErkJggg==", "base64");
fs.writeFileSync(`${SHOTS}/photo.png`, PNG);
const errors = [];
let step = 0;
const log = (m) => console.log(`  ${++step}. ${m}`);
const browser = await chromium.launch();

async function as(role, mobile = true) {
  const c = await browser.newContext({
    viewport: mobile ? { width: 390, height: 844 } : { width: 1280, height: 900 },
    geolocation: { latitude: 24.0, longitude: 90.4 },
    permissions: ["geolocation"],
  });
  await c.addInitScript(() => localStorage.setItem("jsp_lang", "en"));
  const p = await c.newPage();
  p.on("pageerror", (e) => errors.push(`[${role}] pageerror: ${e.message}`));
  p.on("console", (m) => m.type() === "error" && !/openstreetmap|fonts\.g/.test(m.text()) && errors.push(`[${role}] console: ${m.text()}`));
  p.setDefaultTimeout(20000);
  await p.goto(BASE, { waitUntil: "domcontentloaded" });
  await p.getByRole("button", { name: role, exact: true }).click();
  return p;
}
const shot = (p, n) => p.screenshot({ path: `${SHOTS}/${n}.png`, fullPage: true });

try {
  const admin = await as("Admin", false);
  await admin.getByRole("heading", { name: "Dashboard" }).waitFor();
  log("dev login: admin");
  // make sure a service + area exist for the demo
  const services = await admin.evaluate(async () => {
    const t = JSON.parse(localStorage.getItem("jsp_tokens")).access_token;
    return (await fetch("/v1/admin/services", { headers: { authorization: `Bearer ${t}` } })).json();
  });
  if (!services.length) throw new Error("no services - run the API e2e first");

  const worker = await as("Worker");
  await worker.getByText(/You are (available|not available)/).waitFor();
  log("dev login: worker (bottom tab bar visible: " + (await worker.locator(".bottom-nav").isVisible()) + ")");

  const cust = await as("Customer");
  await cust.getByText("What do you need today?").waitFor();
  log("dev login: customer");

  // Book with a photo
  await cust.getByPlaceholder("Search: fan, plumber, cleaning…").fill("Fan");
  await cust.getByRole("button", { name: "Search" }).click();
  await cust.locator("a.item").first().click();
  await cust.getByRole("link", { name: "Book now" }).click();
  const chips = await cust.locator(".chip").count();
  if (chips) {
    await cust.locator(".chip").first().click();
    log(`previous-address chips offered (${chips}); one tap filled the address`);
  } else {
    await cust.getByLabel("Area").selectOption({ index: 1 });
    await cust.locator(".map").click({ position: { x: 150, y: 120 } });
    await cust.getByLabel("Address (house, road, landmark)").fill("House 9, Road 1");
  }
  await cust.locator('input[type="file"]').first().setInputFiles(`${SHOTS}/photo.png`);
  await cust.locator(".thumb img").first().waitFor();
  log("photo uploaded on the booking form");
  await shot(cust, "v2-01-book");
  await cust.getByRole("button", { name: "Confirm booking" }).click();
  await cust.getByText("Booking received!").waitFor();
  await cust.locator(".gallery img").first().waitFor();
  log("booking confirmed; photo shows on the booking; progress steps visible: " + (await cust.locator("ol.steps").isVisible()));
  const bookingUrl = cust.url();

  // Admin assigns the demo worker -> worker gets the new-job pop-up
  await admin.getByRole("link", { name: /Bookings/ }).first().click();
  await admin.locator("tbody tr").first().getByRole("link").click();
  const demoRow = admin.locator(".item", { hasText: "Demo Worker" });
  await demoRow.getByRole("button", { name: "Assign" }).click();
  await admin.locator(".badge", { hasText: "Worker assigned" }).first().waitFor();
  log("admin assigned the demo worker");
  await worker.locator(".toast").waitFor({ timeout: 25000 });
  log("worker got the new-job pop-up: " + (await worker.locator(".toast").innerText()));
  await shot(worker, "v2-02-worker-toast");
  await worker.locator(".toast").click();
  await worker.getByText("Next step 1/3").waitFor();
  log("worker job page shows step 1/3");
  await shot(worker, "v2-03-worker-job");

  // Customer: home shows active booking banner; alert badge
  await cust.getByRole("link", { name: /Home/ }).click();
  await cust.locator(".active-card").first().waitFor();
  await cust.waitForTimeout(500);
  const badge = await cust.locator(".bottom-nav .dot").count();
  log(`customer home shows the active booking card; alert badge shown: ${badge > 0}`);
  await shot(cust, "v2-04-customer-home");

  // Home rent: post with photo
  await cust.getByRole("link", { name: /Rent/ }).click();
  await cust.getByRole("link", { name: /List it free/ }).click();
  await cust.locator('input[type="file"]').first().setInputFiles(`${SHOTS}/photo.png`);
  await cust.locator(".thumb img").first().waitFor();
  await cust.getByLabel("Title").fill("Bright 3-bed flat, 4th floor");
  await cust.getByLabel("Bedrooms").fill("3");
  await cust.getByLabel("Monthly rent (৳)").fill("15000");
  await cust.getByLabel("Advance (৳)").fill("30000");
  await cust.getByLabel("Area").selectOption({ index: 1 });
  await cust.getByLabel("Address").fill("Road 7, near school");
  await cust.locator(".map").click({ position: { x: 160, y: 120 } });
  await shot(cust, "v2-05-rent-form");
  await cust.getByRole("button", { name: "Submit listing" }).click();
  await cust.getByText("Waiting for approval").first().waitFor();
  log("customer posted a rent listing (waiting for approval)");

  await admin.getByRole("link", { name: /Rentals/ }).click();
  await admin.locator(".item", { hasText: "Bright 3-bed flat" }).getByRole("button", { name: /Approve/ }).click();
  await admin.getByText("Nothing to review").waitFor();
  log("admin approved it");

  await cust.getByRole("link", { name: /Rent/ }).click();
  await cust.locator(".listing-card", { hasText: "Bright 3-bed flat" }).first().waitFor();
  log("listing is visible in Homes for rent");
  await shot(cust, "v2-06-rent-browse");

  // Reports
  await admin.getByRole("link", { name: /Reports/ }).click();
  await admin.locator(".chart svg").waitFor();
  await admin.getByText("Your commission").waitFor();
  log("reports page with chart and tables");
  await shot(admin, "v2-07-reports");
  await admin.getByRole("link", { name: /Dashboard/ }).click();
  await shot(admin, "v2-08-dashboard");
} catch (e) {
  errors.push("FLOW FAILED at step " + (step + 1) + ": " + e.message.split("\n")[0]);
}
await browser.close();
console.log(errors.length ? "\nERRORS:\n" + errors.join("\n") : "\nv2 UI flow passed with no errors");
process.exit(errors.length ? 1 : 0);
