// Seeds wrangler's local KV (.wrangler/state, gitignored) for `npm run dev:wrangler`.
// - "catalog": server/catalog-worker/data/rules.json (single source of truth; no rules.json in APK),
//   enriched with signed A2UI card face & detail templates. With --bump, version + 1 and
//   updatedOn = "<today>-local". The prepared copy goes to ../../tmp/, never committed.
// - "revocations": an empty status list, so local attestation doesn't depend on reaching Google.
// Usage: node scripts/seed-local.ts [--bump]

import { execFileSync } from "node:child_process";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { attachDefaultA2ui } from "../src/a2ui.ts";
import { validateCatalog } from "../src/catalog.ts";

const here = new URL("..", import.meta.url);
const canonical = new URL("data/rules.json", here);
const tmpDir = new URL("../../tmp/", here);
mkdirSync(tmpDir, { recursive: true });

const sourcePath = process.env.CATALOG_FILE ?? fileURLToPath(canonical);
const raw = JSON.parse(readFileSync(sourcePath, "utf8")) as Record<string, unknown>;
const enriched = attachDefaultA2ui(raw) as Record<string, unknown> & { version: number; updatedOn: string };
if (process.argv.includes("--bump")) {
  enriched.version += 1;
  enriched.updatedOn = new Date().toISOString().slice(0, 10) + "-local";
}
const json = JSON.stringify(enriched, null, 2);
validateCatalog(json);

const catalogPath = fileURLToPath(new URL("catalog-local.json", tmpDir));
writeFileSync(catalogPath, json);
console.log(`seeded catalogue: version ${enriched.version}, updatedOn ${enriched.updatedOn} -> ${catalogPath}`);

const revocationsPath = fileURLToPath(new URL("revocations-local.json", tmpDir));
writeFileSync(revocationsPath, JSON.stringify({ entries: {} }));

const wrangler = (...args: string[]) =>
  execFileSync("npx", ["wrangler", ...args], { cwd: here, stdio: "inherit", shell: process.platform === "win32" });
wrangler("kv", "key", "put", "catalog", "--binding", "STORE", "--local", "--path", catalogPath);
wrangler("kv", "key", "put", "revocations", "--binding", "STORE", "--local", "--path", revocationsPath);
