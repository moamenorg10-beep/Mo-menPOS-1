# Release smoke checks

CI checks the signed Release APK's R8 startup on an Android 15 emulator before publishing a tag. Complete the device checks below on the actual POS hardware before distributing that release. Record the version, device, date, and result with the release.

- [ ] Install the signed Release APK over the previous release; confirm existing data and activation remain intact.
- [ ] Complete a cash sale and confirm totals, saved invoice, and receipt content.
- [ ] Print a receipt on each supported printer connection/type used by the store.
- [ ] Export a backup, restore it, and confirm representative products, invoices, and settings are present.
- [ ] Activate a test license and confirm valid, invalid, and expired-license behavior.
- [ ] Run cloud sync with the intended account and confirm changes appear on the paired device.
- [ ] Retain the matching `app-release-mapping` artifact with the release for crash deobfuscation.

## Tables, kitchen and printing (tables/kitchen plan)
Run on the real tablet with a copy of real data. Every switch below is off by default and per device; with all of them off the app must behave exactly like the previous release (first item).

- [ ] With all seven new switches off, complete a cash sale and print the receipt and a kitchen ticket: nothing changed from the previous release.
- [ ] **Multiple print stations:** add a Bluetooth, a network and a USB station (USB allows only one). Route the customer invoice, the kitchen ticket and a report to different stations. Unplug one station: the document falls back to the default printer with a warning, or waits in the queue and "reprint" works.
- [ ] **Kitchen ticket by category:** an order with items from two categories prints one ticket per station, each headed with the station name; one category alone prints the old ticket without a heading.
- [ ] **Table numbers:** open a dine-in order with a table number, hold it, and try the same number on a second order (refused). The number shows on the held invoice, the receipt and the kitchen ticket. Closing the shift with an unpaid held order shows the warning.
- [ ] **Cart autosave:** add items, send to the kitchen (ticket prints), then force-stop the app (and separately power the phone off). Reopen: the cart returns with the sent items still marked sent, the table, customer and discount; it also reappears on the kitchen display. Pay or hold an order, force-stop, reopen: the cart is empty (no stale draft). Edit a saved order and force-stop: no draft is restored. Restore a backup (or factory reset) with a draft saved: the cart is empty and no draft comes back.
- [ ] **Table map** (needs table numbers on too): add tables (round, square, rectangle) in "edit map". A free table is green; tap selects it for the current order (switches to dine-in). Long-press reserves it (yellow); tap offers open or cancel reservation. Hold an order on a table: it turns red and shows the order total (same figure as the held-invoices sheet), and tapping it restores the order and opens the cart. An open order on a table not on the map still shows as a red tile. A table with an open order cannot be renamed or deleted. Check light and dark themes, phone and tablet, and that a factory reset clears the map.
- [ ] **Kitchen batches:** send, add an item, send again (ticket headed "addition - batch 2"). Cancel a sent item: needs the returns permission and a reason, prints a cancellation ticket, and the item is not on the invoice. Stock is deducted only at payment.
- [ ] **Kitchen display:** orders from dine-in, takeaway and delivery appear oldest first; the timer turns yellow then red; set a manual time on one order; mark items ready and confirm the cashier banner and sound. Products without a prep time stay out of the estimate.
- [ ] **A4 printing:** the same report on a 58 mm, an 80 mm and the A4 system printer (the Android print dialog opens). A wide report on 58 mm prints stacked cards with the "better on A4" note.
- [ ] **Warehouse documents:** print a purchase invoice, a purchase return, a stock movement slip, a waste log, the balances and shortages sheets, and a supplier statement on the routed station and on the fallback.
- [ ] **Printer auto-discovery:** paired and unpaired Bluetooth, a network thermal and a network office printer, and a USB printer. Deny the Bluetooth permission (the scan continues without it). Confirm the guessed type with the test print and correct it by hand when wrong. Print a normal job over USB after granting the USB permission.
- [ ] Export a backup with orders that have table numbers and kitchen fields, restore it, and confirm they are intact. Restore an older backup file made before these fields: it must restore without loss.

## Performance benchmarks

The Baseline Profile and Macrobenchmark tests target the profileable `benchmark` build type. First install that variant, activate it with a benchmark-only license, and sign in with a test account containing a representative product catalog. Then run:

```bash
./gradlew :app:installBenchmark
./gradlew :app:generateBaselineProfile
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

`AppStartupBenchmark` measures cold startup. `ProductGridScrollBenchmark` measures frame timing while scrolling the POS product grid; it intentionally fails if the test account is not signed in or the POS grid is not open. Do not use production license material or customer data for benchmarking.
