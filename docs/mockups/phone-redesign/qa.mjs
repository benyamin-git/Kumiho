import { chromium } from "playwright";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.dirname(fileURLToPath(import.meta.url));
const htmlArg = process.argv[2] || "mockups.html";
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1600, height: 1200 } });
await page.goto(`file://${path.resolve(root, htmlArg)}`, { waitUntil: "load" });
await page.evaluate(() => document.fonts.ready);

const report = await page.evaluate(() => {
  const out = [];
  const ids = new Map();
  for (const el of document.querySelectorAll("[id]")) {
    const id = el.id;
    if (ids.has(id)) {
      out.push({ id: "(document)", issues: [`duplicate id #${id}`] });
    }
    ids.set(id, true);
  }
  for (const screen of document.querySelectorAll("[data-screen]")) {
    const id = screen.getAttribute("data-screen");
    const sr = screen.getBoundingClientRect();
    const issues = [];
    if (!screen.matches(".screen.frame-android")) issues.push("missing .screen.frame-android");
    if (!screen.querySelector(":scope > .field .field-pool")) issues.push("missing field pool");
    if (!screen.querySelector(":scope > .field .field-vignette")) issues.push("missing field vignette");
    if (!screen.querySelector(":scope > .field .field-noise")) issues.push("missing field noise");
    if (!screen.querySelector(":scope > .chrome-stack")) issues.push("missing chrome-stack");
    // Horizontal overflow / clipping out of screen bounds.
    for (const el of screen.querySelectorAll("*")) {
      const cs = getComputedStyle(el);
      if (cs.display === "none" || cs.visibility === "hidden") continue;
      const r = el.getBoundingClientRect();
      if (r.width === 0 && r.height === 0) continue;
      if (el.closest(".field") || el.matches(".field, .field-pool, .field-vignette, .field-noise")) continue;
      if (r.right > sr.right + 1.5 || r.left < sr.left - 1.5) {
        issues.push(`H-overflow ${el.tagName.toLowerCase()}.${String(el.className).split(" ").slice(0, 2).join(".")} left=${(r.left - sr.left).toFixed(0)} right=${(r.right - sr.right).toFixed(0)}`);
      }
      if (r.bottom > sr.bottom + 1.5) {
        issues.push(`V-overflow ${el.tagName.toLowerCase()}.${String(el.className).split(" ").slice(0, 2).join(".")} bottom=+${(r.bottom - sr.bottom).toFixed(0)}`);
      }
      if (el.children.length === 0 && el.textContent.trim().length > 0) {
        if (el.scrollWidth > el.clientWidth + 2 && cs.overflowX !== "visible" && cs.textOverflow !== "ellipsis") {
          issues.push(`text-clip ${el.tagName.toLowerCase()}.${String(el.className).split(" ").slice(0, 2).join(".")} "${el.textContent.trim().slice(0, 28)}"`);
        }
      }
    }
    const uniq = [...new Set(issues)].slice(0, 12);
    out.push({ id, issues: uniq });
  }
  return out;
});

let bad = 0;
for (const r of report) {
  if (r.issues.length) {
    bad += r.issues.filter((i) => !i.startsWith("(document)")).length ? 1 : 0;
    console.log(`\n[${r.id}]`);
    for (const i of r.issues) console.log("  " + i);
  }
}
console.log(`\nChecked ${report.length} entries; ${bad} screens with geometry notes.`);
await browser.close();
