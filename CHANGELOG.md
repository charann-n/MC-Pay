# Changelog

All notable changes to this project are recorded here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-19

First public release.

### Added
- Pay to a contact, a mobile number, or by scanning a UPI QR code
- Offline payment routes: UPI 123PAY (IVR) and `*99#` (USSD)
- On-screen step guide over the call screen, with a close button
- Cancel payment button during IVR calls
- My QR code, payment history with search, favourites
- Check balance and change bank shortcuts, including adding a bank that is not listed
- Setup guide with a "Grant all permissions" button
- Per-payment limit of ₹10,000
- Carrier rules: USSD disabled on Jio, available on Airtel, Vi, BSNL and MTNL

### Security and privacy
- No `INTERNET` permission, no analytics, no cloud backup
- UPI IDs copied to the clipboard are marked sensitive and cleared
- Release build signed with a private key; SHA-256 published with the release
