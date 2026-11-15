# Step 07 - split every file larger than 500 lines (plan 3.4)

Goal: `python3 scripts/check_file_length.py` reports **zero** baseline entries for production code (`app/src/main`, `keygen`,
`baselineprofile`) and the baseline file only lists test files, if any remain.

Run `python3 scripts/check_file_length.py` to list the files. Known ones: `BackupRestorer`, `PosRepository`, `SyncMergeEngine`,
`SyncManager`, `PrinterConfig`, `BackupSerializer`, `CatalogOperations`, `CartOperations`, `CashExpenseReports`,
`StoreSalesReports`, `ReceiptBitmapRenderer`, `CallerIdComponents`, `BackupRestoreScreen`, `SyncPayloadConverter`,
`DashboardAlertsDialog`, `CartCustomerSections`, `OrdersScreen`, `CancelInvoiceDialog`, `ProductVariantDao`, `StockDao`,
`ActivationScreen`, `DrawerExtraDialogs`, and the big test files.

Technique (behaviour preserved):
- Single-class files: extract cohesive collaborators (`internal class` or `object`) and delegate; or split Compose screens into
  sub-composables in sibling files. For `PosRepository` split by aggregate into focused repositories (`OrderRepository`,
  `CatalogRepository`, `InventoryRepository`, `PartyRepository`, `ShiftRepository`...) and keep a thin `PosRepository` facade only
  if call sites are too many to migrate; prefer migrating call sites. Dao interfaces may be split into parent interfaces
  (they already compose `PosDao`).
- Re-key the moved findings in `app/detekt-baseline.xml`; run `python3 scripts/check_architecture.py --update-baseline
  --allow-increase` only when the Arabic-literal total is unchanged (code moved, not added), and
  `python3 scripts/check_file_length.py --update-baseline`.
- Large test files: split by test class / topic into several files in the same package.
- Do one file at a time and compile between files.
