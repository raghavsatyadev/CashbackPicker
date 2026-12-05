// Writes .dev.vars (gitignored) with a fresh HMAC secret and Ed25519 catalogue signing key, and
// prints the raw public key the app embeds (CATALOG_PUBLIC_KEY in androidCMP's BuildConfig).
// For production, run with --print-only and set the values as Worker secrets instead:
//   wrangler secret put HMAC_SECRET / CATALOG_SIGNING_KEY
// Usage: node scripts/gen-dev-keys.ts [--print-only]

import { existsSync, writeFileSync } from "node:fs";

const DEBUG_SIGNER = "114355f515f3d86bd17ff0bc56a36cd6b27e9f1b13e262909eee3eea4379b687";
const b64 = (b: ArrayBuffer | Uint8Array) => Buffer.from(b as ArrayBuffer).toString("base64");

const pair = (await crypto.subtle.generateKey({ name: "Ed25519" }, true, ["sign", "verify"])) as CryptoKeyPair;
const pkcs8 = b64(await crypto.subtle.exportKey("pkcs8", pair.privateKey));
const pub = b64(await crypto.subtle.exportKey("raw", pair.publicKey));
const hmac = b64(crypto.getRandomValues(new Uint8Array(32)));
const adminToken = Buffer.from(crypto.getRandomValues(new Uint8Array(32))).toString("hex");

const vars = [
  `HMAC_SECRET=${hmac}`,
  `CATALOG_SIGNING_KEY=${pkcs8}`,
  `ALLOWED_PACKAGE=io.github.raghavsatyadev.cashbackpicker`,
  `RELEASE_SIGNERS=`,
  `ALLOW_DEBUG_SIGNERS=${DEBUG_SIGNER}`,
  `ADMIN_TOKEN=${adminToken}`,
  "",
].join("\n");

const path = new URL("../.dev.vars", import.meta.url);
if (process.argv.includes("--print-only")) {
  console.log(vars);
} else if (existsSync(path) && !process.argv.includes("--force")) {
  console.error(".dev.vars exists; pass --force to replace it (the app's embedded public key must change too)");
  process.exit(1);
} else {
  writeFileSync(path, vars);
  console.log("wrote .dev.vars");
}
console.log(`CATALOG_PUBLIC_KEY (raw Ed25519, base64): ${pub}`);
