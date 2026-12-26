# CashbackPicker Android: Play policy and release notes

Drafted 2026-12-06, modelled on JobFinder's `docs/store/play/policy-notes.md`. Full findings and
the ranked pre-upload change list are in the store-assistant report (`tmp/play-store/`, not kept).

## SMS permissions: not in the Play v1 build

Policy: https://support.google.com/googleplay/android-developer/answer/10208820 (read 2026-12-06).
A non-default SMS app may hold `READ_SMS` / `RECEIVE_SMS` only under a listed exception, approved
through the Permissions Declaration Form. The closest row is **"SMS-based money management"**
("apps that track and manage budget"). The policy also requires that SMS "enables the core app
functionality" and that "there's currently no alternative method".

CashbackPicker's core function is recommending a card or app before paying; SMS only keeps cap
totals right, it is optional and off by default, and notification tracking plus manual entry do the
same job. A reviewer can reasonably reject that as not core, and a rejection would hold up the
closed test (below). So v1 ships without SMS (DECISIONS 2026-12-06 [play]).

To add SMS back later (a separate release once the app is in production):

1. Keep the money-management angle front and centre in the description (cap and budget tracking).
2. Add a prominent disclosure sheet right before the SMS runtime prompt (what is read: card alerts
   from bank senders; what for: cap totals; stays on the phone; affirmative "Allow" button). Today the
   toggle calls `requestSms` directly.
3. Submit the Permissions Declaration Form as "SMS-based money management" with a demo video of
   the toggle, the disclosure, the prompt and a cap total updating.

## Notification access

No Play form, but the User Data policy's prominent disclosure applies because notifications can
carry personal data. The listener sheet (`listener_body`) already says only payment notifications
from UPI and bank apps are read, on the phone. Before upload, make sure it also says what they are
used for (cap totals) and that nothing leaves the phone, and that the user has to tap a button before
the system settings page opens.

## Gmail (`gmail.readonly`): not in v1

`gmail.readonly` is a restricted scope: public use needs OAuth app verification (privacy policy on a
verified domain, demo video, Limited Use statement) and possibly a CASA security assessment; Google
can waive the assessment only if restricted data never reaches a server, which is true here, but
that is Google's call. The release build has no real Gmail sign-in yet (`GMAIL_API_URL` is empty;
`GmailHttpClient` talks only to the local mock). v1 hides the Gmail row in Prod release; the work is
tracked in PLAN.md.

## Financial services

Play's Financial Services policy targets apps that offer loans, trading, crypto, banking or payment
processing. CashbackPicker does none: it reads a UPI QR, recommends, and opens the user's own
UPI app, where they scan the code again. Only a pasted or shared link goes through a `upi://` intent. It never holds, moves or processes money, and has no loans,
offers of credit or affiliate links. In the Financial features declaration, pick only the
"budgeting / money management tooling" style option if asked, else "My app doesn't provide any
financial features" (option names are a best guess; check the exact wording in Console). Say "recommends" everywhere; never promise cashback.

Avoid trademarks in metadata: no Google Pay, PhonePe, Paytm, CRED or bank names or logos in the
title, short description, icon, feature graphic or screenshot captions. Naming supported UPI apps
in plain text inside the full description is allowed but not needed; the current draft does not.

## Play App Signing and the catalogue Worker

Play re-signs the bundle with Google's app-signing key. Key Attestation's
`attestationApplicationId` then carries Google's certificate digest, and the Worker
(`server/catalog-worker/src/verify.ts`) rejects any signer not on its allow-list with `signer`. Before
the first test release reaches testers:

1. Enrol in Play App Signing; the `cashbackpicker` release key becomes the upload key.
2. Copy the **app signing key** SHA-256 from Play Console → Test and release → App integrity.
3. Add it to the Worker's release signers (`RELEASE_SIGNERS` / KV `signers`) and redeploy.
4. Internal app sharing uses yet another Google key; add that digest too if internal sharing is used.

Without this, every Play install fails attestation and never gets catalogue updates.

## Release format

- Upload an Android App Bundle from the SMS-free `play` build type (`:androidCMP:bundleProdPlay`,
  to add), not the APK. GitRelease is the GitHub sideload APK (with SMS and the self-updater);
  ProdRelease has no self-updater or install permission.
- A Play-signed install and a locally signed install of the same package cannot update each other
  (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Never install a Play build over the sideloaded app on
  the Mi 11X `64e3f5b9`: that needs an uninstall. Use another device or internal app sharing.
- `targetSdk` 37 meets Play's target API requirement; minSdk 26.
- AGP `9.6.0-alpha07` (same toolchain story as JobFinder); Play does not care which AGP built it.
- `versionCode` 1 / `versionName` 0.1.0 in `gradle/libs.versions.toml`; bump `versionCode` for
  every upload.

## New personal developer account: closed test first

If the account is a personal one made after 13 Nov 2023 (JobFinder's account is), the app needs a
closed test with at least 12 testers opted in for 14 days in a row before production access. Start
it as early as possible; it is the longest wait in the release.

## Store screenshots

Take them on the Prod release build with fake cards and payments (see the plan in `listing.md`). The
app has no sample mode; set up a clean wallet with made-up payments rather than a personal one.
