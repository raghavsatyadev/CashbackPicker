<div align="center">

# CashbackPicker

**Scan any UPI QR code or pick a merchant to see which RuPay credit card and UPI app pays the highest cashback.**

Tracks monthly reward caps, spend milestones, and annual fee waivers locally on your Android phone with zero cloud uploads.

[![Latest Release](https://img.shields.io/github/v/release/raghavsatyadev/CashbackPicker?style=flat-square&label=Release&color=3b4cca)](https://github.com/raghavsatyadev/CashbackPicker/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-1b6b46?style=flat-square)](#install)
[![Offline](https://img.shields.io/badge/Data-On--Device%20Only-d97706?style=flat-square)](#privacy--permissions)

[Download APK](../../releases) · [What It Does](#what-it-does) · [Privacy & Permissions](#privacy--permissions)

</div>

<p align="center">
  <img src="docs/screenshots/home.png" width="23%" alt="CashbackPicker home screen with shop search, QR scan, and monthly summary">
  <img src="docs/screenshots/onboarding.png" width="23%" alt="Setup guide">
  <img src="docs/screenshots/insights.png" width="23%" alt="Monthly cashback breakdown and spend streak">
  <img src="docs/screenshots/card-detail.png" width="23%" alt="RuPay credit card cap progress and milestone tracker">
</p>

## In action

<p align="center">
  <img src="docs/media/demo.gif" alt="CashbackPicker home screen with animated UPI QR scanner hero and monthly cashback summary" width="260" />
</p>

---

## What It Does

- **Instant UPI QR and merchant ranking:** Scan any UPI QR code from the Home hero, pick a QR screenshot from your gallery, paste or share a `upi://` link, or search by shop/brand. CashbackPicker parses the payee VPA and merchant category code (MCC) and ranks every RuPay card and UPI app in your wallet by actual rupee return.
- **Setup guide and card wallet:** A short guide shows what the app does, lets you add your cards and UPI apps, asks for cap and bill alert permissions, and connects optional on-device spend import. Every step can be skipped. Browse bundled RuPay credit cards with card artwork and verified rate badges, switch card variants, track exact card and membership start dates, or add custom cards.
- **Direct UPI handoff and QR card-swipe quick log:** Opens your chosen UPI app (Kiwi, super.money, Google Pay, PhonePe, Paytm, BHIM, CRED, Amazon Pay, Tata Neu, MobiKwik) with payment details pre-filled, or logs a card swipe directly from a scanned QR.
- **On-device spend tracking and statement import:** Optional local parsing for bank SMS alerts, payment notifications, and read-only Gmail bank alerts, with clickable dismiss reason tags that teach the on-device filter immediately. Import monthly PDF card statements (including per-bank PDF password unlocking and Gmail statement PDF fetching) with strict deduplication and hybrid cashback extraction.
- **Categorized notifications:** Android notification channels grouped by importance (Important alerts, Rewards & milestones, Sync & reminders) so you can mute or tune each category in system settings.
- **Insights, What-If simulator, and Hindi UI:** Review monthly earnings, category charts, best-pick streaks, and a What-If replay against your payment history. Export logged payments to CSV at any time. Available in English and Hindi.
- **Quick launch surfaces and expressive theme:** Includes a Quick Settings tile, app-icon long-press shortcuts, an Android home screen widget, system Share Sheet targets for text and QR images, and a Light/Dark theme toggle with wallpaper dynamic colors and synced splash screen.

---

## Install

1. Open **[Releases](../../releases)** on your Android phone (Android 8.0 or newer) and download the latest `.apk` (`arm64-v8a` fits almost all modern phones).
2. Install the APK, open **CashbackPicker**, and follow the short setup guide to select the RuPay credit cards and UPI apps you use. The app never asks for card numbers, CVVs, or UPI PINs; optional last-4 digits are only used to tell your own cards apart.
3. Before paying at a shop, tap **Scan QR** (or pull down the Quick Settings tile) and tap the top recommendation to pay in that UPI app.

---

## Privacy & Permissions

CashbackPicker has no user accounts, no analytics SDKs, and no cloud sync. Your wallet, payee memory, statement passwords, and payment history stay in local storage on your phone, and the payment history is kept in an encrypted database.

- **Camera (QR scanning):** On only while the scanner is open. Frames are read on the phone and never saved or sent. If you don't allow the camera, the Google Play services code scanner opens instead, or you can pick a photo of the QR.
- **Internet:** Downloads the weekly Ed25519-signed card reward catalogue (rates and caps only). Never sends your wallet or payment history over the network.
- **Self-update (GitHub APK only):** Asks GitHub for the latest release at most once a day, and downloads and installs it only when you tap. Android then asks you to allow installs from this app. The Play Store build has neither the check nor the install permission.
- **SMS, Notifications, and Gmail (optional, off by default):** If you turn on automatic spend tracking in Settings, bank alert messages, app payment notifications, or read-only Gmail bank alerts and PDF statements are parsed on-device to update your monthly cap totals. Nothing leaves the phone.
- **Local crash and diagnostic logs (optional, off by default):** If enabled in Settings, redacted crash traces are saved locally on the device and are only shared when you explicitly review and open a GitHub issue.

<details>
<summary>Build from source &amp; developer notes</summary>

Built with Kotlin Multiplatform and Material 3 Expressive (`:composeApp` shared UI + reward engine, `:androidCMP` Android app shell). Requires JDK 21 and Android SDK 37.

```bash
git clone https://github.com/raghavsatyadev/CashbackPicker.git
cd CashbackPicker
./gradlew :androidCMP:assembleDevDebug
```

See [docs/agent-settings.md](docs/agent-settings.md) for pre-seeding wallet and history state during automated device testing.

</details>

---

## Support

My apps and tools are free and open source. If one saves you time, you can support the work:

| India (UPI) | International (GitHub Sponsors) |
| :---: | :---: |
| <a href="https://raghavsatyadev.github.io/donate/"><img src="https://raghavsatyadev.github.io/donate/upi-qr.png" width="136" alt="UPI QR code for satyadev@goaxb" /></a><br />`satyadev@goaxb` · [Open donate page](https://raghavsatyadev.github.io/donate/) | [![Sponsor on GitHub](https://img.shields.io/badge/Sponsor_on_GitHub-raghavsatyadev-1b6b46?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/raghavsatyadev)<br />One-time or monthly via GitHub Sponsors |

## License

Copyright Raghav Satyadev. Released under the MIT License.
