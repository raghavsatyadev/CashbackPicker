// Request routing, shared by the Worker (index.ts) and the Node dev server. Everything outside
// pure logic comes in through Deps so tests can drive it.
//
// Every request, unknown paths included, first passes a per-IP rate limit (429 when over).
// GET  /v1/challenge            -> {challenge}
// POST /v1/attest {chain, appVersion} -> {token, expiresAt}
// GET  /v1/catalog[?since=N]    Bearer token -> catalogue JSON + X-Catalog-Signature, or 204;
//                               also limited per attested key
// GET  /v1/manifest, /v1/rules, /v1/a2ui, /v1/rules/diff   split and delta sync (bundles.ts)
// /admin/signers[...]           ADMIN_TOKEN bearer -> edit the runtime signer allow-list (admin.ts);
//                               also limited on its own per-IP admin key
// No request carries user data: the attestation chain identifies a key, not a person.

import { handleAdmin } from "./admin.ts";
import { b64decode } from "./b64.ts";
import { BodyTooLarge, isJson, readCapped } from "./body.ts";
import { bundle, manifest, rulesDiff } from "./bundles.ts";
import { signedCatalog } from "./catalog.ts";
import { issueChallenge } from "./challenge.ts";
import { JSON_HEADERS, json } from "./http.ts";
import { allowLists, envSigners, mergeSigners, type SignerEntry } from "./signers.ts";
import { TOKEN_TTL_MS, issueToken, readToken } from "./token.ts";
import { verifyChain } from "./verify.ts";
import type { Certificate } from "./x509.ts";

export interface Env {
  HMAC_SECRET: string;
  CATALOG_SIGNING_KEY: string;
  ALLOWED_PACKAGE: string;
  RELEASE_SIGNERS?: string;
  ALLOW_DEBUG_SIGNERS?: string;
  ADMIN_TOKEN?: string;
  /** "dev" enables the emulator relaxation for debug-only signers. Anything else is strict. */
  ATTEST_MODE?: string;
}

export interface Limiter {
  limit(opts: { key: string }): Promise<{ success: boolean }>;
}

export interface SignerStore {
  read(): Promise<SignerEntry[]>;
  write(entries: SignerEntry[]): Promise<void>;
}

export interface EdgeCache {
  match(url: string): Promise<Response | undefined>;
  put(url: string, res: Response): void;
}

export interface Deps {
  now(): number;
  limiter: Limiter;
  roots: Certificate[];
  revoked(): Promise<Set<string>>;
  /** Runtime (KV) signers merged with the env ones at attest time; may be cached. */
  signers(): Promise<SignerEntry[]>;
  /** Raw KV signer document, read and written by the admin endpoints. Never cached. */
  signerStore: SignerStore;
  catalogJson(): Promise<string | null>;
  /** Static rules delta between two catalogue versions, or null if none was published. */
  rulesDiffJson(from: number, to: number): Promise<string | null>;
  /** The `from` versions a delta to [to] exists for. */
  rulesDiffVersions(to: number): Promise<number[]>;
  /** Edge cache for immutable versioned URLs; absent where there is none (the Node dev server). */
  edgeCache?: EdgeCache;
  log?(msg: string): void;
}

export async function handle(req: Request, env: Env, deps: Deps): Promise<Response> {
  const url = new URL(req.url);
  const ip = req.headers.get("cf-connecting-ip") ?? "local";
  try {
    // One gate for every route, so bots can't hammer 404s, bad tokens or admin paths for free.
    if (!(await deps.limiter.limit({ key: "ip:" + ip })).success) return json(429, { error: "rate" });
    if (url.pathname === "/v1/challenge" && req.method === "GET") {
      return json(200, { challenge: await issueChallenge(env.HMAC_SECRET, deps.now()) });
    }
    if (url.pathname === "/v1/attest" && req.method === "POST") {
      return await attest(req, env, deps);
    }
    if (url.pathname === "/v1/manifest" && req.method === "GET") return await manifest(req, env, deps);
    if (url.pathname === "/v1/catalog" && req.method === "GET") return await catalog(req, url, env, deps);
    if (url.pathname === "/v1/rules" && req.method === "GET") return await bundle("rules", req, url, env, deps);
    if (url.pathname === "/v1/a2ui" && req.method === "GET") return await bundle("a2ui", req, url, env, deps);
    if (url.pathname === "/v1/rules/diff" && req.method === "GET") return await rulesDiff(req, url, env, deps);
    if (url.pathname === "/admin" || url.pathname.startsWith("/admin/")) {
      return await handleAdmin(req, url, env, deps, ip);
    }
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
  const lists = allowLists(mergeSigners(envSigners(env.RELEASE_SIGNERS, env.ALLOW_DEBUG_SIGNERS), await deps.signers()));
  const result = await verifyChain(chain, {
    roots: deps.roots,
    revoked: await deps.revoked(),
    hmacSecret: env.HMAC_SECRET,
    now,
    allowedPackage: env.ALLOWED_PACKAGE,
    releaseSigners: lists.releaseSigners,
    debugSigners: lists.debugSigners,
    devMode: env.ATTEST_MODE === "dev",
  });
  if (!result.ok) {
    deps.log?.("attest rejected: " + result.reason);
    return json(403, { error: "attestation", reason: result.reason });
  }
  const expiresAt = now + TOKEN_TTL_MS;
  const token = await issueToken(env.HMAC_SECRET, { p: result.packageName, k: result.keyHash, exp: expiresAt });
  return json(200, { token, expiresAt });
}

/** Bearer token plus the per-key rate limit; null when the request may go on. */
export async function authorize(req: Request, env: Env, deps: Deps): Promise<Response | null> {
  const auth = req.headers.get("authorization") ?? "";
  const claims = auth.startsWith("Bearer ") ? await readToken(env.HMAC_SECRET, auth.slice(7), deps.now()) : null;
  if (!claims) return json(401, { error: "token" });
  if (!(await deps.limiter.limit({ key: "key:" + claims.k })).success) return json(429, { error: "rate" });
  return null;
}

async function catalog(req: Request, url: URL, env: Env, deps: Deps): Promise<Response> {
  const denied = await authorize(req, env, deps);
  if (denied) return denied;
  const body = await deps.catalogJson();
  if (!body) return json(503, { error: "no-catalog" });
  const { version, a2uiVersion, signature } = await signedCatalog(env.CATALOG_SIGNING_KEY, body);
  const since = Number(url.searchParams.get("since") ?? "0");
  const a2uiSince = Number(url.searchParams.get("a2uiSince") ?? "0");
  if (Number.isFinite(since) && since >= version && Number.isFinite(a2uiSince) && a2uiSince >= a2uiVersion) {
    return new Response(null, {
      status: 204,
      headers: {
        "X-Catalog-Version": String(version),
        "X-A2UI-Version": String(a2uiVersion),
        "Cache-Control": "no-store",
      },
    });
  }
  return new Response(body, {
    status: 200,
    headers: {
      ...JSON_HEADERS,
      "X-Catalog-Signature": signature,
      "X-Catalog-Version": String(version),
      "X-A2UI-Version": String(a2uiVersion),
    },
  });
}
