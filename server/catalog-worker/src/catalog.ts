// Catalogue body checks and Ed25519 signing. The app verifies X-Catalog-Signature over the exact
// body bytes with the public key it ships with, so a compromised CDN or KV edit without the
// private key cannot change rates.

import { b64decode, b64encode, utf8 } from "./b64.ts";

export interface CatalogMeta {
  version: number;
}

const isMcc = (v: unknown) => typeof v === "string" && /^\d{4}$/.test(v);
const isStrings = (v: unknown) => Array.isArray(v) && v.every((s) => typeof s === "string");

/** Checks the optional rule fields the app reads (block rounding, MCC rules, shared caps, limit caps). */
function checkCardRules(card: Record<string, unknown>): void {
  for (const k of ["excludedMccs", "excludedWhenMccUnknown"]) {
    const v = card[k];
    if (v !== undefined && !(Array.isArray(v) && (k === "excludedMccs" ? v.every(isMcc) : isStrings(v)))) {
      throw new Error("card " + k);
    }
  }
  for (const rule of (card.upiRules ?? []) as Record<string, unknown>[]) {
    if (rule.blockRupees !== undefined && !(typeof rule.blockRupees === "number" && rule.blockRupees > 0)) {
      throw new Error("rule blockRupees");
    }
    if (rule.mccs !== undefined && !(Array.isArray(rule.mccs) && rule.mccs.every(isMcc))) throw new Error("rule mccs");
    if (rule.capGroup !== undefined && !(typeof rule.capGroup === "string" && !rule.capGroup.includes("#"))) {
      throw new Error("rule capGroup");
    }
    const pct = rule.monthlyCapPercentOfLimit;
    if (pct !== undefined && !(typeof pct === "number" && pct > 0 && pct <= 100)) {
      throw new Error("rule monthlyCapPercentOfLimit");
    }
  }
}

/** Throws when [json] is not a usable catalogue. Alert templates are optional. */
export function validateCatalog(json: string): CatalogMeta {
  const c = JSON.parse(json) as Record<string, unknown>;
  if (typeof c.version !== "number" || !Number.isInteger(c.version) || c.version < 1) throw new Error("version");
  if (!Array.isArray(c.cards) || c.cards.length === 0) throw new Error("cards");
  for (const card of c.cards as Record<string, unknown>[]) {
    if (typeof card?.id !== "string" || typeof card?.name !== "string") throw new Error("card id/name");
    if (card.upiRules !== undefined && !Array.isArray(card.upiRules)) throw new Error("card upiRules");
    checkCardRules(card);
  }
  const t = c.alertTemplates as Record<string, unknown> | undefined;
  if (t !== undefined) {
    if (typeof t !== "object" || t === null) throw new Error("alertTemplates");
    for (const k of ["senders", "genericPackages"]) {
      const v = t[k];
      if (v !== undefined && !(Array.isArray(v) && v.every((s) => typeof s === "string"))) throw new Error("alertTemplates." + k);
    }
  }
  return { version: c.version };
}

const signingKeys = new Map<string, Promise<CryptoKey>>();

export function importSigningKey(pkcs8b64: string): Promise<CryptoKey> {
  let k = signingKeys.get(pkcs8b64);
  if (!k) {
    k = crypto.subtle.importKey("pkcs8", b64decode(pkcs8b64), { name: "Ed25519" }, false, ["sign"]);
    signingKeys.set(pkcs8b64, k);
  }
  return k;
}

export interface SignedCatalog {
  body: string;
  version: number;
  signature: string;
}

// One isolate serves many requests; validating and signing the same body each time would spend
// most of the 10 ms CPU budget, so the last result is kept until the body or key changes.
let lastSigned: (SignedCatalog & { key: string }) | null = null;

/** Validates and signs [body], reusing the previous result when nothing changed. */
export async function signedCatalog(pkcs8b64: string, body: string): Promise<SignedCatalog> {
  const hit = lastSigned;
  if (hit && hit.key === pkcs8b64 && hit.body === body) return hit;
  const { version } = validateCatalog(body);
  const signature = await signCatalog(pkcs8b64, body);
  lastSigned = { key: pkcs8b64, body, version, signature };
  return lastSigned;
}

export async function signCatalog(pkcs8b64: string, body: string): Promise<string> {
  const sig = await crypto.subtle.sign({ name: "Ed25519" }, await importSigningKey(pkcs8b64), utf8.encode(body));
  return b64encode(new Uint8Array(sig));
}
