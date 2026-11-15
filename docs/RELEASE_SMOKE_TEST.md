# Release smoke checks

CI checks the signed Release APK's R8 startup on an Android 15 emulator before publishing a tag. Complete the device checks below on the actual POS hardware before distributing that release. Record the version, device, date, and result with the release.

- [ ] Install the signed Release APK over the previous release; confirm existing data and activation remain intact.
- [ ] Complete a cash sale and confirm totals, saved invoice, and receipt content.
- [ ] Print a receipt on each supported printer connection/type used by the store.
- [ ] Export a backup, restore it, and confirm representative products, invoices, and settings are present.
- [ ] Activate a test license and confirm valid, invalid, and expired-license behavior.
- [ ] Run cloud sync with the intended account and confirm changes appear on the paired device.
- [ ] Retain the matching `app-release-mapping` artifact with the release for crash deobfuscation.

## Performance benchmarks

The Baseline Profile and Macrobenchmark tests target the profileable `benchmark` build type. First install that variant, activate it with a benchmark-only license, and sign in with a test account containing a representative product catalog. Then run:

```bash
./gradlew :app:installBenchmark
./gradlew :app:generateBaselineProfile
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

`AppStartupBenchmark` measures cold startup. `ProductGridScrollBenchmark` measures frame timing while scrolling the POS product grid; it intentionally fails if the test account is not signed in or the POS grid is not open. Do not use production license material or customer data for benchmarking.
