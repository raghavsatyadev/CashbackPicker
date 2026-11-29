// Android Key Attestation extension (OID 1.3.6.1.4.1.11129.2.1.17), the parts this Worker needs:
// security level, challenge and attestationApplicationId (package names + signer digests).

import {
  CLASS_CONTEXT,
  DerError,
  TAG_OCTET_STRING,
  TAG_SEQUENCE,
  TAG_SET,
  children,
  expect,
  int,
  parse,
  toHex,
} from "./der.ts";

export const KEY_DESCRIPTION_OID = "1.3.6.1.4.1.11129.2.1.17";
const TAG_APP_ID = 709;

export const SECURITY_SOFTWARE = 0;
export const SECURITY_TEE = 1;
export const SECURITY_STRONGBOX = 2;

export interface AppId {
  packages: { name: string; version: number }[];
  /** Lowercase hex SHA-256 of each signing certificate. */
  signerDigests: string[];
}

export interface KeyDescription {
  attestationVersion: number;
  securityLevel: number;
  keymasterSecurityLevel: number;
  challenge: Uint8Array;
  appId: AppId | null;
}

export function parseKeyDescription(ext: Uint8Array): KeyDescription {
  const parts = children(expect(parse(ext), TAG_SEQUENCE));
  if (parts.length < 8) throw new DerError("short KeyDescription");
  const appIdBytes =
    findExplicit(parts[7], TAG_APP_ID) ?? // hardwareEnforced (rare, but allowed)
    findExplicit(parts[6], TAG_APP_ID); // softwareEnforced (where keystore puts it)
  return {
    attestationVersion: int(parts[0]),
    securityLevel: int(parts[1]),
    keymasterSecurityLevel: int(parts[3]),
    challenge: expect(parts[4], TAG_OCTET_STRING).value,
    appId: appIdBytes ? parseAppId(appIdBytes) : null,
  };
}

/** The OCTET STRING inside `[tag] EXPLICIT` in an AuthorizationList, if present. */
function findExplicit(list: ReturnType<typeof parse>, tag: number): Uint8Array | null {
  for (const t of children(expect(list, TAG_SEQUENCE))) {
    if (t.cls === CLASS_CONTEXT && t.tag === tag) return expect(children(t)[0], TAG_OCTET_STRING).value;
  }
  return null;
}

export function parseAppId(bytes: Uint8Array): AppId {
  const [pkgSet, sigSet] = children(expect(parse(bytes), TAG_SEQUENCE));
  const packages = children(expect(pkgSet, TAG_SET)).map((p) => {
    const [name, version] = children(expect(p, TAG_SEQUENCE));
    return { name: new TextDecoder().decode(expect(name, TAG_OCTET_STRING).value), version: int(version) };
  });
  const signerDigests = children(expect(sigSet, TAG_SET)).map((d) => toHex(expect(d, TAG_OCTET_STRING).value));
  return { packages, signerDigests };
}
