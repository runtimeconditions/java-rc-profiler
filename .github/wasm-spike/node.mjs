// Runs every case through the module in Node and compares it with the JVM CLI's result.
import { createRequire } from "node:module";
import { readFileSync } from "node:fs";
const [module, casesFile] = process.argv.slice(2);
createRequire(import.meta.url)(module);
for (let i = 0; i < 600 && typeof globalThis.rcProfile !== "function"; i++) await new Promise((r) => setTimeout(r, 100));
const { cases } = JSON.parse(readFileSync(casesFile, "utf8"));
let failed = 0;
const lines = ["| case | Node |", "|---|---|"];
for (const c of cases) {
  const files = Object.fromEntries(Object.entries(c.files).map(([p, b]) => [p, Buffer.from(b, "base64").toString("latin1")]));
  const t = Date.now();
  const r = globalThis.rcProfile({ files, args: c.args });
  const same = r.code === c.expected.code && r.stdout === c.expected.stdout && r.stderr === c.expected.stderr;
  if (!same) { failed++; console.error(`--- ${c.name}\n${JSON.stringify({ expected: c.expected, got: r }, null, 1).slice(0, 3000)}`); }
  lines.push(`| ${c.name} | ${same ? "same" : "DIFFERENT"} (${Date.now() - t}ms) |`);
}
console.log(lines.join("\n"));
process.exit(failed ? 1 : 0);
