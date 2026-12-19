# Contributing to MC'pay

Thanks for helping. This app deals with money, so a few rules are strict.

## Ground rules (please read)

1. **No `INTERNET` permission.** Do not add network access, analytics, ads, crash reporters or any library that does.
2. **No new permissions** without a clear discussion in an issue first.
3. **Never log or display** phone numbers, UPI IDs, names, amounts or PINs, and no `Log.*` or `println` in `app/src/main`.
4. **No real data** in code, tests, screenshots or issues. Use fake values such as `9000000001` and `user@example`.
5. **Payment safety rules must stay intact:** the transaction is saved as pending before any dial, there is no automatic retry, every payment outcome is resolved once, and the amount cap is enforced in a single place.
6. **Dial strings are built once** with `Uri.fromParts("tel", rawCode, null)`. Never pre-encode `#` or encode twice.
7. **Never commit** keystores, `keystore.properties`, `local.properties`, passwords or APK files.

## Getting started

1. Fork and clone the repository.
2. Create `local.properties` with your Android SDK path.
3. Build and test:
   ```
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ```
4. Create a branch, make a focused change, add or update tests, and run the full unit test suite. All tests must pass.
5. Open a pull request describing **what changed and why**, and how you tested it. Test on a real phone if your change touches dialing, overlays or permissions, and tell me which phone, Android version, carrier and bank you used.

## Reporting bugs and ideas

Use the issue templates. For security problems follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

Helpful reports include: app version, Android version and phone model, carrier, bank, route (IVR or USSD) and what happened. Remove all personal data first.

## Good first contributions

- Testing on other carriers and banks and reporting what works
- Translations and clearer wording
- Accessibility improvements
- More unit tests

## Code style

Kotlin with the official style, Jetpack Compose for UI, small functions, and pure logic kept separate from Android code so it can be unit tested.

## Licence

By contributing you agree that your contribution is licensed under the Apache License 2.0, like the rest of the project.
