# CashbackPicker Android: Data safety answers (Play v1)

Drafted 2026-12-06 from the code, modelled on JobFinder's `docs/store/play/data-safety.md`. Re-check
before submitting and whenever a library or the catalogue Worker changes.

Play counts data as "collected" when it leaves the phone for the developer or a third party, even
if it is processed only briefly ("processed ephemerally"). Data that stays on the phone is not
collected. In v1:

- Cards, payments, settings, notification-derived payments and CSV exports stay on the phone
  (`allowBackup=false`, backup and data-extraction rules exclude everything).
- The catalogue Worker (`cashbackpicker-catalog…workers.dev`, Cloudflare) receives a Key
  Attestation certificate chain once to issue a short-lived token, then serves the signed catalogue
  over GET. It stores no per-user record: the chain is checked and dropped; the token carries a hash
  of the attestation key and an expiry; Cloudflare's rate limiter counts requests per IP in memory.
  That is device-identifying data sent to the developer, processed ephemerally, for app
  functionality and fraud prevention.
- Google's code scanner (`play-services-code-scanner`) and ML Kit barcode scanning
  (`mlkit barcode-scanning`, used by the in-app scanner and "Scan from photo") send diagnostics to Google. Source:
  https://developers.google.com/ml-kit/android-data-disclosure (lists data for the latest SDK only;
  check again for the versions in `gradle/libs.versions.toml`).
- No Gmail and no SMS in v1.

## Overview questions

- Does your app collect or share any of the required user data types? **Yes** (attestation /
  device IDs to our Worker; ML Kit diagnostics to Google).
- Is all of the user data collected by your app encrypted in transit? **Yes** (HTTPS only;
  `network_security_config` forbids cleartext in release).
- Do you provide a way for users to request that their data is deleted? **No** user data is held by
  the developer (nothing stored server-side); answer per the form's "no account / no data retained"
  option. Uninstalling or "Clear data" removes everything on the phone.

## Data types

| Category | Type | Collected | Shared | Processed ephemerally | Required | Purpose |
| --- | --- | --- | --- | --- | --- | --- |
| Device or other IDs | Device or other IDs | Yes | No | Yes | Required | App functionality; Fraud prevention, security, and compliance |
| App info and performance | Diagnostics | Yes | No | No | Required | Analytics (ML Kit, held by Google) |
| App info and performance | Other app performance data | Yes | No | No | Required | Analytics (ML Kit, held by Google) |

ML Kit's disclosure also lists device or other IDs; that is covered by the first row (add
"Analytics" to its purposes if the ML Kit page still lists IDs for these versions).

Everything else: **not collected**, including:

- Financial info (cards, payments, purchase history): stays on the phone.
- Messages (SMS, notifications): v1 reads payment notifications on the phone only; never sent.
- Personal info, location, contacts, photos and videos (a picked QR photo is decoded on the phone),
  files and docs (CSV export is written where the user chooses), app activity, web browsing,
  calendar, audio, health.

Notes:

- "Shared" is No for the Worker: Cloudflare is the developer's service provider, which Play does
  not count as sharing.
- Camera frames are not collected: the in-app scanner reads them on the phone and drops them. Without
  the camera permission Google's code scanner runs inside Google Play services and returns only the
  decoded text.
- When SMS or Gmail come back in a later release, they stay on the phone too, so the answers above
  do not change, but the Gmail OAuth verification and the SMS declaration do (see
  `policy-notes.md`).

## Permissions (Play v1 build, `play` build type)

`INTERNET`, `ACCESS_NETWORK_STATE` (catalogue download), `CAMERA` (in-app QR scanner, optional), `POST_NOTIFICATIONS` (cap and cycle
alerts), `BIND_NOTIFICATION_LISTENER_SERVICE` (optional payment-notification tracking; user turns it
on in system settings), `BIND_QUICK_SETTINGS_TILE`, app widget. `<queries>` lists only `upi://`
VIEW and eleven named UPI apps (no `QUERY_ALL_PACKAGES`). Removed from the Play build: `READ_SMS`,
`RECEIVE_SMS` and the `SMS_RECEIVED` receiver.
