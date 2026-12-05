// Signer allow-list: digests of the app certificates the Worker accepts in attestation.
// Two sources, merged for each check:
//   - env (wrangler.toml vars RELEASE_SIGNERS / ALLOW_DEBUG_SIGNERS): needs a redeploy to change;
//   - KV document (binding SIGNERS, key "signers"): edited at runtime through /admin/signers.
// Role "release" is the production keystore. Role "debug" marks a debug keystore: a build signed
// with it may use the ".debug" package name. Neither role relaxes the attestation checks by itself.

export type SignerRole = "release" | "debug";

export interface SignerEntry {
  digest: string;
  role: SignerRole;
  label: string;
  addedAt?: string;
  updatedAt?: string;
}

export interface ResolvedSigner extends SignerEntry {
  source: "env" | "kv";
}

const HEX64 = /^[0-9a-f]{64}$/;
const COLON_FORM = /^([0-9a-f]{2}:){31}[0-9a-f]{2}$/;
const DOC_KEY_VERSION = 1;

/** Lowercase 64-hex digest. Accepts the colon form printed by keytool. Returns null otherwise. */
export function normalizeDigest(input: string): string | null {
  const s = input.trim().toLowerCase();
  if (HEX64.test(s)) return s;
  if (COLON_FORM.test(s)) return s.replace(/:/g, "");
  return null;
}

/** Comma-separated digests from a wrangler var. Invalid entries are dropped. */
export function splitDigests(value: string | undefined): string[] {
  return (value ?? "")
    .split(",")
    .map((s) => normalizeDigest(s))
    .filter((d): d is string => d !== null);
}

/** Strips control characters and caps the length of an operator-supplied label. */
export function sanitizeLabel(input: unknown): string {
  if (typeof input !== "string") return "";
  return input.replace(/[\u0000-\u001f\u007f]/g, " ").trim().slice(0, 80);
}

export function envSigners(releaseVar: string | undefined, debugVar: string | undefined): SignerEntry[] {
  const release = splitDigests(releaseVar).map((digest) => ({
    digest,
    role: "release" as const,
    label: "release keystore (wrangler.toml)",
  }));
  const debug = splitDigests(debugVar).map((digest) => ({
    digest,
    role: "debug" as const,
    label: "debug keystore (wrangler.toml)",
  }));
  return dedupe([...release, ...debug]);
}

/** Env entries first (they win on duplicates), then KV entries not already listed. */
export function mergeSigners(env: SignerEntry[], kv: SignerEntry[]): ResolvedSigner[] {
  const envKeys = new Set(env.map((e) => e.digest));
  return [
    ...env.map((e) => ({ ...e, source: "env" as const })),
    ...kv.filter((e) => !envKeys.has(e.digest)).map((e) => ({ ...e, source: "kv" as const })),
  ];
}

/** The two digest lists the verifier checks against. */
export function allowLists(signers: SignerEntry[]): { releaseSigners: string[]; debugSigners: string[] } {
  return {
    releaseSigners: signers.filter((s) => s.role === "release").map((s) => s.digest),
    debugSigners: signers.filter((s) => s.role === "debug").map((s) => s.digest),
  };
}

/** Parses the KV document. Anything unreadable or malformed yields an empty list. */
export function parseSignerDoc(text: string | null): SignerEntry[] {
  if (!text) return [];
  try {
    const doc = JSON.parse(text) as { version?: unknown; signers?: unknown };
    if (!doc || doc.version !== DOC_KEY_VERSION || !Array.isArray(doc.signers)) return [];
    const out: SignerEntry[] = [];
    for (const raw of doc.signers as Partial<SignerEntry>[]) {
      const digest = typeof raw?.digest === "string" ? normalizeDigest(raw.digest) : null;
      if (!digest) continue;
      if (raw.role !== "release" && raw.role !== "debug") continue;
      out.push({
        digest,
        role: raw.role,
        label: sanitizeLabel(raw.label),
        addedAt: typeof raw.addedAt === "string" ? raw.addedAt : undefined,
        updatedAt: typeof raw.updatedAt === "string" ? raw.updatedAt : undefined,
      });
    }
    return dedupe(out);
  } catch {
    return [];
  }
}

export function serializeSignerDoc(entries: SignerEntry[]): string {
  return JSON.stringify({ version: DOC_KEY_VERSION, signers: dedupe(entries) });
}

function dedupe(entries: SignerEntry[]): SignerEntry[] {
  const seen = new Set<string>();
  return entries.filter((e) => {
    if (seen.has(e.digest)) return false;
    seen.add(e.digest);
    return true;
  });
}
