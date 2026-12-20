# Security Policy

MC'pay deals with payment workflows, so please report security problems privately and responsibly.

## Supported versions

Only the **latest release** receives security fixes.

## How to report a vulnerability

**Please do not open a public issue for a security problem.**

Use one of these:

1. GitHub: go to the **Security** tab of this repository and choose **Report a vulnerability** (private advisory).
2. Email: toonmatter0@gmail.com

Include what you found, steps to reproduce, the app version, your Android version and phone model, and the impact you expect. **Do not include real phone numbers, UPI IDs, PINs or bank details.** Use fake data.

## What to expect

This is a volunteer project. I aim to reply within about 1-3 days, confirm the issue, and fix serious problems as soon as I can. I will credit you in the release notes if you wish.

## Things that matter most for this app

- Anything that lets another app or a crafted QR code or link start or alter a payment
- Anything that changes the dialled string (extra `*`, `#` or `,` characters), the payee, or the amount
- Leaks of phone numbers, UPI IDs, names or amounts (logs, notifications, clipboard, backups)
- Bypass of the amount limit, or of the saved-before-dial rule
- Problems with the overlay or the Cancel payment button

## Known limitations (not vulnerabilities)

- App data is stored on the device without extra encryption of its own (see [PRIVACY.md](PRIVACY.md)).
- Android's Play Protect or restricted-settings prompts when installing outside Google Play.
- Payment results are confirmed by the user, not read automatically from the bank.

## Verifying downloads

Every release lists a SHA-256 checksum. Only install APKs from this repository's Releases page and compare the checksum before installing.
