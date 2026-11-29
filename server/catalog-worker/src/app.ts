// Request routing, shared by the Worker (index.ts) and the Node dev server. Everything outside
// pure logic comes in through Deps so tests can drive it.
//
// GET  /v1/challenge            -> {challenge}            rate-limited by IP
// POST /v1/attest {chain, appVersion} -> {token, expiresAt}  rate-limited by IP
// GET  /v1/catalog[?since=N]    Bearer token -> catalogue JSON + X-Catalog-Signature, or 204
// No request carries user data: the attestation chain identifies a key, not a person.

import { b64decode } from "./b64.ts";
import { BodyTooLarge, isJson, readCapped } from "./body.ts";
import { signedCatalog } from "./catalog.ts";
import { issueChallenge } from "./challenge.ts";
import { TOKEN_TTL_MS, issueToken, readToken } from "./token.ts";
import { verifyChain } from "./verify.ts";
import type { Certificate } from "./x509.ts";

export interface Env {
  HMAC_SECRET: string;
  CATALOG_SIGNING_KEY: string;
  ALLOWED_PACKAGE: string;
  RELEASE_SIGNERS?: string;
  ALLOW_DEBUG_SIGNERS?: string;
}

export interface Limiter {
  limit(opts: { key: string }): Promise<{ success: boolean }>;
}

export interface Deps {
  now(): number;
  limiter: Limiter;
  roots: Certificate[];
  revoked(): Promise<Set<string>>;
  catalogJson(): Promise<string | null>;
  log?(msg: string): void;
}

const JSON_HEADERS = { "Content-Type": "application/json", "Cache-Control": "no-store" };

function json(status: number, body: unknown, extra: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...JSON_HEADERS, ...extra } });
}

const list = (v?: string) =>
  (v ?? "")
    .split(",")
    .map((s) => s.trim().toLowerCase().replace(/:/g, ""))
    .filter(Boolean);

export async function handle(req: Request, env: Env, deps: Deps): Promise<Response> {
  const url = new URL(req.url);
  const ip = req.headers.get("cf-connecting-ip") ?? "local";
  try {
    if (url.pathname === "/v1/challenge" && req.method === "GET") {
      if (!(await deps.limiter.limit({ key: "ip:" + ip })).success) return json(429, { error: "rate" });
      return json(200, { challenge: await issueChallenge(env.HMAC_SECRET, deps.now()) });
    }
    if (url.pathname === "/v1/attest" && req.method === "POST") {
      if (!(await deps.limiter.limit({ key: "ip:" + ip })).success) return json(429, { error: "rate" });
      return await attest(req, env, deps);
    }
    if (url.pathname === "/v1/catalog" && req.method === "GET") return await catalog(req, url, env, deps);
    return json(404, { error: "not-found" });
  } catch (e) {
    deps.log?.("error " + (e instanceof Error ? e.message : String(e)));
    return json(500, { error: "internal" });
  }
}

async function attest(req: Request, env: Env, deps: Deps): Promise<Response> {
  if (!isJson(req)) return json(415, { error: "content-type" });
  let text: string;
  try {
    text = await readCapped(req);
  } catch (e) {
    if (e instanceof BodyTooLarge) return json(413, { error: "too-large" });
    return json(400, { error: "bad-request" });
  }
  let chain: Uint8Array[];
  try {
    const body = JSON.parse(text) as { chain?: unknown };
    if (!Array.isArray(body.chain) || !body.chain.every((c) => typeof c === "string")) throw new Error();
    chain = (body.chain as string[]).map(b64decode);
  } catch {
    return json(400, { error: "bad-request" });
  }
  const now = deps.now();
  const result = await verifyChain(chain, {
    roots: deps.roots,
    revoked: await deps.revoked(),
    hmacSecret: env.HMAC_SECRET,
    now,
    allowedPackage: env.ALLOWED_PACKAGE,
    releaseSigners: list(env.RELEASE_SIGNERS),
    debugSigners: list(env.ALLOW_DEBUG_SIGNERS),
  });
  if (!result.ok) {
    deps.log?.("attest rejected: " + result.reason);
    return json(403, { error: "attestation", reason: result.reason });
  }
  const expiresAt = now + TOKEN_TTL_MS;
  const token = await issueToken(env.HMAC_SECRET, { p: result.packageName, k: result.keyHash, exp: expiresAt });
  return json(200, { token, expiresAt });
}

async function catalog(req: Request, url: URL, env: Env, deps: Deps): Promise<Response> {
  const auth = req.headers.get("authorization") ?? "";
  const claims = auth.startsWith("Bearer ") ? await readToken(env.HMAC_SECRET, auth.slice(7), deps.now()) : null;
  if (!claims) return json(401, { error: "token" });
  if (!(await deps.limiter.limit({ key: "key:" + claims.k })).success) return json(429, { error: "rate" });
  const body = await deps.catalogJson();
  if (!body) return json(503, { error: "no-catalog" });
  const { version, signature } = await signedCatalog(env.CATALOG_SIGNING_KEY, body);
  const since = Number(url.searchParams.get("since") ?? "0");
  if (Number.isFinite(since) && since >= version) {
    return new Response(null, { status: 204, headers: { "X-Catalog-Version": String(version), "Cache-Control": "no-store" } });
  }
  return new Response(body, {
    status: 200,
    headers: { ...JSON_HEADERS, "X-Catalog-Signature": signature, "X-Catalog-Version": String(version) },
  });
}
