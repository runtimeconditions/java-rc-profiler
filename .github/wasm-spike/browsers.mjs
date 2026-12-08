// Loads index.html in Chromium, Firefox and WebKit and prints one table of the results.
import { chromium, firefox, webkit } from "playwright";
const url = process.argv[2];
const table = {};
let failed = 0;
for (const [name, type] of [["Chromium", chromium], ["Firefox", firefox], ["WebKit", webkit]]) {
  const browser = await type.launch();
  try {
    const page = await browser.newPage();
    page.on("console", (m) => console.error(`[${name}] ${m.text()}`));
    page.on("pageerror", (e) => console.error(`[${name}] ${e}`));
    await page.goto(url);
    await page.waitForFunction(() => window.results, null, { timeout: 15 * 60 * 1000 });
    for (const r of await page.evaluate(() => window.results)) {
      (table[r.name] ??= {})[name] = r.same ? `same (${r.ms}ms)` : "DIFFERENT";
      if (!r.same) { failed++; console.error(`--- ${name}: ${r.name}\n${JSON.stringify(r.got).slice(0, 2000)}`); }
    }
    console.error(`${name} ${browser.version()}`);
  } catch (e) {
    failed++;
    (table["(loading)"] ??= {})[name] = "FAILED: " + String(e.message).split("\n")[0];
  } finally {
    await browser.close();
  }
}
console.log("| case | Chromium | Firefox | WebKit |\n|---|---|---|---|");
for (const [c, r] of Object.entries(table)) console.log(`| ${c} | ${r.Chromium ?? ""} | ${r.Firefox ?? ""} | ${r.WebKit ?? ""} |`);
process.exit(failed ? 1 : 0);
