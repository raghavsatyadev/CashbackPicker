<div align="center">

# CashbackPicker

**Scan any UPI QR code or pick a merchant to see which RuPay credit card and UPI app pays the highest cashback.**

Tracks monthly reward caps, spend milestones, and annual fee waivers locally on your Android phone with no account and no cloud uploads.

[![Latest Release](https://img.shields.io/github/v/release/raghavsatyadev/CashbackPicker?style=flat-square&label=Release&color=3b4cca)](https://github.com/raghavsatyadev/CashbackPicker/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-1b6b46?style=flat-square)](#install)
[![License](https://img.shields.io/badge/License-MIT-d97706?style=flat-square)](LICENSE)

[Download APK](../../releases/latest) · [What It Does](#what-it-does) · [Privacy & Permissions](#privacy--permissions)

</div>

<p align="center">
  <img src="docs/screenshots/home.png" width="23%" alt="CashbackPicker home screen with shop search, QR scan actions, and monthly summary">
  <img src="docs/screenshots/onboarding.png" width="23%" alt="Adaptive onboarding goal picker">
  <img src="docs/screenshots/insights.png" width="23%" alt="Monthly cashback breakdown, category chart, and spend streak">
  <img src="docs/screenshots/card-detail.png" width="23%" alt="RuPay credit card cap progress, statement cycle, and milestone tracker">
</p>

## In action

<p align="center">
  <img src="docs/media/demo.gif" alt="CashbackPicker tour showing Home, QR recommendation, card wallet, card detail, and Insights" width="260" />
</p>

---

## What It Does

- **Instant UPI QR and merchant ranking:** Scan a UPI QR code from the Home hero, pick a QR photo from your gallery, paste or share a `upi://` link, or search by shop name or category. CashbackPicker parses the payee VPA, merchant category code (MCC), and amount, then ranks your cards and UPI apps in rupees after caps, minimums, and exclusions. Non-RuPay credit cards are excluded from UPI QR picks with an explanation of their active network.
- **In-app CameraX QR scanner:** Decodes frames locally with ML Kit, with smooth auto-zoom, a torch toggle, and a photo picker fallback. If camera access is denied or unavailable, it falls back to Google Play services' code scanner.
- **Opens the right one of 11 UPI apps:** After a scan or a QR photo, CashbackPicker opens your winning UPI app and tells you the card to choose and the amount; you scan the same code there and pay (Google Pay, PhonePe, Paytm, BHIM, CRED, Amazon Pay, MobiKwik, Tata Neu, Kiwi, super.money, or POP UPI). UPI rules don't let another app start payments to people or unverified shops, which covers most shop QRs. A pasted or shared payment link is handed to the app, which may refuse it. You can also log a card swipe straight from the scanned QR.
- **Adaptive onboarding and card wallet:** A skippable branching setup guide highlights the steps for your goal. Manage your cards in a swipeable Credit/Debit deck with card art, variant switching, custom point values, exact card-year start dates, fee waivers, and custom cards.
- **On-device spend tracking and refund matching:** Optional local parsing for bank SMS alerts, payment notifications, and read-only Gmail bank alerts (including Gmail Trash, not Spam) with dismiss-reason learning that updates the on-device filter immediately. Card refund alerts are linked back to original purchases (up to 180 days back) to free up monthly cap space.
- **PDF statement import and encrypted password storage:** Import monthly PDF/CSV card statements directly or fetch locked statement PDFs from Gmail. Each saved PDF password is tested against locked statements when saved and stored encrypted with the Android Keystore.
- **Categorized notifications:** Two notification groups: **Important notifications** (`Bill & reward alerts`, `Detected transactions`) and **Tips & nudges** (`Important cashback tips`, `Casual nudges`), plus a standalone `Alert history scan` channel so you can mute or tune each one in Android settings.
- **Insights, What-If replay, and Hindi UI:** View monthly earned and missed cashback, category bars, best-pick streaks, cap progress tracks, and a 90-day What-If replay net of annual fees plus GST (no affiliate links). Export payments to CSV anytime, donate missing shop names through a pre-filled GitHub issue, and use the app in English or Hindi.
- **Quick surfaces and theme:** Includes a Quick Settings tile, Glance home-screen widget, app-icon shortcuts (`Scan QR`, `Paste link`, `Scan from photo`), Share Sheet targets for text and QR images, and a Light/Dark toggle with circular reveal and optional wallpaper colors.

---

## Install

1. Open **[Releases](../../releases/latest)** on your Android phone (Android 8.0 or newer) and download the APK matching your phone architecture: `arm64-v8a` fits almost all modern phones; `armeabi-v7a` and `x86_64` are also attached alongside `SHA256SUMS.txt`.
2. Install the APK and open **CashbackPicker**. On first launch the app downloads the Ed25519-signed card reward catalogue (204 cards, 11 UPI apps, and 171 merchants as of catalogue v32); no catalogue file is bundled in the APK.
3. Follow or skip the setup guide to pick the RuPay credit cards and UPI apps you use. The app never asks for UPI PINs. You can choose to keep a card's number, expiry and CVV in its details page: they are encrypted on the phone, open with your fingerprint or screen lock, hide after 60 seconds, and are never in a backup.
4. Before paying at a shop, tap **Scan QR** (or use the Quick Settings tile or widget) and tap the top pick. The UPI app opens: scan the same code there, choose the card shown and pay.

Tip: You can keep CashbackPicker updated automatically alongside other GitHub-released apps with [ReleaseDeck](https://github.com/raghavsatyadev/ReleaseDeck).

---

## Privacy & Permissions

CashbackPicker has no user accounts, no analytics SDKs, and no cloud sync. Your wallet, payee memory, and payment history stay on your phone in an encrypted Room 3 database (`cashbackpicker_encrypted.db`), and saved PDF statement passwords are encrypted with the Android Keystore.

- **Camera (QR scanning):** On only while the in-app CameraX scanner is open. Frames are decoded on the phone with ML Kit and never saved or sent. If you deny camera access, Google Play services' code scanner opens instead, or you can pick a photo.
- **Internet:** Downloads the weekly Ed25519-signed card reward catalogue (rates and caps only). Sideloaded builds also request Google Play services' unbundled ML Kit barcode model on first start. Your wallet and payment history are never sent.
- **Self-update (GitHub APK only):** Asks GitHub for the latest release at most once a day, and downloads and installs it only when you tap. Android then asks you to allow installs from this app. The Play build includes neither the check nor the install permission.
- **SMS, Notifications, and Gmail (optional, off by default):** If enabled in Settings, bank SMS alerts, payment notifications, or read-only Gmail bank alerts (including Trash, not Spam) and PDF statements are parsed on-device to update your monthly caps. Nothing leaves the phone.
- **Local diagnostic logs (optional, off by default):** If turned on in Settings, redacted crash traces are stored locally and only leave the phone when you review and open a GitHub issue.

<details>
<summary>Build from source &amp; developer notes</summary>

Built with Kotlin Multiplatform and Material 3 Expressive (`:composeApp` shared UI and reward engine, `:androidCMP` Android shell, `:baselineprofile` benchmarks). Requires JDK 21 and Android SDK 37. Because no `rules.json` is bundled in the APK, local dev builds talk to `server/catalog-worker` (`npm run seed:local` then `npm run dev:wrangler`).

```bash
git clone https://github.com/raghavsatyadev/CashbackPicker.git
cd CashbackPicker
./gradlew :androidCMP:assembleDevDebug
```

See [docs/agent-settings.md](docs/agent-settings.md) for pre-seeding wallet and history state during device testing, and [server/README.md](server/README.md) for local worker setup.

</details>

---

## Related Projects

- [WardenPlus](https://github.com/raghavsatyadev/WardenPlus): Hides Developer options and USB/wireless debugging while UPI or banking apps are open.
- [ReleaseDeck](https://github.com/raghavsatyadev/ReleaseDeck): Tracks and updates GitHub-released apps on Android and desktop.
- [AppKit](https://github.com/raghavsatyadev/AppKit): Shared Kotlin and Compose Multiplatform modules used by CashbackPicker.

## Support

My apps and tools are free and open source. If one saves you time, you can support the work:

| India (UPI) | International (GitHub Sponsors) |
| :---: | :---: |
| <a href="https://raghavsatyadev.github.io/donate/"><img src="https://raghavsatyadev.github.io/donate/upi-qr.png" width="136" alt="UPI QR code for satyadev@goaxb" /></a><br />`satyadev@goaxb` · [Open donate page](https://raghavsatyadev.github.io/donate/) | [![Sponsor on GitHub](https://img.shields.io/badge/Sponsor_on_GitHub-raghavsatyadev-1b6b46?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/raghavsatyadev)<br />One-time or monthly via GitHub Sponsors |

## License

[MIT](LICENSE)
