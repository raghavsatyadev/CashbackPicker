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
  <img src="docs/screenshots/home.png" width="23%" alt="CashbackPicker home screen with QR scan and monthly earnings">
  <img src="docs/screenshots/insights.png" width="23%" alt="Monthly cashback breakdown and spend streak">
  <img src="docs/screenshots/card-detail.png" width="23%" alt="RuPay credit card cap progress and milestone tracker">
  <img src="docs/screenshots/history.png" width="23%" alt="Logged UPI payments and earned cashback history">
</p>

---

## What It Does

- **Instant UPI QR and link check:** Tap the Home scan hero or Scan QR button, pick a screenshot from your gallery, or paste/share a `upi://` link. CashbackPicker parses the payee VPA and merchant category code (MCC) and ranks every RuPay card and UPI app in your wallet by actual rupee return.
- **Card wallet and detail view:** Browse bundled RuPay credit cards with card artwork and verified rate badges, switch card variants, or add your own custom cards. Tap any card to inspect its monthly statement caps, minimum transaction thresholds, excluded MCCs, spend milestones, and annual fee waivers.
- **Direct UPI handoff:** Opens your chosen UPI app (Kiwi, super.money, Google Pay, PhonePe, Paytm, BHIM, CRED, Amazon Pay, Tata Neu, MobiKwik) with the scanned payment details pre-filled.
- **Insights, card stack, and What-If simulator:** Review monthly earnings, category charts, best-pick streaks, a swipeable card stack, and a What-If replay against your real payment history. Export logged payments to CSV at any time.
- **Quick launch surfaces and theme toggle:** Includes a Quick Settings tile, app-icon long-press shortcuts, an Android home screen widget, system Share Sheet targets for text and QR images, and a one-tap light/dark theme switcher on Home.

---

## Install

1. Open **[Releases](../../releases)** on your Android phone (Android 8.0 or newer) and download the latest `.apk` (`arm64-v8a` fits almost all modern phones).
2. Install the APK, open **CashbackPicker**, and pick the RuPay credit cards and UPI apps you already use. The app never asks for card numbers, CVVs, or UPI PINs; optional last-4 digits are only used to tell your own cards apart.
3. Before paying at a shop, tap **Scan QR** (or pull down the Quick Settings tile) and tap the top recommendation to pay in that UPI app.

---

## Privacy & Permissions

CashbackPicker has no user accounts, no analytics SDKs, and no cloud sync. Your wallet, payee memory, and payment history stay in local storage on your phone.

- **QR scanning (no camera permission needed):** Uses the Google Play services code scanner, which reads the QR in a system sheet and hands only the decoded `upi://` text to the app.
- **Internet:** Downloads the weekly Ed25519-signed card reward catalogue (rates and caps only). Never sends your wallet or payment history over the network.
- **Self-update (GitHub APK only):** Asks GitHub for the latest release at most once a day, and downloads and installs it only when you tap. Android then asks you to allow installs from this app. The Play Store build has neither the check nor the install permission.
- **SMS, Notifications, and Gmail (optional, off by default):** If you turn on automatic spend tracking in Settings, bank alert messages or read-only Gmail bank alerts are parsed on-device to update your monthly cap totals. Nothing leaves the phone.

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
