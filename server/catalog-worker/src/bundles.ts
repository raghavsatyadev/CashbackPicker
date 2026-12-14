// Version-addressed bundle routes, all behind the bearer token and the per-key limit:
//
// GET /v1/manifest              -> {catalogVersion, a2uiVersion, a2uiRevision, updatedOn, rulesDiffFrom}
// GET /v1/rules[?v=N]           -> catalogue without `a2ui`
// GET /v1/a2ui[?v=R]            -> A2UI templates alone (204 when there are none)
// GET /v1/rules/diff?from&to    -> static rules delta
//
// `a2uiVersion` stays the A2UI schema version (older apps compare it); `a2uiRevision` is the
// template content version that /v1/a2ui is addressed by. A versioned URL always serves the same
// bytes, so it is cached at the edge and a repeat download reads no KV. Publishing changed content
// therefore needs a higher catalogue version.

import { authorize, type Deps, type Env } from "./app.ts";
import { signCatalog, signedCatalog } from "./catalog.ts";
import { signedSplit, validateRulesDelta } from "./delta.ts";
import { JSON_HEADERS, json } from "./http.ts";

const IMMUTABLE = "public, max-age=31536000, immutable";

/** A positive version number, or null when [raw] is anything else. */
const versionParam = (raw: string | null): number | null =>
  raw !== null && /^[1-9]\d{0,8}$/.test(raw) ? Number(raw) : null;

export async function manifest(req: Request, env: Env, deps: Deps): Promise<Response> {
  const denied = await authorize(req, env, deps);
  if (denied) return denied;
  const body = await deps.catalogJson();
  if (!body) return json(503, { error: "no-catalog" });
  const { version, a2uiVersion, a2uiRevision, updatedOn } = await signedCatalog(env.CATALOG_SIGNING_KEY, body);
  const rulesDiffFrom = (await deps.rulesDiffVersions(version)).filter((v) => Number.isInteger(v) && v < version);
  return json(
    200,
    { catalogVersion: version, a2uiVersion, a2uiRevision, updatedOn, rulesDiffFrom },
    { "X-Catalog-Version": String(version), "X-A2UI-Version": String(a2uiVersion) },
  );
}

/** Serves the edge copy of [canonical] if there is one, else builds it and caches a 200. */
async function cached(deps: Deps, canonical: string | null, build: () => Promise<Response>): Promise<Response> {
  if (canonical === null) return build();
  const hit = await deps.edgeCache?.match(canonical);
  if (hit) return hit;
  const res = await build();
  if (res.status === 200) deps.edgeCache?.put(canonical, res.clone());
  return res;
}

function signed(body: string, signature: string, versioned: boolean, headers: Record<string, string>): Response {
  return new Response(body, {
    status: 200,
    headers: {
      ...JSON_HEADERS,
      ...(versioned ? { "Cache-Control": IMMUTABLE } : {}),
      "X-Catalog-Signature": signature,
      ...headers,
    },
  });
}

/** `/v1/rules` and `/v1/a2ui`: the current bundle, addressed by version. */
export async function bundle(kind: "rules" | "a2ui", req: Request, url: URL, env: Env, deps: Deps): Promise<Response> {
  const denied = await authorize(req, env, deps);
  if (denied) return denied;
  const raw = url.searchParams.get("v");
  const wanted = versionParam(raw);
  if (raw !== null && wanted === null) return json(400, { error: "version" });
  const canonical = wanted === null ? null : `${url.origin}/v1/${kind}?v=${wanted}`;
  return cached(deps, canonical, async () => {
    const body = await deps.catalogJson();
    if (!body) return json(503, { error: "no-catalog" });
    const split = await signedSplit(env.CATALOG_SIGNING_KEY, body);
    const [text, signature, version] =
      kind === "rules"
        ? [split.rulesJson, split.rulesSignature, split.version]
        : [split.a2uiJson, split.a2uiSignature, split.a2uiVersion];
    if (text === null || signature === null) {
      return new Response(null, { status: 204, headers: { "Cache-Control": "no-store" } });
    }
    if (wanted !== null && wanted !== version) return json(404, { error: "not-found" });
    const header = kind === "rules" ? "X-Catalog-Version" : "X-A2UI-Version";
    return signed(text, signature, wanted !== null, { [header]: String(version) });
  });
}

export async function rulesDiff(req: Request, url: URL, env: Env, deps: Deps): Promise<Response> {
  const denied = await authorize(req, env, deps);
  if (denied) return denied;
  const from = versionParam(url.searchParams.get("from"));
  const to = versionParam(url.searchParams.get("to"));
  if (from === null || to === null || from >= to) return json(400, { error: "version" });
  return cached(deps, `${url.origin}/v1/rules/diff?from=${from}&to=${to}`, async () => {
    const text = await deps.rulesDiffJson(from, to);
    if (!text) return json(404, { error: "not-found" });
    // A broken diff is never signed or cached; apps then download the whole rules bundle.
    try {
      const delta = validateRulesDelta(text, await deps.catalogJson());
      if (delta.fromVersion !== from || delta.toVersion !== to) throw new Error("delta key mismatch");
    } catch (e) {
      deps.log?.(`bad rules diff ${from}:${to}: ${e instanceof Error ? e.message : String(e)}`);
      return json(404, { error: "not-found" });
    }
    return signed(text, await signCatalog(env.CATALOG_SIGNING_KEY, text), true, {
      "X-Catalog-From-Version": String(from),
      "X-Catalog-Version": String(to),
    });
  });
}
