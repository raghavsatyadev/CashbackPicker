// Local stand-in for `wrangler dev`: same handler, Node http on 0.0.0.0:8787 (reachable on
// 127.0.0.1:8787, emulator 10.0.2.2:8787, and local Wi-Fi LAN IP). Set HOST=127.0.0.1 to restrict
// to loopback only. Reads secrets from .dev.vars (run `node scripts/gen-dev-keys.ts` first) and
// serves data/rules.json, or CATALOG_FILE if set. Rules diffs come from ../../tmp/rules-diffs/, as
// written by `seed-local.ts --prev` (serve its ../../tmp/catalog-local.json to match them).
// Usage: node dev-server.ts

import { existsSync, readFileSync } from "node:fs";
import { createServer } from "node:http";
import { networkInterfaces } from "node:os";
import { attachDefaultA2ui } from "./src/a2ui.ts";
import { handle, type Env } from "./src/app.ts";
import { pemToDer } from "./src/b64.ts";
import { fetchRevocations, parseRevocations } from "./src/revocation.ts";
import { GOOGLE_ROOT_PEMS } from "./src/roots.ts";
import type { SignerEntry } from "./src/signers.ts";
import { parseCertificate } from "./src/x509.ts";

const here = new URL(".", import.meta.url);
const vars = Object.fromEntries(
  readFileSync(new URL(".dev.vars", here), "utf8")
    .split(/\r?\n/)
    .filter((l) => /^[A-Z_]+=/.test(l))
    .map((l) => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1).replace(/^"|"$/g, "")]),
);
const env: Env = {
  HMAC_SECRET: vars.HMAC_SECRET,
  CATALOG_SIGNING_KEY: vars.CATALOG_SIGNING_KEY,
  ALLOWED_PACKAGE: vars.ALLOWED_PACKAGE ?? "io.github.raghavsatyadev.cashbackpicker",
  RELEASE_SIGNERS: vars.RELEASE_SIGNERS ?? "",
  ALLOW_DEBUG_SIGNERS: vars.ALLOW_DEBUG_SIGNERS ?? "",
  ADMIN_TOKEN: vars.ADMIN_TOKEN,
  // The Node stand-in is local-only, so it runs in dev mode unless told otherwise.
  ATTEST_MODE: vars.ATTEST_MODE ?? "dev",
};
// Runtime signers live in memory here (wrangler dev keeps them in KV); they reset on restart.
let signerDoc: SignerEntry[] = [];
const catalogFile = process.env.CATALOG_FILE ?? new URL("data/rules.json", here);
const diffDir = new URL("../../tmp/rules-diffs/", here);
const readOptional = (name: string): string | null => {
  const url = new URL(name, diffDir);
  return existsSync(url) ? readFileSync(url, "utf8") : null;
};
const roots = GOOGLE_ROOT_PEMS.map((p) => parseCertificate(pemToDer(p)));

let revoked = new Set<string>();
fetchRevocations()
  .then((t) => {
    revoked = parseRevocations(t);
    console.log(`revocation list: ${revoked.size} entries`);
  })
  .catch((e) => console.log("revocation list unavailable, using empty set:", e.message));

const windows = new Map<string, { start: number; count: number }>();
const limiter = {
  async limit({ key }: { key: string }) {
    const now = Date.now();
    const w = windows.get(key);
    if (!w || now - w.start > 60_000) {
      windows.set(key, { start: now, count: 1 });
      return { success: true };
    }
    w.count++;
    return { success: w.count <= 30 };
  },
};

const bindHost = process.env.HOST ?? "0.0.0.0";
const bindPort = Number(process.env.PORT ?? 8787);

createServer(async (req, res) => {
  const chunks: Buffer[] = [];
  for await (const c of req) chunks.push(c as Buffer);
  const body = chunks.length ? Buffer.concat(chunks) : undefined;
  const reqHost = req.headers.host ?? `127.0.0.1:${bindPort}`;
  const request = new Request(`http://${reqHost}${req.url}`, {
    method: req.method,
    headers: req.headers as Record<string, string>,
    body: req.method === "GET" || req.method === "HEAD" ? undefined : body,
  });
  const response = await handle(request, env, {
    now: () => Date.now(),
    limiter,
    roots,
    revoked: async () => revoked,
    signers: async () => signerDoc,
    signerStore: {
      read: async () => signerDoc,
      write: async (entries) => {
        signerDoc = entries;
      },
    },
    catalogJson: async () => JSON.stringify(attachDefaultA2ui(JSON.parse(readFileSync(catalogFile, "utf8")))),
    rulesDiffJson: async (from, to) => readOptional(`${from}-${to}.json`),
    rulesDiffVersions: async (to) => JSON.parse(readOptional(`index-${to}.json`) ?? "[]"),
    log: (m) => console.log(m),
  });
  console.log(req.method, req.url, response.status);
  res.writeHead(response.status, Object.fromEntries(response.headers));
  res.end(Buffer.from(await response.arrayBuffer()));
}).listen(bindPort, bindHost, () => {
  console.log(`catalog dev server on http://127.0.0.1:${bindPort} (bound ${bindHost})`);
  if (bindHost === "0.0.0.0") {
    for (const [iface, addrs] of Object.entries(networkInterfaces())) {
      for (const a of addrs ?? []) {
        if (a.family === "IPv4" && !a.internal && !a.address.startsWith("169.254.")) {
          console.log(`  LAN (${iface}): http://${a.address}:${bindPort}`);
        }
      }
    }
  }
});
