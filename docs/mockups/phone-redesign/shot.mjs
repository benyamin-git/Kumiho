import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.dirname(fileURLToPath(import.meta.url));
const htmlArg = process.argv[2] || "mockups.html";
const outArg = process.argv[3] || "shots";
const htmlPath = path.resolve(root, htmlArg);
const out = path.resolve(root, outArg);
fs.mkdirSync(out, { recursive: true });

const browser = await chromium.launch();
const context = await browser.newContext({
  viewport: { width: 1600, height: 1200 },
  deviceScaleFactor: 2,
});
const page = await context.newPage();

await page.goto(`file://${htmlPath}`, { waitUntil: "load" });
await page.evaluate(() => document.fonts.ready);

// Freeze animations and transitions so captures are deterministic.
await page.addStyleTag({
  content: "*, *::before, *::after { animation: none !important; transition: none !important; }",
});

const fonts = await page.evaluate(() => ({
  latin: document.fonts.check('14px "JetBrains Mono"'),
  persian: document.fonts.check('14px "Vazirmatn"'),
}));
if (!fonts.latin || !fonts.persian) {
  throw new Error(`Fonts missing: ${JSON.stringify(fonts)}`);
}

const screens = await page.locator("[data-screen]").evaluateAll((els) =>
  els.map((el, i) => ({
    id: el.getAttribute("data-screen") || `screen-${i + 1}`,
    width: Math.round(el.getBoundingClientRect().width),
    height: Math.round(el.getBoundingClientRect().height),
  })),
);

if (screens.length === 0) {
  throw new Error(`No [data-screen] elements found in ${htmlArg}`);
}

const generated = [];
for (const [i, screen] of screens.entries()) {
  const locator = page.locator(`[data-screen="${screen.id}"]`);
  await locator.scrollIntoViewIfNeeded();
  const name = /^\d{2,}-/.test(screen.id) ? screen.id : `${String(i + 1).padStart(2, "0")}-${screen.id}`;
  const file = path.join(out, `${name}.png`);
  await locator.screenshot({ path: file });
  generated.push(`${name}.png  ${screen.width}×${screen.height}  ${Math.round(fs.statSync(file).size / 1024)} KB`);
}

console.log(`Source: ${htmlArg}`);
console.log(`Fonts: JetBrains Mono ${fonts.latin ? "ok" : "MISSING"}, Vazirmatn ${fonts.persian ? "ok" : "MISSING"}`);
console.log(`Screens: ${screens.length}`);
for (const line of generated) console.log(`  ${path.relative(root, out)}/${line}`);

await browser.close();
