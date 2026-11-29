// Seeds wrangler's local KV (.wrangler/state, gitignored) for `npm run dev:wrangler`.
// - "catalog": the app's bundled rules.json, or CATALOG_FILE if set. With --bump, version + 1 and
//   updatedOn = "<today>-local", so a debug build on the bundled version sees a newer catalogue
//   (Wallet shows "Rates as of <updatedOn>"). The bumped copy goes to ../../tmp/, never committed.
// - "revocations": an empty status list, so local attestation doesn't depend on reaching Google.
// Usage: node scripts/seed-local.ts [--bump]

import { execFileSync } from "node:child_process";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const here = new URL("..", import.meta.url);
const bundled = new URL("../../composeApp/src/commonMain/composeResources/files/rules.json", here);
const tmpDir = new URL("../../tmp/", here);
mkdirSync(tmpDir, { recursive: true });

let catalogPath = process.env.CATALOG_FILE ?? fileURLToPath(bundled);
if (process.argv.includes("--bump")) {
  const c = JSON.parse(readFileSync(catalogPath, "utf8")) as { version: number; updatedOn: string };
  c.version += 1;
  c.updatedOn = new Date().toISOString().slice(0, 10) + "-local";
  catalogPath = fileURLToPath(new URL("catalog-local.json", tmpDir));
  writeFileSync(catalogPath, JSON.stringify(c, null, 2));
  console.log(`bumped catalogue: version ${c.version}, updatedOn ${c.updatedOn} -> ${catalogPath}`);
}
const revocationsPath = fileURLToPath(new URL("revocations-local.json", tmpDir));
writeFileSync(revocationsPath, JSON.stringify({ entries: {} }));

const wrangler = (...args: string[]) =>
  execFileSync("npx", ["wrangler", ...args], { cwd: here, stdio: "inherit", shell: process.platform === "win32" });
wrangler("kv", "key", "put", "catalog", "--binding", "STORE", "--local", "--path", catalogPath);
wrangler("kv", "key", "put", "revocations", "--binding", "STORE", "--local", "--path", revocationsPath);
