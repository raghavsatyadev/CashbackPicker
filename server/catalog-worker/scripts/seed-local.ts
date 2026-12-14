// Seeds wrangler's local KV (.wrangler/state, gitignored) for `npm run dev:wrangler`.
// - "catalog": server/catalog-worker/data/rules.json (single source of truth; no rules.json in APK),
//   enriched with signed A2UI card face & detail templates. With --bump, version + 1 and
//   updatedOn = "<today>-local". The prepared copy goes to ../../tmp/, never committed.
// - "revocations": an empty status list, so local attestation doesn't depend on reaching Google.
// - "rules_diff:<from>:<to>" + "rules_diff_index:<to>": with --prev <previous-rules.json>
//   (repeatable), a static rules diff from each one, also written to ../../tmp/rules-diffs/.
//   The index is rewritten every run, so a run without --prev publishes no diffs.
// Usage: node scripts/seed-local.ts [--bump] [--prev <previous-rules.json>]...

import { execFileSync } from "node:child_process";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { attachDefaultA2ui } from "../src/a2ui.ts";
import { validateCatalog } from "../src/catalog.ts";
import { computeRulesDelta, stableStringify, validateRulesDelta } from "../src/delta.ts";

const here = new URL("..", import.meta.url);
const canonical = new URL("data/rules.json", here);
const tmpDir = new URL("../../tmp/", here);
mkdirSync(tmpDir, { recursive: true });

const sourcePath = process.env.CATALOG_FILE ?? fileURLToPath(canonical);
const raw = JSON.parse(readFileSync(sourcePath, "utf8")) as Record<string, unknown>;
type Seed = Record<string, unknown> & { version: number; updatedOn: string; a2uiVersion?: number };
const enriched = attachDefaultA2ui(raw) as Seed;
if (process.argv.includes("--bump")) {
  enriched.version += 1;
  enriched.updatedOn = new Date().toISOString().slice(0, 10) + "-local";
}
// Previous published catalogues, oldest first.
const previous = process.argv
  .flatMap((arg, i) => (arg === "--prev" ? [process.argv[i + 1] ?? ""] : []))
  .map((path) => attachDefaultA2ui(JSON.parse(readFileSync(path, "utf8"))) as Seed)
  .sort((a, b) => a.version - b.version);
// Unchanged templates keep their revision, so apps don't download them again.
const latest = previous.at(-1);
if (latest && stableStringify(latest.a2ui) === stableStringify(enriched.a2ui)) {
  enriched.a2uiVersion = latest.a2uiVersion ?? latest.version;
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

const diffDir = new URL("rules-diffs/", tmpDir);
mkdirSync(diffDir, { recursive: true });
const publish = (key: string, name: string, text: string) => {
  const path = fileURLToPath(new URL(name, diffDir));
  writeFileSync(path, text);
  wrangler("kv", "key", "put", key, "--binding", "STORE", "--local", "--path", path);
};
const fromVersions: number[] = [];
for (const prev of previous) {
  const delta = computeRulesDelta(JSON.stringify(prev), json);
  validateRulesDelta(delta, json);
  publish(`rules_diff:${prev.version}:${enriched.version}`, `${prev.version}-${enriched.version}.json`, delta);
  fromVersions.push(prev.version);
  console.log(`seeded rules diff ${prev.version} -> ${enriched.version} (${delta.length} bytes)`);
}
publish(`rules_diff_index:${enriched.version}`, `index-${enriched.version}.json`, JSON.stringify(fromVersions));
