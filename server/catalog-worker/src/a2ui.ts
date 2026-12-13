// Bounded A2UI schema validation and deterministic template generation for the catalogue Worker.
// Mirrors composeApp/.../a2ui/A2uiSchema.kt: only whitelisted Compose primitives are allowed,
// never arbitrary code, URLs, or scripts.

const HEX_COLOR = /^#[0-9A-Fa-f]{6}$/;
const HOST_ONLY = /^[a-zA-Z0-9.-]{1,120}$/;
const FORBIDDEN = ["http://", "https://", "javascript:", "data:", "<script", "</script"];
const ORIENTATIONS = new Set(["AUTO", "LANDSCAPE", "PORTRAIT"]);
const MOTIFS = new Set(["CLASSIC", "PRISM", "METAL", "SPLIT"]);
const BADGE_SLOTS = new Set(["TOP_END", "BOTTOM_START", "BOTTOM_END"]);
const TONES = new Set(["PRIMARY", "SECONDARY", "TERTIARY", "NEUTRAL"]);
const SCALES = new Set(["COMPACT", "STANDARD", "PROMINENT"]);

function isSafeText(v: unknown, maxLen: number): v is string {
  if (typeof v !== "string") return false;
  if (v.trim().length === 0 || v.length > maxLen) return false;
  for (let i = 0; i < v.length; i++) {
    const code = v.charCodeAt(i);
    if (code < 0x20 && code !== 0x0a) return false;
  }
  const lower = v.toLowerCase();
  return !FORBIDDEN.some((tok) => lower.includes(tok));
}

function checkFace(face: unknown, id: string): void {
  if (typeof face !== "object" || face === null || Array.isArray(face)) throw new Error(`a2ui face ${id}`);
  const f = face as Record<string, unknown>;
  if (f.schemaVersion !== 1) throw new Error(`a2ui face ${id} schemaVersion`);
  if (f.orientation !== undefined && !ORIENTATIONS.has(String(f.orientation))) throw new Error(`a2ui face ${id} orientation`);
  if (!Array.isArray(f.gradientStops) || f.gradientStops.length < 2 || f.gradientStops.length > 4) {
    throw new Error(`a2ui face ${id} gradientStops`);
  }
  if (!f.gradientStops.every((c) => typeof c === "string" && HEX_COLOR.test(c))) {
    throw new Error(`a2ui face ${id} gradientStops hex`);
  }
  if (f.gradientAngleDeg !== undefined && !(typeof f.gradientAngleDeg === "number" && Number.isFinite(f.gradientAngleDeg) && f.gradientAngleDeg >= 0 && f.gradientAngleDeg <= 360)) {
    throw new Error(`a2ui face ${id} gradientAngleDeg`);
  }
  if (f.motif !== undefined && !MOTIFS.has(String(f.motif))) throw new Error(`a2ui face ${id} motif`);
  if (f.badges !== undefined) {
    if (!Array.isArray(f.badges) || f.badges.length > 3) throw new Error(`a2ui face ${id} badges`);
    for (const b of f.badges as Record<string, unknown>[]) {
      if (typeof b !== "object" || b === null) throw new Error(`a2ui face ${id} badge`);
      if (b.slot !== undefined && !BADGE_SLOTS.has(String(b.slot))) throw new Error(`a2ui face ${id} badge slot`);
      if (!isSafeText(b.label, 24)) throw new Error(`a2ui face ${id} badge label`);
      if (b.tone !== undefined && !TONES.has(String(b.tone))) throw new Error(`a2ui face ${id} badge tone`);
    }
  }
  if (f.typography !== undefined) {
    if (typeof f.typography !== "object" || f.typography === null) throw new Error(`a2ui face ${id} typography`);
    const t = f.typography as Record<string, unknown>;
    for (const k of ["issuerScale", "nameScale", "networkScale"]) {
      if (t[k] !== undefined && !SCALES.has(String(t[k]))) throw new Error(`a2ui face ${id} typography.${k}`);
    }
  }
}

function checkDetail(detail: unknown, id: string): void {
  if (typeof detail !== "object" || detail === null || Array.isArray(detail)) throw new Error(`a2ui detail ${id}`);
  const d = detail as Record<string, unknown>;
  if (d.schemaVersion !== 1) throw new Error(`a2ui detail ${id} schemaVersion`);
  if (!Array.isArray(d.sections) || d.sections.length === 0 || d.sections.length > 12) {
    throw new Error(`a2ui detail ${id} sections`);
  }
  for (const s of d.sections as Record<string, unknown>[]) {
    if (typeof s !== "object" || s === null) throw new Error(`a2ui detail ${id} section`);
    switch (s.type) {
      case "rate_callout":
        if (!isSafeText(s.title, 80) || !isSafeText(s.rateText, 24)) throw new Error(`a2ui detail ${id} rate_callout`);
        if (s.subtitle !== undefined && !isSafeText(s.subtitle, 160)) throw new Error(`a2ui detail ${id} rate_callout subtitle`);
        if (s.tone !== undefined && !TONES.has(String(s.tone))) throw new Error(`a2ui detail ${id} rate_callout tone`);
        break;
      case "cap_progress":
        if (!isSafeText(s.title, 80) || !isSafeText(s.capLabel, 48) || !isSafeText(s.periodLabel, 48)) {
          throw new Error(`a2ui detail ${id} cap_progress`);
        }
        if (s.sharedHint !== undefined && !isSafeText(s.sharedHint, 140)) throw new Error(`a2ui detail ${id} cap_progress hint`);
        break;
      case "tier_table":
        if (!isSafeText(s.title, 80) || !Array.isArray(s.rows) || s.rows.length === 0 || s.rows.length > 8) {
          throw new Error(`a2ui detail ${id} tier_table`);
        }
        for (const r of s.rows as Record<string, unknown>[]) {
          if (!isSafeText(r?.thresholdLabel, 48) || !isSafeText(r?.rateLabel, 24)) throw new Error(`a2ui detail ${id} tier row`);
        }
        if (s.retroactiveNote !== undefined && !isSafeText(s.retroactiveNote, 160)) {
          throw new Error(`a2ui detail ${id} tier_table note`);
        }
        break;
      case "excluded_mcc_chips":
        if (!isSafeText(s.title, 80)) throw new Error(`a2ui detail ${id} excluded title`);
        if (s.categories !== undefined && (!Array.isArray(s.categories) || s.categories.length > 16 || !s.categories.every((c) => isSafeText(c, 40)))) {
          throw new Error(`a2ui detail ${id} excluded categories`);
        }
        if (s.mccCount !== undefined && !(typeof s.mccCount === "number" && Number.isInteger(s.mccCount) && s.mccCount >= 0 && s.mccCount <= 500)) {
          throw new Error(`a2ui detail ${id} excluded mccCount`);
        }
        break;
      case "terms_metadata":
        if (s.sourceHost !== undefined && !(typeof s.sourceHost === "string" && HOST_ONLY.test(s.sourceHost))) {
          throw new Error(`a2ui detail ${id} terms sourceHost`);
        }
        if (s.checkedOn !== undefined && !isSafeText(s.checkedOn, 24)) throw new Error(`a2ui detail ${id} terms checkedOn`);
        if (s.disclaimer !== undefined && !isSafeText(s.disclaimer, 240)) throw new Error(`a2ui detail ${id} terms disclaimer`);
        break;
      default:
        throw new Error(`a2ui detail ${id} unknown section type`);
    }
  }
}

export function validateA2uiBundle(a2ui: unknown): void {
  if (a2ui === undefined) return;
  if (typeof a2ui !== "object" || a2ui === null || Array.isArray(a2ui)) throw new Error("a2ui");
  const bundle = a2ui as Record<string, unknown>;
  if (bundle.schemaVersion !== 1) throw new Error("a2ui.schemaVersion");
  if (bundle.cardFaces !== undefined) {
    if (typeof bundle.cardFaces !== "object" || bundle.cardFaces === null || Array.isArray(bundle.cardFaces)) {
      throw new Error("a2ui.cardFaces");
    }
    for (const [id, face] of Object.entries(bundle.cardFaces as Record<string, unknown>)) {
      checkFace(face, id);
    }
  }
  if (bundle.cardDetails !== undefined) {
    if (typeof bundle.cardDetails !== "object" || bundle.cardDetails === null || Array.isArray(bundle.cardDetails)) {
      throw new Error("a2ui.cardDetails");
    }
    for (const [id, detail] of Object.entries(bundle.cardDetails as Record<string, unknown>)) {
      checkDetail(detail, id);
    }
  }
}

function hostFromUrl(url: unknown): string | undefined {
  if (typeof url !== "string") return undefined;
  const host = url.replace(/^https?:\/\//i, "").split("/")[0]?.replace(/^www\./i, "");
  return host && HOST_ONLY.test(host) ? host : undefined;
}

function periodText(capPeriod: unknown): string {
  switch (capPeriod) {
    case "STATEMENT_CYCLE":
      return "Statement cycle";
    case "QUARTER":
      return "Calendar quarter";
    case "CARD_YEAR":
      return "Card year";
    default:
      return "Calendar month";
  }
}

/** Builds deterministic A2UI face & detail templates for featured catalogue cards when absent. */
export function attachDefaultA2ui(catalog: Record<string, unknown>): Record<string, unknown> {
  if (catalog.a2ui !== undefined) return catalog;
  const cards = (catalog.cards ?? []) as Record<string, unknown>[];
  const cardFaces: Record<string, unknown> = {};
  const cardDetails: Record<string, unknown> = {};

  for (const card of cards) {
    const id = String(card.id ?? "");
    if (!id) continue;
    const baseHex = typeof card.artColor === "string" && HEX_COLOR.test(card.artColor) ? card.artColor : "#1B1B1F";
    const accentHex = typeof card.artAccentColor === "string" && HEX_COLOR.test(card.artAccentColor) ? card.artAccentColor : "#5E5B7D";
    const rules = (card.upiRules ?? []) as Record<string, unknown>[];
    const maxRate = rules.reduce((best, r) => Math.max(best, Number(r.ratePercent ?? 0)), 0);

    if (typeof card.artColor === "string" && HEX_COLOR.test(card.artColor)) {
      cardFaces[id] = {
        schemaVersion: 1,
        orientation: card.portrait === true ? "PORTRAIT" : "LANDSCAPE",
        gradientStops: [baseHex, accentHex, "#1B1B1F"],
        gradientAngleDeg: card.portrait === true ? 160 : 135,
        motif: typeof card.artMotif === "string" && MOTIFS.has(card.artMotif) ? card.artMotif : "CLASSIC",
        badges:
          maxRate > 0
            ? [{ slot: "TOP_END", label: `Up to ${maxRate}%`, tone: "TERTIARY" }]
            : [],
        typography: {
          issuerScale: "STANDARD",
          nameScale: "STANDARD",
          networkScale: "STANDARD",
          showChip: card.kind !== "BANK_ACCOUNT",
          showLast4: true,
        },
      };
    }

    const sections: Record<string, unknown>[] = [];
    if (rules.length > 0) {
      const topRule = rules[0];
      sections.push({
        type: "rate_callout",
        title: "Headline Reward Rate",
        rateText: `${topRule.ratePercent}%`,
        subtitle: typeof topRule.note === "string" && isSafeText(topRule.note, 150) ? topRule.note : undefined,
        tone: "TERTIARY",
      });
      if (typeof topRule.monthlyCap === "number" && topRule.monthlyCap > 0) {
        sections.push({
          type: "cap_progress",
          title: "Reward Cap",
          capLabel: `Rs ${Math.round(topRule.monthlyCap)}`,
          periodLabel: periodText(card.capPeriod),
          sharedHint: typeof topRule.capGroup === "string" ? "Shared across linked card rules" : undefined,
        });
      }
      const tiers = (topRule.tiers ?? []) as Record<string, unknown>[];
      if (tiers.length > 0 && tiers.length <= 8) {
        sections.push({
          type: "tier_table",
          title: "Spend Tiers",
          rows: tiers.map((t) => ({
            thresholdLabel: `From Rs ${Math.round(Number(t.fromSpend ?? 0))}`,
            rateLabel: `${t.ratePercent}%`,
          })),
          retroactiveNote: topRule.tiersRetroactive === true ? "Higher tier applies retroactively for the card year." : undefined,
        });
      }
    }
    const excluded = ((card.excluded ?? []) as string[]).filter((c) => isSafeText(c, 40)).slice(0, 12);
    const excludedMccs = (card.excludedMccs ?? []) as string[];
    if (excluded.length > 0 || excludedMccs.length > 0) {
      sections.push({
        type: "excluded_mcc_chips",
        title: "Excluded Categories & MCCs",
        categories: excluded,
        mccCount: Math.min(excludedMccs.length, 500),
      });
    }
    const src = (card.source ?? (rules[0]?.source as Record<string, unknown> | undefined)) as Record<string, unknown> | undefined;
    sections.push({
      type: "terms_metadata",
      sourceHost: hostFromUrl(src?.url),
      checkedOn: typeof src?.checkedOn === "string" && isSafeText(src.checkedOn, 24) ? src.checkedOn : undefined,
      verified: src?.verified === true,
      disclaimer: "Verify issuer MITC before large spends.",
    });

    if (sections.length > 0) {
      cardDetails[id] = { schemaVersion: 1, sections };
    }
  }

  return {
    ...catalog,
    a2ui: {
      schemaVersion: 1,
      cardFaces,
      cardDetails,
    },
  };
}
