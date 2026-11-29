// Just enough X.509 to walk an attestation chain: TBS bytes, signature, public key, serial and
// extensions, with signature checks through WebCrypto (RSA PKCS#1 v1.5 and ECDSA P-256/P-384).

import {
  CLASS_CONTEXT,
  DerError,
  TAG_BOOLEAN,
  TAG_INTEGER,
  TAG_OCTET_STRING,
  TAG_SEQUENCE,
  bitString,
  children,
  expect,
  intHex,
  oid,
  parse,
  type Tlv,
} from "./der.ts";

export interface Certificate {
  raw: Uint8Array;
  tbs: Uint8Array;
  sigAlg: string;
  signature: Uint8Array;
  serialHex: string;
  issuer: Uint8Array;
  subject: Uint8Array;
  /** SubjectPublicKeyInfo DER. */
  spki: Uint8Array;
  keyAlg: string;
  /** Named curve OID for EC keys. */
  curve: string | null;
  extensions: Map<string, Uint8Array>;
}

const RSA_KEY = "1.2.840.113549.1.1.1";
const EC_KEY = "1.2.840.10045.2.1";
const P256 = "1.2.840.10045.3.1.7";
const P384 = "1.3.132.0.34";

const SIG_ALGS: Record<string, { kind: "RSA" | "EC"; hash: string }> = {
  "1.2.840.113549.1.1.11": { kind: "RSA", hash: "SHA-256" },
  "1.2.840.113549.1.1.12": { kind: "RSA", hash: "SHA-384" },
  "1.2.840.113549.1.1.13": { kind: "RSA", hash: "SHA-512" },
  "1.2.840.10045.4.3.2": { kind: "EC", hash: "SHA-256" },
  "1.2.840.10045.4.3.3": { kind: "EC", hash: "SHA-384" },
  "1.2.840.10045.4.3.4": { kind: "EC", hash: "SHA-512" },
};

export function parseCertificate(der: Uint8Array): Certificate {
  const cert = expect(parse(der), TAG_SEQUENCE);
  const [tbsT, algT, sigT] = children(cert);
  const tbsParts = children(expect(tbsT, TAG_SEQUENCE));
  let i = 0;
  if (tbsParts[0]?.cls === CLASS_CONTEXT && tbsParts[0].tag === 0) i++; // version
  const serial = expect(tbsParts[i++], TAG_INTEGER);
  i++; // signature algorithm (repeated)
  const issuer = expect(tbsParts[i++], TAG_SEQUENCE);
  i++; // validity
  const subject = expect(tbsParts[i++], TAG_SEQUENCE);
  const spki = expect(tbsParts[i++], TAG_SEQUENCE);
  const [keyAlgT] = children(spki);
  const keyAlgParts = children(expect(keyAlgT, TAG_SEQUENCE));
  const keyAlg = oid(keyAlgParts[0]);
  const curve = keyAlg === EC_KEY && keyAlgParts[1] ? oid(keyAlgParts[1]) : null;
  const extensions = new Map<string, Uint8Array>();
  for (; i < tbsParts.length; i++) {
    const t = tbsParts[i];
    if (t.cls === CLASS_CONTEXT && t.tag === 3) {
      const [seq] = children(t);
      for (const ext of children(expect(seq, TAG_SEQUENCE))) {
        const parts = children(expect(ext, TAG_SEQUENCE));
        const id = oid(parts[0]);
        const valueT = parts[1]?.tag === TAG_BOOLEAN ? parts[2] : parts[1];
        extensions.set(id, expect(valueT, TAG_OCTET_STRING).value);
      }
    }
  }
  return {
    raw: der,
    tbs: tbsT.raw,
    sigAlg: oid(children(expect(algT, TAG_SEQUENCE))[0]),
    signature: bitString(sigT),
    serialHex: intHex(serial),
    issuer: issuer.raw,
    subject: subject.raw,
    spki: spki.raw,
    keyAlg,
    curve,
    extensions,
  };
}

function curveName(curveOid: string | null): { name: string; size: number } {
  if (curveOid === P256) return { name: "P-256", size: 32 };
  if (curveOid === P384) return { name: "P-384", size: 48 };
  throw new DerError(`unsupported curve ${curveOid}`);
}

/** ECDSA DER `SEQUENCE { r, s }` to the fixed-width r‖s WebCrypto wants. */
export function ecdsaDerToRaw(sig: Uint8Array, size: number): Uint8Array {
  const parts = children(expect(parse(sig), TAG_SEQUENCE)).map((t: Tlv) => expect(t, TAG_INTEGER).value);
  if (parts.length !== 2) throw new DerError("bad ecdsa signature");
  const out = new Uint8Array(size * 2);
  parts.forEach((v, k) => {
    let s = 0;
    while (s < v.length - 1 && v[s] === 0) s++;
    const trimmed = v.subarray(s);
    if (trimmed.length > size) throw new DerError("ecdsa integer too long");
    out.set(trimmed, k * size + (size - trimmed.length));
  });
  return out;
}

/** True when [issuer]'s key signed [cert]. */
export async function verifySignedBy(cert: Certificate, issuer: Certificate): Promise<boolean> {
  const alg = SIG_ALGS[cert.sigAlg];
  if (!alg) return false;
  try {
    if (alg.kind === "RSA") {
      if (issuer.keyAlg !== RSA_KEY) return false;
      const key = await crypto.subtle.importKey("spki", issuer.spki, { name: "RSASSA-PKCS1-v1_5", hash: alg.hash }, false, [
        "verify",
      ]);
      return await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, cert.signature, cert.tbs);
    }
    if (issuer.keyAlg !== EC_KEY) return false;
    const c = curveName(issuer.curve);
    const key = await crypto.subtle.importKey("spki", issuer.spki, { name: "ECDSA", namedCurve: c.name }, false, ["verify"]);
    return await crypto.subtle.verify({ name: "ECDSA", hash: alg.hash }, key, ecdsaDerToRaw(cert.signature, c.size), cert.tbs);
  } catch {
    return false;
  }
}
