// Splits the catalogue into two separately signed, version-addressed bundles (rules without `a2ui`,
// and the A2UI templates) and builds static version-to-version rules diffs. Pure: no I/O.
// Mirrors composeApp rules/RulesDelta.kt.

import { checkAlertTemplates, checkCardRules, checkMerchants, checkTips, signCatalog, validateCatalog } from "./catalog.ts";

export interface SplitCatalog {
  rulesJson: string;
  /** Null when the catalogue carries no A2UI templates. */
  a2uiJson: string | null;
  version: number;
  /** A2UI content revision (not the A2UI schema version); 0 without templates. */
  a2uiVersion: number;
  updatedOn: string;
}

export interface RulesDelta {
  fromVersion: number;
  toVersion: number;
  updatedOn: string;
  upsertCards: Card[];
  removeCardIds: string[];
  cardOrder: string[];
  apps?: unknown;
  groups?: unknown;
  alertTemplates?: unknown;
  merchants?: unknown;
  tips?: unknown;
}

type Card = Record<string, unknown> & { id: string };

export function splitCatalog(fullJson: string): SplitCatalog {
  const { version, a2uiRevision, updatedOn } = validateCatalog(fullJson);
  const { a2ui, a2uiVersion: _revision, ...rules } = JSON.parse(fullJson) as Record<string, unknown>;
  return {
    rulesJson: JSON.stringify(rules),
    // `type` keeps a signed bundle of one kind from being read as another.
    a2uiJson: a2ui === undefined ? null : JSON.stringify({ type: "a2ui", version: a2uiRevision, a2ui }),
    version,
    a2uiVersion: a2uiRevision,
    updatedOn,
  };
}

/** JSON text with sorted object keys, so key order never counts as a change. */
export function stableStringify(v: unknown): string {
  if (Array.isArray(v)) return "[" + v.map(stableStringify).join(",") + "]";
  if (typeof v !== "object" || v === null) return JSON.stringify(v) ?? "undefined";
  const o = v as Record<string, unknown>;
  const keys = Object.keys(o).filter((k) => o[k] !== undefined).sort();
  return "{" + keys.map((k) => JSON.stringify(k) + ":" + stableStringify(o[k])).join(",") + "}";
}

const OPTIONAL_SECTIONS = ["apps", "groups", "alertTemplates", "merchants", "tips"] as const;
/** Top-level keys a delta can express (or that travel in the A2UI bundle). */
const DELTA_KEYS = new Set<string>(["version", "updatedOn", "cards", "a2ui", "a2uiVersion", ...OPTIONAL_SECTIONS]);

function cardsById(cards: Card[]): Map<string, Card> {
  const byId = new Map(cards.map((c) => [c.id, c]));
  if (byId.size !== cards.length) throw new Error("delta duplicate card id");
  return byId;
}

/**
 * The rules changes from catalogue [fromJson] to [toJson]. Throws when a delta can't express the
 * change; no diff is published then and apps download the whole rules bundle.
 */
export function computeRulesDelta(fromJson: string, toJson: string): string {
  validateCatalog(fromJson);
  validateCatalog(toJson);
  const from = JSON.parse(fromJson) as Record<string, unknown> & { version: number; cards: Card[] };
  const to = JSON.parse(toJson) as Record<string, unknown> & { version: number; cards: Card[] };
  if (from.version >= to.version) throw new Error("delta versions");
  const changed = (k: string) => stableStringify(from[k]) !== stableStringify(to[k]);
  for (const k of new Set([...Object.keys(from), ...Object.keys(to)])) {
    if (!DELTA_KEYS.has(k) && changed(k)) throw new Error("delta cannot express " + k);
  }
  const before = cardsById(from.cards);
  const after = cardsById(to.cards);
  const delta: RulesDelta = {
    fromVersion: from.version,
    toVersion: to.version,
    updatedOn: typeof to.updatedOn === "string" ? to.updatedOn : "",
    upsertCards: to.cards.filter((c) => stableStringify(before.get(c.id)) !== stableStringify(c)),
    removeCardIds: from.cards.filter((c) => !after.has(c.id)).map((c) => c.id),
    cardOrder: to.cards.map((c) => c.id),
  };
  for (const k of OPTIONAL_SECTIONS) {
    if (!changed(k)) continue;
    // An absent section means "unchanged", so removing an object section has no encoding.
    if ((k === "alertTemplates" || k === "tips") && to[k] === undefined) throw new Error("delta cannot remove " + k);
    delta[k] = to[k] ?? [];
  }
  return JSON.stringify(delta);
}

const isIds = (v: unknown): v is string[] =>
  Array.isArray(v) && v.every((s) => typeof s === "string" && s !== "") && new Set(v).size === v.length;

/**
 * Throws unless [text] is a usable rules delta: a published diff passes the same card checks as a
 * whole catalogue. [currentJson] is the catalogue at the delta's `toVersion` when it is the current
 * one; it supplies the merchants a delta that didn't change them leaves out.
 */
export function validateRulesDelta(text: string, currentJson?: string | null): RulesDelta {
  const d = JSON.parse(text) as RulesDelta;
  const { fromVersion: from, toVersion: to, upsertCards, removeCardIds, cardOrder } = d;
  if (!(Number.isInteger(from) && Number.isInteger(to) && from >= 1 && from < to)) throw new Error("delta versions");
  if (!isIds(cardOrder) || cardOrder.length === 0) throw new Error("delta cardOrder");
  if (!isIds(removeCardIds) || removeCardIds.some((id) => cardOrder.includes(id))) throw new Error("delta removeCardIds");
  if (!Array.isArray(upsertCards)) throw new Error("delta upsertCards");
  checkMerchants(d.merchants);
  checkAlertTemplates(d.alertTemplates);
  for (const k of ["apps", "groups"] as const) {
    if (d[k] !== undefined && !Array.isArray(d[k])) throw new Error("delta " + k);
  }
  const current = currentJson ? (JSON.parse(currentJson) as { version?: unknown; merchants?: unknown }) : null;
  const merchants = (d.merchants ?? (current?.version === to ? (current.merchants ?? []) : undefined)) as
    | { id: string }[]
    | undefined;
  checkTips(d.tips, new Set(cardOrder), merchants ? new Set(merchants.map((m) => m.id)) : null);
  const upserted = new Set<string>();
  for (const card of upsertCards) {
    if (typeof card?.id !== "string" || typeof card.name !== "string") throw new Error("delta card id/name");
    if (upserted.has(card.id) || !cardOrder.includes(card.id)) throw new Error("delta card " + card.id);
    upserted.add(card.id);
    if (card.upiRules !== undefined && !Array.isArray(card.upiRules)) throw new Error("card upiRules");
    // An older `to` has no merchant list to check against; its cards' own ids stand in.
    const rules = (card.upiRules ?? []) as { merchantIds?: string[] }[];
    checkCardRules(card, new Set(merchants ? merchants.map((m) => m.id) : rules.flatMap((r) => r.merchantIds ?? [])));
  }
  return d;
}

export interface SignedSplit extends SplitCatalog {
  rulesSignature: string;
  a2uiSignature: string | null;
}

// Same reason as signedCatalog: validating and signing per request would spend the CPU budget.
let lastSplit: { key: string; body: string; value: SignedSplit } | null = null;

export async function signedSplit(pkcs8b64: string, body: string): Promise<SignedSplit> {
  const hit = lastSplit;
  if (hit && hit.key === pkcs8b64 && hit.body === body) return hit.value;
  const split = splitCatalog(body);
  const value: SignedSplit = {
    ...split,
    rulesSignature: await signCatalog(pkcs8b64, split.rulesJson),
    a2uiSignature: split.a2uiJson === null ? null : await signCatalog(pkcs8b64, split.a2uiJson),
  };
  lastSplit = { key: pkcs8b64, body, value };
  return value;
}
