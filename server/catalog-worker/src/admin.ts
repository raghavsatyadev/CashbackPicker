// Admin endpoints for the signer allow-list. Every route needs "Authorization: Bearer <ADMIN_TOKEN>".
// Without ADMIN_TOKEN configured the routes answer 404, so they don't advertise themselves.
//
// GET    /admin/signers             -> {signers: [...merged, source "env" | "kv"], count}
// PUT    /admin/signers/{digest}    body {"role": "release" | "debug", "label"?}  add or update a KV signer
// DELETE /admin/signers/{digest}    remove a KV signer
//
// Env signers (wrangler.toml) can't be changed here: they answer 409 and need a redeploy.
// Digests may be 64 hex or the keytool colon form. Changes reach attestation within the cache TTL
// (about a minute) and never need a redeploy.

import type { Deps, Env } from "./app.ts";
import { readCapped, BodyTooLarge } from "./body.ts";
import { json } from "./http.ts";
import { sha256 } from "./hmac.ts";
import { envSigners, mergeSigners, normalizeDigest, sanitizeLabel, type SignerEntry, type SignerRole } from "./signers.ts";
import { utf8 } from "./b64.ts";

export async function handleAdmin(req: Request, url: URL, env: Env, deps: Deps, ip: string): Promise<Response> {
  if (!env.ADMIN_TOKEN) return json(404, { error: "not-found" });
  if (!(await deps.limiter.limit({ key: "admin:" + ip })).success) return json(429, { error: "rate" });
  if (!(await bearerMatches(req.headers.get("authorization"), env.ADMIN_TOKEN))) {
    deps.log?.(`admin: unauthorized ${req.method} ${url.pathname}`);
    return json(401, { error: "unauthorized" });
  }

  const parts = url.pathname.split("/").filter(Boolean);
  if (parts.length === 2 && parts[1] === "signers") {
    if (req.method !== "GET") return json(405, { error: "method" }, { Allow: "GET" });
    return listSigners(env, deps);
  }
  if (parts.length === 3 && parts[1] === "signers") {
    const digest = normalizeDigest(decodeURIComponent(parts[2]));
    if (!digest) return json(400, { error: "digest" });
    if (req.method === "PUT") return putSigner(req, digest, env, deps);
    if (req.method === "DELETE") return deleteSigner(digest, env, deps);
    return json(405, { error: "method" }, { Allow: "PUT, DELETE" });
  }
  return json(404, { error: "not-found" });
}

/** Constant-time check. Both sides are hashed first, so the comparison length doesn't leak. */
async function bearerMatches(header: string | null, expected: string): Promise<boolean> {
  const given = header?.startsWith("Bearer ") ? header.slice(7) : "";
  const a = await sha256(utf8.encode(given));
  const b = await sha256(utf8.encode(expected));
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a[i] ^ b[i];
  return given.length > 0 && diff === 0;
}

function envList(env: Env): SignerEntry[] {
  return envSigners(env.RELEASE_SIGNERS, env.ALLOW_DEBUG_SIGNERS);
}

async function listSigners(env: Env, deps: Deps): Promise<Response> {
  const signers = mergeSigners(envList(env), await deps.signerStore.read());
  return json(200, { signers, count: signers.length });
}

async function putSigner(req: Request, digest: string, env: Env, deps: Deps): Promise<Response> {
  if (envList(env).some((e) => e.digest === digest)) return envConflict(digest);
  let body: { role?: unknown; label?: unknown };
  try {
    const text = await readCapped(req, 4 * 1024);
    body = text.trim() ? (JSON.parse(text) as typeof body) : {};
    if (typeof body !== "object" || body === null) throw new Error();
  } catch (e) {
    if (e instanceof BodyTooLarge) return json(413, { error: "too-large" });
    return json(400, { error: "bad-request" });
  }
  const role = body.role ?? "release";
  if (role !== "release" && role !== "debug") return json(400, { error: "role" });
  const label = sanitizeLabel(body.label);

  const kv = await deps.signerStore.read();
  const existing = kv.find((e) => e.digest === digest);
  const now = new Date(deps.now()).toISOString();
  const entry: SignerEntry = {
    digest,
    role: role as SignerRole,
    label,
    addedAt: existing?.addedAt ?? now,
    updatedAt: now,
  };
  const next = existing ? kv.map((e) => (e.digest === digest ? entry : e)) : [...kv, entry];
  await deps.signerStore.write(next);
  const result = existing ? "updated" : "added";
  deps.log?.(`admin: ${result} signer ${digest} role=${entry.role}`);
  return json(200, { result, signer: { ...entry, source: "kv" }, count: next.length });
}

async function deleteSigner(digest: string, env: Env, deps: Deps): Promise<Response> {
  if (envList(env).some((e) => e.digest === digest)) return envConflict(digest);
  const kv = await deps.signerStore.read();
  if (!kv.some((e) => e.digest === digest)) return json(404, { error: "not-found", digest });
  const next = kv.filter((e) => e.digest !== digest);
  await deps.signerStore.write(next);
  deps.log?.(`admin: removed signer ${digest}`);
  return json(200, { result: "removed", digest, count: next.length });
}

function envConflict(digest: string): Response {
  return json(409, {
    error: "env-signer",
    digest,
    hint: "this digest is set in wrangler.toml (RELEASE_SIGNERS / ALLOW_DEBUG_SIGNERS); change it there and redeploy",
  });
}
