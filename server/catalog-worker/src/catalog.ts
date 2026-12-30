// Catalogue body checks and Ed25519 signing. The app verifies X-Catalog-Signature over the exact
// body bytes with the public key it ships with, so a compromised CDN or KV edit without the
// private key cannot change rates.

import { validateA2uiBundle } from "./a2ui.ts";
import { b64decode, b64encode, utf8 } from "./b64.ts";

export interface CatalogMeta {
  version: number;
  /** A2UI schema version, as older apps compare it. */
  a2uiVersion: number;
  /** Template content version: the catalogue's `a2uiVersion` field, else its version; 0 without A2UI. */
  a2uiRevision: number;
  updatedOn: string;
}

const isMcc = (v: unknown) => typeof v === "string" && /^\d{4}$/.test(v);
const isStrings = (v: unknown) => Array.isArray(v) && v.every((s) => typeof s === "string");

const isNetworkList = (v: unknown): v is string[] =>
  Array.isArray(v) &&
  v.length > 0 &&
  v.every((s) => typeof s === "string" && s.trim() !== "") &&
  new Set(v.map((s) => (s as string).toLowerCase())).size === v.length;

/** `merchantIds` replaces categories in the app; categories stay as the fallback for older builds. */
function checkRuleMerchantIds(rule: Record<string, unknown>, merchantIds: Set<string>): boolean {
  const ids = rule.merchantIds;
  if (ids === undefined) return true;
  return (
    Array.isArray(ids) &&
    ids.length > 0 &&
    ids.every((id) => typeof id === "string" && id.trim() !== "" && merchantIds.has(id)) &&
    new Set(ids).size === ids.length &&
    Array.isArray(rule.categories) &&
    rule.categories.length > 0
  );
}

/** Brands a rule never pays on; every id must be in the catalogue. */
function checkRuleExcludedMerchantIds(rule: Record<string, unknown>, merchantIds: Set<string>): boolean {
  const ids = rule.excludedMerchantIds;
  if (ids === undefined) return true;
  return (
    Array.isArray(ids) &&
    ids.length > 0 &&
    ids.every((id) => typeof id === "string" && merchantIds.has(id)) &&
    new Set(ids).size === ids.length
  );
}

/** Checks the optional rule fields the app reads (block rounding, MCC rules, shared caps, limit caps). */
export function checkCardRules(card: Record<string, unknown>, merchantIds: Set<string>): void {
  if (card.kind !== undefined && !["CREDIT", "DEBIT", "BANK_ACCOUNT"].includes(String(card.kind))) {
    throw new Error("card kind");
  }
  if (card.portrait !== undefined && typeof card.portrait !== "boolean") throw new Error("card portrait");
  if (card.virtualOnly !== undefined && typeof card.virtualOnly !== "boolean") throw new Error("card virtualOnly");
  if (card.provider !== undefined && typeof card.provider !== "string") throw new Error("card provider");
  if (card.artAccentColor !== undefined && typeof card.artAccentColor !== "string") throw new Error("card artAccentColor");
  if (card.artMotif !== undefined && !["CLASSIC", "PRISM", "METAL", "SPLIT"].includes(String(card.artMotif))) {
    throw new Error("card artMotif");
  }
  for (const k of ["excludedMccs", "excludedWhenMccUnknown"]) {
    const v = card[k];
    if (v !== undefined && !(Array.isArray(v) && (k === "excludedMccs" ? v.every(isMcc) : isStrings(v)))) {
      throw new Error("card " + k);
    }
  }
  const available = card.availableNetworks;
  if (available !== undefined && !isNetworkList(available)) throw new Error("card availableNetworks " + card.id);
  const max = card.maxNetworks;
  if (max !== undefined) {
    const limit = Array.isArray(available) ? available.length : 1;
    if (!(Number.isInteger(max) && (max as number) >= 1 && (max as number) <= limit)) {
      throw new Error("card maxNetworks " + card.id);
    }
  }
  // Networks a rule may name: the card's choices, or its fixed `network` wordmark.
  const offered = new Set(
    [...((available ?? []) as string[]), ...String(card.network ?? "RuPay").split(/[+\/]/)].map((n) => n.trim().toLowerCase()),
  );
  for (const rule of (card.upiRules ?? []) as Record<string, unknown>[]) {
    const nets = rule.networks;
    if (nets !== undefined && !(isNetworkList(nets) && nets.every((n) => offered.has(n.toLowerCase())))) {
      throw new Error("rule networks " + card.id);
    }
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
    const mult = rule.capMultiplierOfOtherCashback;
    if (mult !== undefined && !(typeof mult === "number" && mult > 0)) {
      throw new Error("rule capMultiplierOfOtherCashback");
    }
    if (!checkRuleMerchantIds(rule, merchantIds)) throw new Error("rule merchantIds " + card.id);
    if (!checkRuleExcludedMerchantIds(rule, merchantIds)) throw new Error("rule excludedMerchantIds " + card.id);
  }
}

/** Throws when [json] is not a usable catalogue. Alert templates are optional. */
export function validateCatalog(json: string): CatalogMeta {
  const c = JSON.parse(json) as Record<string, unknown>;
  if (typeof c.version !== "number" || !Number.isInteger(c.version) || c.version < 1) throw new Error("version");
  if (!Array.isArray(c.cards) || c.cards.length === 0) throw new Error("cards");
  checkMerchants(c.merchants);
  const merchantIds = new Set(((c.merchants ?? []) as { id: string }[]).map((m) => m.id));
  for (const card of c.cards as Record<string, unknown>[]) {
    if (typeof card?.id !== "string" || typeof card?.name !== "string") throw new Error("card id/name");
    if (card.upiRules !== undefined && !Array.isArray(card.upiRules)) throw new Error("card upiRules");
    checkCardRules(card, merchantIds);
  }
  if (Array.isArray(c.apps)) {
    for (const app of c.apps as Record<string, unknown>[]) {
      for (const k of ["scannerDeepLinks", "scannerActivities"]) {
        if (app?.[k] !== undefined && !isStrings(app[k])) throw new Error("app " + k);
      }
    }
  }
  checkAlertTemplates(c.alertTemplates);
  checkTips(c.tips, new Set((c.cards as { id: string }[]).map((card) => card.id)), merchantIds);
  validateA2uiBundle(c.a2ui);
  const a2uiObj = c.a2ui as { schemaVersion?: unknown } | undefined;
  const a2uiVersion = typeof a2uiObj?.schemaVersion === "number" ? a2uiObj.schemaVersion : 0;
  const own = c.a2uiVersion;
  if (own !== undefined && !(Number.isInteger(own) && (own as number) >= 1)) throw new Error("a2uiVersion");
  const a2uiRevision = c.a2ui === undefined ? 0 : ((own as number | undefined) ?? c.version);
  const updatedOn = typeof c.updatedOn === "string" ? c.updatedOn : "";
  return { version: c.version, a2uiVersion, a2uiRevision, updatedOn };
}

// Mirrors composeApp track/AlertTemplates.kt (SenderRule). The app itself ignores unknown keys, so
// the Worker rejects them on purpose: a misspelt `senderCode` would otherwise drop a bank silently.
const SENDER_RULE_KEYS = ["bank", "senderCodes", "packages", "issuerWords"];
const SENDER_LIST_KEYS = ["senderCodes", "packages", "issuerWords"];

/** Checks `alertTemplates` (optional): `senders` are SenderRule objects, `genericPackages` are strings. */
export function checkAlertTemplates(t: unknown): void {
  if (t === undefined) return;
  if (typeof t !== "object" || t === null || Array.isArray(t)) throw new Error("alertTemplates");
  const tpl = t as Record<string, unknown>;
  for (const k of Object.keys(tpl)) {
    if (k !== "senders" && k !== "genericPackages") throw new Error("alertTemplates unknown key " + k);
  }
  if (tpl.genericPackages !== undefined && !isStrings(tpl.genericPackages)) throw new Error("alertTemplates.genericPackages");
  if (tpl.senders === undefined) return;
  if (!Array.isArray(tpl.senders)) throw new Error("alertTemplates.senders");
  for (const rule of tpl.senders as unknown[]) {
    if (typeof rule !== "object" || rule === null || Array.isArray(rule)) throw new Error("alertTemplates.senders entry");
    const r = rule as Record<string, unknown>;
    for (const k of Object.keys(r)) {
      if (!SENDER_RULE_KEYS.includes(k)) throw new Error("sender rule unknown key " + k);
    }
    if (typeof r.bank !== "string" || r.bank.trim() === "") throw new Error("sender rule bank");
    for (const k of SENDER_LIST_KEYS) {
      if (r[k] !== undefined && !isStrings(r[k])) throw new Error("sender rule " + k);
    }
  }
}

// Mirrors composeApp merchant/Category.kt and MerchantEntry.kt. An unknown category would stop every
// app from decoding the whole catalogue.
const CATEGORIES = [
  "TRAVEL", "FUEL", "GROCERY", "DINING", "UTILITIES", "TELECOM", "INSURANCE", "GOVERNMENT", "EDUCATION", "RENT",
  "FINANCIAL", "GAMBLING", "HEALTH", "SHOPPING", "ELECTRONICS", "JEWELLERY", "ENTERTAINMENT", "SERVICES", "OTHER",
];
const SPEND_PURPOSES = [
  "DIRECT", "WALLET_LOAD", "GIFT_VOUCHER", "GROCERY", "UTILITIES", "RECHARGE", "TRAVEL",
  "RENT", "EDUCATION", "DINING", "ELECTRONICS", "GOVERNMENT", "ENTERTAINMENT",
];
const MERCHANT_KEYS = ["id", "category", "names", "vpas", "mcc", "priority", "contexts", "source", "checkedOn"];
const CONTEXT_KEYS = ["id", "purpose", "category", "mcc", "default"];

/** Checks `merchants` (optional): MerchantEntry objects with no unknown keys. */
export function checkMerchants(m: unknown): void {
  if (m === undefined) return;
  if (!Array.isArray(m)) throw new Error("merchants");
  for (const entry of m as unknown[]) {
    if (typeof entry !== "object" || entry === null || Array.isArray(entry)) throw new Error("merchants entry");
    const e = entry as Record<string, unknown>;
    for (const k of Object.keys(e)) {
      if (!MERCHANT_KEYS.includes(k)) throw new Error("merchant unknown key " + k);
    }
    if (typeof e.id !== "string" || e.id.trim() === "") throw new Error("merchant id");
    if (!CATEGORIES.includes(e.category as string)) throw new Error("merchant category " + e.id);
    for (const k of ["names", "vpas"]) {
      if (e[k] !== undefined && !isStrings(e[k])) throw new Error("merchant " + k + " " + e.id);
    }
    if (e.mcc !== undefined && !isMcc(e.mcc)) throw new Error("merchant mcc " + e.id);
    if (e.priority !== undefined && !Number.isInteger(e.priority)) throw new Error("merchant priority " + e.id);
    if (e.source !== undefined && typeof e.source !== "string") throw new Error("merchant source " + e.id);
    if (e.checkedOn !== undefined && !(typeof e.checkedOn === "string" && /^\d{4}-\d{2}-\d{2}$/.test(e.checkedOn))) {
      throw new Error("merchant checkedOn " + e.id);
    }
    if (e.contexts !== undefined) {
      if (!Array.isArray(e.contexts)) throw new Error("merchant contexts " + e.id);
      const seen = new Set<string>();
      for (const ctx of e.contexts as unknown[]) {
        if (typeof ctx !== "object" || ctx === null || Array.isArray(ctx)) throw new Error("merchant context " + e.id);
        const c = ctx as Record<string, unknown>;
        for (const k of Object.keys(c)) {
          if (!CONTEXT_KEYS.includes(k)) throw new Error("merchant context unknown key " + k);
        }
        if (typeof c.id !== "string" || c.id.trim() === "" || seen.has(c.id)) throw new Error("merchant context id " + e.id);
        seen.add(c.id);
        if (!SPEND_PURPOSES.includes(c.purpose as string)) throw new Error("merchant context purpose " + e.id);
        if (!CATEGORIES.includes(c.category as string)) throw new Error("merchant context category " + e.id);
        if (c.mcc !== undefined && !isMcc(c.mcc)) throw new Error("merchant context mcc " + e.id);
        if (c.default !== undefined && typeof c.default !== "boolean") throw new Error("merchant context default " + e.id);
      }
    }
  }
}

// Mirrors composeApp rules/CatalogTips.kt.
const TIP_KEYS: Record<string, string[]> = {
  perks: ["cardId", "merchantIds", "networks", "title", "detail", "verified"],
  vouchers: ["cardId", "title", "detail", "beatsBelowPercent", "notOnline"],
  redemptions: ["cardId", "cashPerPoint", "bestPerPoint", "bestUse", "terms"],
};
const isText = (v: unknown): v is string => typeof v === "string" && v.trim() !== "";
const isPositive = (v: unknown): v is number => typeof v === "number" && Number.isFinite(v) && v > 0;

/**
 * Checks `tips` (optional): no unknown keys, and every card and merchant it names exists. A null
 * [merchantIds] (an older delta without its merchant list) skips the merchant check.
 */
export function checkTips(t: unknown, cardIds: Set<string>, merchantIds: Set<string> | null): void {
  if (t === undefined) return;
  if (typeof t !== "object" || t === null || Array.isArray(t)) throw new Error("tips");
  const tips = t as Record<string, unknown>;
  for (const k of Object.keys(tips)) {
    if (k !== "voucherBrands" && !Object.hasOwn(TIP_KEYS, k)) throw new Error("tips unknown key " + k);
  }
  const areMerchants = (v: unknown) => isStrings(v) && (merchantIds === null || v.every((id) => merchantIds.has(id)));
  if (tips.voucherBrands !== undefined && !areMerchants(tips.voucherBrands)) throw new Error("tips.voucherBrands");
  for (const [section, keys] of Object.entries(TIP_KEYS)) {
    const list = tips[section];
    if (list === undefined) continue;
    if (!Array.isArray(list)) throw new Error("tips." + section);
    for (const entry of list as unknown[]) {
      if (typeof entry !== "object" || entry === null || Array.isArray(entry)) throw new Error("tips." + section + " entry");
      const e = entry as Record<string, unknown>;
      for (const k of Object.keys(e)) {
        if (!keys.includes(k)) throw new Error("tips." + section + " unknown key " + k);
      }
      const at = "tips." + section + " " + String(e.cardId) + " ";
      if (typeof e.cardId !== "string" || !cardIds.has(e.cardId)) throw new Error(at + "cardId");
      if (section !== "redemptions" && !(isText(e.title) && isText(e.detail))) throw new Error(at + "title/detail");
      if (section === "perks" && !(areMerchants(e.merchantIds) && (e.merchantIds as string[]).length > 0)) {
        throw new Error(at + "merchantIds");
      }
      if (section === "vouchers" && !isPositive(e.beatsBelowPercent)) throw new Error(at + "beatsBelowPercent");
      if (e.networks !== undefined && !isNetworkList(e.networks)) throw new Error(at + "networks");
      for (const k of ["verified", "notOnline"]) {
        if (e[k] !== undefined && typeof e[k] !== "boolean") throw new Error(at + k);
      }
      for (const k of ["cashPerPoint", "bestPerPoint"]) {
        if (e[k] !== undefined && !isPositive(e[k])) throw new Error(at + k);
      }
      for (const k of ["bestUse", "terms"]) {
        if (e[k] !== undefined && !isText(e[k])) throw new Error(at + k);
      }
    }
  }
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

export interface SignedCatalog extends CatalogMeta {
  body: string;
  signature: string;
}

// One isolate serves many requests; validating and signing the same body each time would spend
// most of the 10 ms CPU budget, so the last result is kept until the body or key changes.
let lastSigned: (SignedCatalog & { key: string }) | null = null;

/** Validates and signs [body], reusing the previous result when nothing changed. */
export async function signedCatalog(pkcs8b64: string, body: string): Promise<SignedCatalog> {
  const hit = lastSigned;
  if (hit && hit.key === pkcs8b64 && hit.body === body) return hit;
  const meta = validateCatalog(body);
  const signature = await signCatalog(pkcs8b64, body);
  lastSigned = { key: pkcs8b64, body, ...meta, signature };
  return lastSigned;
}

export async function signCatalog(pkcs8b64: string, body: string): Promise<string> {
  const sig = await crypto.subtle.sign({ name: "Ed25519" }, await importSigningKey(pkcs8b64), utf8.encode(body));
  return b64encode(new Uint8Array(sig));
}
