// Minimal DER reader: enough of ASN.1 for X.509 certificates and the Android KeyDescription.
// Handles high tag numbers (attestationApplicationId is context tag 709) and long-form lengths.

export const CLASS_UNIVERSAL = 0;
export const CLASS_CONTEXT = 2;

export const TAG_BOOLEAN = 1;
export const TAG_INTEGER = 2;
export const TAG_BIT_STRING = 3;
export const TAG_OCTET_STRING = 4;
export const TAG_NULL = 5;
export const TAG_OID = 6;
export const TAG_ENUMERATED = 10;
export const TAG_SEQUENCE = 16;
export const TAG_SET = 17;

export interface Tlv {
  cls: number;
  constructed: boolean;
  tag: number;
  /** The whole element: header plus value. */
  raw: Uint8Array;
  value: Uint8Array;
}

export class DerError extends Error {}

/** Reads one element at [offset]; returns it and the offset just past it. */
export function readTlv(buf: Uint8Array, offset = 0): { tlv: Tlv; next: number } {
  let p = offset;
  const need = (n: number) => {
    if (p + n > buf.length) throw new DerError("truncated");
  };
  need(2);
  const first = buf[p++];
  const cls = first >> 6;
  const constructed = (first & 0x20) !== 0;
  let tag = first & 0x1f;
  if (tag === 0x1f) {
    tag = 0;
    let b: number;
    let count = 0;
    do {
      need(1);
      b = buf[p++];
      tag = tag * 128 + (b & 0x7f);
      if (++count > 4) throw new DerError("tag too long");
    } while (b & 0x80);
  }
  need(1);
  let len = buf[p++];
  if (len & 0x80) {
    const n = len & 0x7f;
    if (n === 0 || n > 4) throw new DerError("bad length");
    need(n);
    len = 0;
    for (let i = 0; i < n; i++) len = len * 256 + buf[p++];
  }
  need(len);
  const tlv: Tlv = { cls, constructed, tag, raw: buf.subarray(offset, p + len), value: buf.subarray(p, p + len) };
  return { tlv, next: p + len };
}

/** Parses [buf] as exactly one element. */
export function parse(buf: Uint8Array): Tlv {
  const { tlv, next } = readTlv(buf, 0);
  if (next !== buf.length) throw new DerError("trailing bytes");
  return tlv;
}

/** The elements inside a constructed element. */
export function children(t: Tlv): Tlv[] {
  if (!t.constructed) throw new DerError("not constructed");
  const out: Tlv[] = [];
  let p = 0;
  while (p < t.value.length) {
    const { tlv, next } = readTlv(t.value, p);
    out.push(tlv);
    p = next;
  }
  return out;
}

export function expect(t: Tlv | undefined, tag: number, cls = CLASS_UNIVERSAL): Tlv {
  if (!t || t.tag !== tag || t.cls !== cls) throw new DerError(`expected tag ${tag} class ${cls}`);
  return t;
}

export function oid(t: Tlv): string {
  const v = expect(t, TAG_OID).value;
  if (v.length === 0) throw new DerError("empty oid");
  const parts: number[] = [];
  const first = v[0];
  parts.push(first < 80 ? Math.floor(first / 40) : 2, first < 80 ? first % 40 : first - 80);
  let n = 0;
  for (let i = 1; i < v.length; i++) {
    n = n * 128 + (v[i] & 0x7f);
    if (!(v[i] & 0x80)) {
      parts.push(n);
      n = 0;
    }
  }
  return parts.join(".");
}

/** Small non-negative INTEGER or ENUMERATED as a number. */
export function int(t: Tlv): number {
  if (t.tag !== TAG_INTEGER && t.tag !== TAG_ENUMERATED) throw new DerError("not an integer");
  let n = 0;
  for (const b of t.value) n = n * 256 + b;
  if (t.value.length > 0 && t.value[0] & 0x80) throw new DerError("negative integer");
  return n;
}

/** INTEGER bytes as lowercase hex without leading zeros, the form Google's revocation list uses. */
export function intHex(t: Tlv): string {
  const v = expect(t, TAG_INTEGER).value;
  if (v.length === 0) return "0";
  return BigInt("0x" + toHex(v)).toString(16);
}

/** BIT STRING contents, without the unused-bits byte. */
export function bitString(t: Tlv): Uint8Array {
  const v = expect(t, TAG_BIT_STRING).value;
  if (v.length === 0 || v[0] !== 0) throw new DerError("unsupported bit string");
  return v.subarray(1);
}

export function toHex(b: Uint8Array): string {
  let s = "";
  for (const x of b) s += x.toString(16).padStart(2, "0");
  return s;
}

export function equalBytes(a: Uint8Array, b: Uint8Array): boolean {
  if (a.length !== b.length) return false;
  let d = 0;
  for (let i = 0; i < a.length; i++) d |= a[i] ^ b[i];
  return d === 0;
}
