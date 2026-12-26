# CashbackPicker privacy policy (draft)

Source text for https://raghavsatyadev.github.io/projects/cashbackpicker/privacy/ (to publish in the
`raghavsatyadev.github.io` repo, styled like `projects/jobfinder/privacy/`). Drafted 2026-12-06 for
the Play v1 build. Fill in the contact email before publishing.

---

**CashbackPicker privacy policy**

Last updated: [date of publishing]

CashbackPicker is an Android app by Raghav Satyadev that recommends which of your cards or UPI apps
to pay with. This policy explains what the app reads, what stays on your phone, and the little that
leaves it.

**No account.** CashbackPicker has no sign-up, no login and no account of any kind.

**What stays on your phone.** The cards you add, the UPI apps you pick, your payment history, cap
totals, settings and any CSV file you export are stored only on your phone. They are not backed up
to the cloud by the app and are never sent to us or anyone else. Uninstalling the app or clearing its
data deletes them.

**Payment notifications (optional).** If you turn on automatic tracking and give the app
notification access, CashbackPicker reads notifications from UPI and bank apps to find card
payments, and uses them only to keep your cashback cap totals up to date. Other notifications are
ignored. Notifications are processed on your phone and never sent anywhere. You can turn this off at
any time in the app or in Android's notification access settings.

**QR codes and links.** With your permission the app uses the camera to read QR codes. The camera is
on only while the scanner is open; pictures are read on your phone and are never saved or sent. If
you do not allow the camera, Google's code scanner in Google Play services opens instead and gives
the app only the decoded text. You can also pick a photo of a QR code, which is read on your phone.

**Payments.** CashbackPicker never takes, holds or processes payments. When you choose how to pay,
it opens your own UPI app, and you scan the code again and pay there. If you pasted or shared a
payment link, that link is passed to the app you chose. If you tap a copy button, the amount or UPI
ID goes to your phone's clipboard and nowhere else.
That app's own privacy policy applies to the payment.

**What leaves your phone.**

- *Card catalogue.* The app downloads a signed list of card reward rules (rates, caps,
  exclusions) from our server, hosted on Cloudflare. To make sure only the genuine app gets it, the
  app sends an Android Key Attestation certificate once, which the server checks and discards; it
  then receives a short-lived access token. The server keeps no record of you, your device or your
  requests; Cloudflare counts requests per IP address for a short time to stop abuse. No personal,
  card or payment data is ever sent.
- *Google ML Kit.* The QR scanner and photo scanning use Google ML Kit, which sends diagnostic and
  performance data to Google. See https://developers.google.com/ml-kit/android-data-disclosure.

**No ads, analytics or tracking.** The app has no advertising, no analytics SDK of ours and no
cross-app tracking. We do not sell or share data.

**Children.** CashbackPicker is meant for adults who hold credit cards and is not directed at
children under 18.

**Changes.** If this policy changes, the new version will be posted on this page with a new date.

**Contact.** Questions: [developer email] or https://github.com/raghavsatyadev/CashbackPicker/issues
