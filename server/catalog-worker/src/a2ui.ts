// Bounded A2UI v2 dynamic node-tree schema validation and deterministic generator for the Worker.
// Mirrors composeApp/.../a2ui/A2uiSchema.kt: strictly whitelisted Compose UI primitives only,
// bounded depth (<=6) and node count (<=64), zero arbitrary code, URLs, or scripts.

const A2UI_VERSION = 2;
const MAX_DEPTH = 6;
const MAX_NODES = 64;
const HEX_COLOR = /^#[0-9A-Fa-f]{6}$/;
const FORBIDDEN = ["http://", "https://", "javascript:", "data:", "<script", "</script"];
const ORIENTATIONS = new Set(["AUTO", "LANDSCAPE", "PORTRAIT"]);
const MOTIFS = new Set(["CLASSIC", "PRISM", "METAL", "SPLIT"]);
const TONES = new Set(["PRIMARY", "SECONDARY", "TERTIARY", "NEUTRAL", "ON_CARD", "ON_CARD_MUTED", "ON_LIGHT_CARD", "ON_LIGHT_CARD_MUTED"]);
const ALIGNS = new Set(["START", "CENTER", "END", "SPACE_BETWEEN"]);
const ROLES = new Set(["OVERLINE", "CAPTION", "BODY", "TITLE", "HEADLINE"]);
const WEIGHTS = new Set(["NORMAL", "MEDIUM", "SEMIBOLD", "BOLD"]);

function isSafeText(v: unknown, maxLen: number): v is string {
  if (typeof v !== "string" || v.length > maxLen) return false;
  for (let i = 0; i < v.length; i++) {
    const code = v.charCodeAt(i);
    if (code < 0x20 && code !== 0x0a) return false;
  }
  const lower = v.toLowerCase();
  return !FORBIDDEN.some((tok) => lower.includes(tok));
}

function checkNodeTree(root: unknown, id: string): void {
  let count = 0;
  function walk(node: unknown, depth: number): void {
    if (depth > MAX_DEPTH) throw new Error(`a2ui ${id} depth`);
    if (typeof node !== "object" || node === null || Array.isArray(node)) throw new Error(`a2ui ${id} node`);
    count++;
    if (count > MAX_NODES) throw new Error(`a2ui ${id} node count`);
    const n = node as Record<string, unknown>;
    switch (n.type) {
      case "column":
      case "row": {
        if (n.align !== undefined && !ALIGNS.has(String(n.align))) throw new Error(`a2ui ${id} align`);
        const children = (n.children ?? []) as unknown[];
        if (!Array.isArray(children) || children.length > (n.type === "column" ? 24 : 12)) throw new Error(`a2ui ${id} children`);
        children.forEach((c) => walk(c, depth + 1));
        break;
      }
      case "card": {
        if (n.tone !== undefined && !TONES.has(String(n.tone))) throw new Error(`a2ui ${id} card tone`);
        const children = (n.children ?? []) as unknown[];
        if (!Array.isArray(children) || children.length > 20) throw new Error(`a2ui ${id} card children`);
        children.forEach((c) => walk(c, depth + 1));
        break;
      }
      case "text":
        if (!isSafeText(n.text, 240)) throw new Error(`a2ui ${id} text`);
        if (n.role !== undefined && !ROLES.has(String(n.role))) throw new Error(`a2ui ${id} text role`);
        if (n.tone !== undefined && !TONES.has(String(n.tone))) throw new Error(`a2ui ${id} text tone`);
        if (n.weight !== undefined && !WEIGHTS.has(String(n.weight))) throw new Error(`a2ui ${id} text weight`);
        break;
      case "badge":
        if (!isSafeText(n.label, 32) || String(n.label).trim().length === 0) throw new Error(`a2ui ${id} badge`);
        if (n.tone !== undefined && !TONES.has(String(n.tone))) throw new Error(`a2ui ${id} badge tone`);
        break;
      case "chip_flow":
        if (!Array.isArray(n.chips) || n.chips.length === 0 || n.chips.length > 20 || !n.chips.every((c) => isSafeText(c, 48) && String(c).trim().length > 0)) {
          throw new Error(`a2ui ${id} chip_flow`);
        }
        break;
      case "kv_row":
        if (!isSafeText(n.label, 80) || !isSafeText(n.value, 48)) throw new Error(`a2ui ${id} kv_row`);
        if (n.valueTone !== undefined && !TONES.has(String(n.valueTone))) throw new Error(`a2ui ${id} kv_row tone`);
        break;
      case "progress":
        if (!isSafeText(n.label, 80) || !isSafeText(n.valueLabel, 48) || typeof n.progress !== "number" || n.progress < 0 || n.progress > 1) {
          throw new Error(`a2ui ${id} progress`);
        }
        break;
      case "emv_chip":
      case "divider":
      case "spacer":
        break;
      default:
        throw new Error(`a2ui ${id} unknown node type ${String(n.type)}`);
    }
  }
  walk(root, 0);
}

export function validateA2uiBundle(a2ui: unknown): void {
  if (a2ui === undefined) return;
  if (typeof a2ui !== "object" || a2ui === null || Array.isArray(a2ui)) throw new Error("a2ui");
  const bundle = a2ui as Record<string, unknown>;
  if (bundle.schemaVersion !== A2UI_VERSION) throw new Error("a2ui.schemaVersion");
  if (bundle.cardFaces !== undefined) {
    for (const [id, raw] of Object.entries(bundle.cardFaces as Record<string, Record<string, unknown>>)) {
      if (raw.schemaVersion !== A2UI_VERSION) throw new Error(`a2ui face ${id} schemaVersion`);
      if (raw.orientation !== undefined && !ORIENTATIONS.has(String(raw.orientation))) throw new Error(`a2ui face ${id} orientation`);
      if (!Array.isArray(raw.gradientStops) || raw.gradientStops.length < 2 || raw.gradientStops.length > 4 || !raw.gradientStops.every((c) => typeof c === "string" && HEX_COLOR.test(c))) {
        throw new Error(`a2ui face ${id} gradientStops`);
      }
      if (raw.motif !== undefined && !MOTIFS.has(String(raw.motif))) throw new Error(`a2ui face ${id} motif`);
      checkNodeTree(raw.root, `face:${id}`);
    }
  }
  if (bundle.cardDetails !== undefined) {
    for (const [id, raw] of Object.entries(bundle.cardDetails as Record<string, Record<string, unknown>>)) {
      if (raw.schemaVersion !== A2UI_VERSION) throw new Error(`a2ui detail ${id} schemaVersion`);
      checkNodeTree(raw.root, `detail:${id}`);
    }
  }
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

function buildDefaultFaceNode(maxRate: number, showChip: boolean, lightCard: boolean): Record<string, unknown> {
  const ink = lightCard ? "ON_LIGHT_CARD" : "ON_CARD";
  const muted = lightCard ? "ON_LIGHT_CARD_MUTED" : "ON_CARD_MUTED";
  return {
    type: "column",
    align: "SPACE_BETWEEN",
    fillHeight: true,
    children: [
      {
        type: "row",
        align: "SPACE_BETWEEN",
        children: [
          { type: "text", text: "{{card.issuer}}", role: "OVERLINE", tone: muted, weight: "SEMIBOLD", uppercase: true, maxLines: 1, weightInRow: 1 },
          ...(maxRate > 0 ? [{ type: "badge", label: `Up to ${maxRate}%`, tone: lightCard ? "ON_LIGHT_CARD" : "TERTIARY", hideCompact: true }] : []),
        ],
      },
      {
        type: "column",
        spacingDp: 6,
        children: [
          ...(showChip ? [{ type: "emv_chip", hideCompact: true }] : []),
          { type: "text", text: "{{card.name}}", role: "TITLE", tone: ink, weight: "BOLD", maxLines: 2 },
          { type: "text", text: "{{card.last4}}", role: "CAPTION", tone: muted, maxLines: 1 },
        ],
      },
      {
        type: "row",
        align: "END",
        children: [{ type: "text", text: "{{card.network}}", role: "CAPTION", tone: ink, weight: "BOLD", maxLines: 1 }],
      },
    ],
  };
}

function buildKiwiNeonFace(): Record<string, unknown> {
  return {
    schemaVersion: A2UI_VERSION,
    orientation: "LANDSCAPE",
    overrideBundledArt: true,
    gradientStops: ["#76EE00", "#9DFF1A", "#68DF00"],
    gradientAngleDeg: 125,
    motif: "PRISM",
    root: {
      type: "column",
      align: "SPACE_BETWEEN",
      fillHeight: true,
      children: [
        {
          type: "row",
          align: "SPACE_BETWEEN",
          children: [
            { type: "text", text: "YES BANK", role: "OVERLINE", tone: "ON_LIGHT_CARD", weight: "BOLD", uppercase: true, maxLines: 1, weightInRow: 1 },
            { type: "text", text: "{{card.network}}", role: "TITLE", tone: "ON_LIGHT_CARD", weight: "BOLD", maxLines: 1 },
          ],
        },
        {
          type: "column",
          spacingDp: 8,
          children: [
            { type: "text", text: "{{card.last4}}", role: "BODY", tone: "ON_LIGHT_CARD", weight: "SEMIBOLD", tabular: true, maxLines: 1 },
            { type: "emv_chip", hideCompact: true },
          ],
        },
        {
          type: "row",
          align: "SPACE_BETWEEN",
          children: [
            { type: "text", text: "{{card.name}}", role: "CAPTION", tone: "ON_LIGHT_CARD_MUTED", weight: "SEMIBOLD", maxLines: 1, weightInRow: 1 },
            { type: "badge", label: "Neon 5%", tone: "ON_LIGHT_CARD", hideCompact: true },
          ],
        },
      ],
    },
  };
}

/** Builds dynamic A2UI v2 node trees for card faces and detail layouts when absent. */
export function attachDefaultA2ui(catalog: Record<string, unknown>): Record<string, unknown> {
  if (catalog.a2ui !== undefined) return catalog;
  const cards = (catalog.cards ?? []) as Record<string, unknown>[];
  const cardFaces: Record<string, unknown> = {};
  const cardDetails: Record<string, unknown> = {};

  for (const card of cards) {
    const id = String(card.id ?? "");
    if (!id) continue;
    const baseHex = typeof card.artColor === "string" && HEX_COLOR.test(card.artColor) ? card.artColor : "#1B1B1F";
    const accentHex = typeof card.artAccentColor === "string" && HEX_COLOR.test(card.artAccentColor) ? card.artAccentColor : "#2A2A35";
    const rules = (card.upiRules ?? []) as Record<string, unknown>[];
    const maxRate = rules.reduce((best, r) => Math.max(best, Number(r.ratePercent ?? 0)), 0);

    if (id === "kiwi_yes_rupay_neon") {
      cardFaces[id] = buildKiwiNeonFace();
    } else if (typeof card.artColor === "string" && HEX_COLOR.test(card.artColor)) {
      cardFaces[id] = {
        schemaVersion: A2UI_VERSION,
        orientation: card.portrait === true ? "PORTRAIT" : "LANDSCAPE",
        overrideBundledArt: false,
        gradientStops: [baseHex, accentHex, baseHex],
        gradientAngleDeg: card.portrait === true ? 160 : 135,
        motif: typeof card.artMotif === "string" && MOTIFS.has(card.artMotif) ? card.artMotif : "CLASSIC",
        root: buildDefaultFaceNode(maxRate, card.kind !== "BANK_ACCOUNT", false),
      };
    }

    const detailChildren: Record<string, unknown>[] = [];
    if (rules.length > 0) {
      const topRule = rules[0];
      detailChildren.push({
        type: "card",
        tone: "TERTIARY",
        children: [
          {
            type: "row",
            align: "SPACE_BETWEEN",
            children: [
              { type: "text", text: "Headline Reward Rate", role: "TITLE", weight: "SEMIBOLD", weightInRow: 1 },
              { type: "text", text: `${topRule.ratePercent}%`, role: "HEADLINE", weight: "BOLD", tabular: true },
            ],
          },
          ...(typeof topRule.note === "string" && isSafeText(topRule.note, 200)
            ? [{ type: "text", text: topRule.note, role: "CAPTION", maxLines: 4 }]
            : []),
        ],
      });

      const capRows: Record<string, unknown>[] = [];
      for (const r of rules.slice(0, 4)) {
        if (typeof r.monthlyCap === "number" && r.monthlyCap > 0) {
          capRows.push({
            type: "kv_row",
            label: `${r.ratePercent}% tier cap (${periodText(card.capPeriod)})`,
            value: `₹${Math.round(r.monthlyCap)}`,
            valueTone: "PRIMARY",
          });
        }
      }
      if (capRows.length > 0) {
        detailChildren.push({
          type: "card",
          tone: "NEUTRAL",
          children: [
            { type: "text", text: "Reward Caps", role: "TITLE", weight: "SEMIBOLD" },
            ...capRows,
          ],
        });
      }

      const tiers = (topRule.tiers ?? []) as Record<string, unknown>[];
      if (tiers.length > 0 && tiers.length <= 6) {
        detailChildren.push({
          type: "card",
          tone: "NEUTRAL",
          children: [
            { type: "text", text: "Annual Spend Tiers", role: "TITLE", weight: "SEMIBOLD" },
            ...tiers.map((t) => ({
              type: "kv_row",
              label: `From ₹${Math.round(Number(t.fromSpend ?? 0))}`,
              value: `${t.ratePercent}%`,
              valueTone: "TERTIARY",
            })),
          ],
        });
      }
    }

    const excluded = ((card.excluded ?? []) as string[]).filter((c) => isSafeText(c, 40)).slice(0, 12);
    const excludedMccs = (card.excludedMccs ?? []) as string[];
    if (excluded.length > 0 || excludedMccs.length > 0) {
      const chips = [...excluded, ...(excludedMccs.length > 0 ? [`${excludedMccs.length} excluded MCCs`] : [])];
      detailChildren.push({
        type: "column",
        spacingDp: 8,
        children: [
          { type: "text", text: "Excluded Categories & MCCs", role: "TITLE", weight: "SEMIBOLD" },
          { type: "chip_flow", chips },
        ],
      });
    }

    if (detailChildren.length > 0) {
      cardDetails[id] = {
        schemaVersion: A2UI_VERSION,
        root: { type: "column", spacingDp: 12, children: detailChildren },
      };
    }
  }

  return {
    ...catalog,
    a2ui: {
      schemaVersion: A2UI_VERSION,
      cardFaces,
      cardDetails,
    },
  };
}
