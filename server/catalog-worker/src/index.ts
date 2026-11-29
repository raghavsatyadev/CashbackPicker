// Cloudflare Worker entry. KV STORE holds "catalog" (the signed-over JSON) and "revocations"
// (Google's status list, refreshed daily by the cron trigger).

import { handle, type Env, type Limiter } from "./app.ts";
import { pemToDer } from "./b64.ts";
import { fetchRevocations, parseRevocations } from "./revocation.ts";
import { GOOGLE_ROOT_PEMS } from "./roots.ts";
import { parseCertificate } from "./x509.ts";

interface KV {
  get(key: string): Promise<string | null>;
  put(key: string, value: string): Promise<void>;
}

interface WorkerEnv extends Env {
  STORE: KV;
  RATE_LIMITER: Limiter;
}

const roots = GOOGLE_ROOT_PEMS.map((p) => parseCertificate(pemToDer(p)));
let revokedCache: { at: number; set: Set<string> } | null = null;

async function revoked(env: WorkerEnv): Promise<Set<string>> {
  if (revokedCache && Date.now() - revokedCache.at < 10 * 60 * 1000) return revokedCache.set;
  let text = await env.STORE.get("revocations");
  if (!text) {
    text = await fetchRevocations();
    await env.STORE.put("revocations", text);
  }
  revokedCache = { at: Date.now(), set: parseRevocations(text) };
  return revokedCache.set;
}

export default {
  fetch(req: Request, env: WorkerEnv): Promise<Response> {
    return handle(req, env, {
      now: () => Date.now(),
      limiter: env.RATE_LIMITER,
      roots,
      revoked: () => revoked(env),
      catalogJson: () => env.STORE.get("catalog"),
      log: (m) => console.log(m),
    });
  },
  async scheduled(_event: unknown, env: WorkerEnv): Promise<void> {
    await env.STORE.put("revocations", await fetchRevocations());
    revokedCache = null;
  },
};
