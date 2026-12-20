import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.dirname(fileURLToPath(import.meta.url));
const base = fs.readFileSync(path.join(root, "base.css"), "utf8");
const parts = ["home", "locations", "logs-diagnostics", "settings"];

const styles = [];
const bodies = [];
for (const part of parts) {
  const file = path.join(root, "parts", `${part}.html`);
  if (!fs.existsSync(file)) {
    console.error(`Missing part: ${file}`);
    process.exit(1);
  }
  const html = fs.readFileSync(file, "utf8");
  const partStyles = [...html.matchAll(/<style[^>]*>([\s\S]*?)<\/style>/gi)].map((m) => m[1].trim());
  styles.push(`/* ---- part: ${part} ---- */\n` + partStyles.join("\n"));
  const body = html.match(/<body[^>]*>([\s\S]*)<\/body>/i);
  if (!body) {
    console.error(`No <body> in ${file}`);
    process.exit(1);
  }
  const content = body[1].replace(/<script[\s\S]*?<\/script>/gi, "").trim();
  bodies.push(`<!-- ===== ${part} ===== -->\n${content}`);
}

const out = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Kumiho phone redesign — round 2 mockups (ClyTrade reference, current shell)</title>
<style>
${base.trim()}

${styles.join("\n\n")}
</style>
</head>
<body>
${bodies.join("\n\n")}
</body>
</html>
`;

fs.writeFileSync(path.join(root, "mockups.html"), out);
console.log(`Wrote mockups.html (${(out.length / 1024).toFixed(0)} KB)`);
