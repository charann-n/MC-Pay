# MC'pay
https://mc.pay-beyond.workers.dev/
**Pay with UPI on your Android phone without mobile data.**
MC'pay uses your bank's own offline UPI channels, the UPI 123PAY voice (IVR) service and the USSD service, and wraps them in a simple, modern app. It has no internet permission and no servers. Nothing leaves your phone except the normal phone calls your carrier already carries.

> **Unofficial project.** MC'pay is an independent open-source app. It is not made, endorsed or approved by NPCI, any bank, any carrier or Google. It is not a bank and it never handles your money. Your bank processes every payment.

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home">
  <img src="docs/screenshots/pay.png" width="200" alt="Pay to a number">
  <img src="docs/screenshots/payment-confirmation.png" width="200" alt="Confirm payment">
  <img src="docs/screenshots/history.png" width="200" alt="History">
</p>

## Features

- Pay to a **contact**, a **mobile number**, or by **scanning a UPI QR code**
- **My QR**: show your own UPI QR code so others can pay you
- Two offline payment routes: **IVR (123PAY voice call)** and **USSD **
- A short on-screen guide over the call screen, so you know what to press
- **Cancel payment** button during an IVR call
- Payment **history**, search and favourites, all stored only on your phone
- **Check balance** and **change bank** shortcuts
- Per-payment amount limit of **₹10,000**
- Dark "Noir" design
- **No `INTERNET` permission**, no analytics, no ads, no accounts, no cloud backup

## How it works

| Route | What the app does | What you do |
|---|---|---|
| **IVR (123PAY)** | Saves the payment as *pending*, then opens a call to the 123PAY number with the payee and amount pre-filled | Stay on the line. After that call ends your bank calls you back: press the key it asks for, then enter your UPI PIN |
| **USSD** | Saves the payment as *pending*, then dials the `ussd` code with the details pre-filled | Enter your UPI PIN in the USSD box |

Your **UPI PIN is only ever typed into the phone call or the USSD box, never into MC'pay.** When you return, the app asks whether the payment succeeded and records your answer. MC'pay never retries a payment on its own.

## Requirements

- Android 10 (API 29) or newer
- A phone with a SIM that can place calls (not a Wi-Fi-only tablet)
- A bank account with UPI that supports 123PAY and/or `ussd GSM`
- The mobile number linked to your bank account must be on the same SIM

## Install

1. Download `mcpay-<version>.apk` from the [Releases](../../releases) page.
2. **Check the file** (recommended). The SHA-256 is in the release notes. In Windows PowerShell:
   ```
   certutil -hashfile mcpay-<version>.apk SHA256
   ```
3. Open the APK on your phone. Android will ask you to allow installs from your browser or file manager.
4. Google Play Protect may warn about an app from an unknown developer. This is expected for any app installed outside Google Play. Tap **More details → Install anyway** only if you trust the source and the checksum matches.
5. Open MC'pay and follow Setup. Use **Grant all permissions** to go through the permission prompts in one go.
6. **Required on most phones:** Android restricts some permissions for apps installed outside Google Play. If a permission switch (for example **Display over other apps**) is greyed out or will not turn on, first try to enable it once. Then open **Settings → Apps → MC'pay → ⋮ (top right) → Allow restricted settings**, confirm, and grant the permission again. The ⋮ menu shows this option only after that first attempt.

## Permissions

| Permission | Why |
|---|---|
| Phone: `CALL_PHONE` | Start the IVR / USSD call for you. If you refuse it, the app opens the dial pad instead and you press call yourself |
| Phone: `ANSWER_PHONE_CALLS` | Lets the **Cancel payment** button hang up the call |
| Phone: `READ_PHONE_STATE` | Detect when a call starts and ends, to show and hide the guide |
| Display over other apps (`SYSTEM_ALERT_WINDOW`) | Show the step-by-step guide on top of the call screen |
| Camera | Scan UPI QR codes |
| Contacts (optional) | Pick a contact to pay. You can always type a number instead |
| Notifications | Remind you to confirm a payment |
| `MODIFY_AUDIO_SETTINGS` | Lower and restore call volume around IVR calls |

There is **no internet, SMS or location permission.**

## Supported banks and carriers

- **Jio:** USSD is not supported on this carrier, so the USSD route is blocked. The IVR route works.
- **Airtel, Vi, BSNL, MTNL:** both routes are available.
- Developed and tested mainly with **Bank of Baroda on Airtel** and few other . Other banks and carriers are **untested**, so results may differ. Reports are welcome.
- If your bank is not in the list, choose "My bank isn't listed" and type its name.

## Limits and safety

- Maximum **₹10,000 per payment** inside the app. Your bank's own limits also apply.
- Always check the payee name, number and amount on your bank's prompt before entering your PIN.
- If a payment shows as *Unknown* or *Failed*, **check your bank's SMS or passbook before paying again.** Cancelling a call cannot reverse a payment your bank has already accepted.
- This software is provided **as is, without warranty**. You use it at your own risk. See [LICENSE](LICENSE).

## Privacy and security

- All data (payees, amounts, history, settings) stays on your phone. See [PRIVACY.md](PRIVACY.md).
- Found a vulnerability? Please read [SECURITY.md](SECURITY.md) and report it privately.

## Build from source

You need Android Studio (recent stable version) or a JDK plus the Android SDK.

```
git clone https://github.com/charann-n/MC-Pay.git
cd MC-Pay
# create local.properties with your SDK path, for example:
# sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Release builds are signed with a private key that is **not** in this repository. Copy `keystore.properties.example` to `keystore.properties` and use your own key if you want to build a signed release.

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first. This app touches money, so there are a few firm rules.

## Credits

Built with Kotlin, Jetpack Compose, Room, DataStore, CameraX and [ZXing](https://github.com/zxing/zxing) (Apache-2.0).
Fonts: [Sora](https://github.com/sora-xor/sora-font) and [Instrument Serif](https://github.com/Instrument/instrument-serif) (SIL Open Font License 1.1).
Icons: [Lucide](https://lucide.dev) (ISC), some derived from [Feather](https://github.com/feathericons/feather) (MIT).
Full notices are in [NOTICE](NOTICE) and the [`licenses/`](licenses) folder.

## License

Apache License 2.0. See [LICENSE](LICENSE).
