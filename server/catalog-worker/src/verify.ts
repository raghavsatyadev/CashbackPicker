// Checks an attestation chain from the app and decides whether it earns a token.
//
// Release path: chain ends at a Google root, no serial is revoked, the key lives in TEE or
// StrongBox, the challenge is ours and fresh, and attestationApplicationId names ALLOWED_PACKAGE
// signed only by RELEASE_SIGNERS.
// Debug path (emulator): when every signer digest is in ALLOW_DEBUG_SIGNERS, a non-Google root and
// software-level keys are accepted and the ".debug" package is allowed. Revocation and the
// challenge are still checked.
// Certificate validity dates are not checked: attestation leaf certs often carry odd dates
// (epoch start or the device's clock), and Google's own guidance relies on the revocation list.

import { b64urlEncode } from "./b64.ts";
import { KEY_DESCRIPTION_OID, SECURITY_TEE, parseKeyDescription, type KeyDescription } from "./attestation.ts";
import { checkChallenge } from "./challenge.ts";
import { equalBytes } from "./der.ts";
import { sha256 } from "./hmac.ts";
import { parseCertificate, verifySignedBy, type Certificate } from "./x509.ts";

export interface VerifyConfig {
  roots: Certificate[];
  revoked: Set<string>;
  hmacSecret: string;
  now: number;
  allowedPackage: string;
  releaseSigners: string[];
  debugSigners: string[];
}

export type VerifyResult =
  | { ok: true; packageName: string; keyHash: string; debug: boolean }
  | { ok: false; reason: string };

const fail = (reason: string): VerifyResult => ({ ok: false, reason });

export async function verifyChain(chainDer: Uint8Array[], cfg: VerifyConfig): Promise<VerifyResult> {
  if (chainDer.length < 2 || chainDer.length > 10) return fail("chain-length");
  let certs: Certificate[];
  try {
    certs = chainDer.map(parseCertificate);
  } catch {
    return fail("chain-parse");
  }
  for (let i = 0; i < certs.length - 1; i++) {
    if (!(await verifySignedBy(certs[i], certs[i + 1]))) return fail("chain-signature");
  }
  if (certs.some((c) => cfg.revoked.has(c.serialHex))) return fail("revoked");
  const top = certs[certs.length - 1];
  const googleRoot = await endsAtRoot(top, cfg.roots);

  let kd: KeyDescription | null = null;
  try {
    const ext = certs.find((c) => c.extensions.has(KEY_DESCRIPTION_OID))?.extensions.get(KEY_DESCRIPTION_OID);
    if (ext) kd = parseKeyDescription(ext);
  } catch {
    return fail("key-description-parse");
  }
  if (!kd) return fail("no-key-description");
  const challenge = await checkChallenge(cfg.hmacSecret, kd.challenge, cfg.now);
  if (challenge !== "ok") return fail("challenge-" + challenge);
  if (!kd.appId || kd.appId.signerDigests.length === 0) return fail("no-app-id");

  const signers = kd.appId.signerDigests;
  const names = kd.appId.packages.map((p) => p.name);
  const debug = cfg.debugSigners.length > 0 && signers.every((d) => cfg.debugSigners.includes(d));
  const release = cfg.releaseSigners.length > 0 && signers.every((d) => cfg.releaseSigners.includes(d));
  if (!debug && !release) return fail("signer");
  if (!debug) {
    if (!googleRoot) return fail("root");
    if (kd.securityLevel < SECURITY_TEE) return fail("security-level");
  }
  const allowed = debug ? [cfg.allowedPackage, cfg.allowedPackage + ".debug"] : [cfg.allowedPackage];
  const packageName = names.find((n) => allowed.includes(n));
  if (!packageName) return fail("package");
  return { ok: true, packageName, keyHash: b64urlEncode(await sha256(certs[0].spki)), debug };
}

/** True when [top] is a Google root or was signed by one. */
async function endsAtRoot(top: Certificate, roots: Certificate[]): Promise<boolean> {
  for (const r of roots) {
    if (equalBytes(top.spki, r.spki)) return true;
    if (await verifySignedBy(top, r)) return true;
  }
  return false;
}
