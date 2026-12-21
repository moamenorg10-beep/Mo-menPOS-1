# Database Architecture & Migration Notes — Mo'men POS

## Schema Version & Freeze Status
- **Current Version:** `1` (exported to `app/schemas/com.moamen.pos.data.AppDatabase/1.json`). **Not frozen:** trial stage, no migrations; The freeze notes below apply again once the schema is re-frozen before public release.
- **Freeze point (plan 4.3):** when the owner confirms the last pre-release schema change, run `python3 scripts/check_schema_freeze.py --freeze` and commit `config/quality/schema-freeze.json`. From then on CI (`check_schema_freeze.py`) fails if the frozen JSON changes, if the database version is raised without `Migration(v, v+1)`, or if `fallbackToDestructiveMigration` appears.
- **Rule after the freeze:** any schema change must increment `version`, provide an explicit `Migration`, and add migration test coverage with `MigrationTestHelper`.
- **Done:** `User.password` is now `User.passwordHash` with `@ColumnInfo(name = "password")` (column and backup JSON key unchanged). `fieldPath` in `1.json` was edited by hand, so before freezing build once and check that `git diff app/schemas` is empty (Room regenerated the identical file), then run the freeze command above. **Frozen on 2026-11-13:** v1 is recorded in `config/quality/schema-freeze.json`, and the CI tests job fails if the schema Room exports differs from the committed `1.json`.

## Orders in memory (plan 4.1)
- `PosViewModel.loadedOrders` is a window, not the whole history. Screens that need older invoices call `OrdersWindowEffect(viewModel, owner, fromMillis)` (`0` = everything); the request is withdrawn when the screen leaves. Never export or aggregate from this window: use `*Sync` DAO queries or SQL aggregates.

## Restore safety (plan 4.4)
- `BackupOperations.restoreVerified`: pre-restore snapshot, atomic restore, `DatabaseIntegrity.problems`, automatic rollback. There is no database-file copy anywhere in the app (backups are JSON), so a WAL checkpoint is not needed.

## Key Tables & Triggers
- **Single Open Shift Constraint:** Enforced via SQLite triggers in `AppDatabase.installTriggers`.
- **Unique Document Numbering:** Handled by `NumberingDao.nextNumber` within atomic transactions.
- **Audit Logging:** Append-only in `audit_log`. Soft deletes via `isActive = false` or `deletedAt`.

## Financial & Quantity Rules
- All amounts are `Long` in qirsh.
- All quantities are `Long` in milli-units (x1000).
- Unit costs are `Long` in milli-qirsh.

## Table and kitchen fields (tables/kitchen plan, phases 3-6)
Added directly to schema v1 (the app has not shipped, so there is no Migration). Every column is nullable or has a default, so old backup files still restore.
- `products.prepTimeSeconds` (`Int?`): prep time in seconds. `NULL` = the product is left out of the prep-time estimate.
- `orders` and `held_invoices`: `tableNumber` (`String?`, letters, digits and `-`, up to 12 characters, stored in canonical form by `TableNumbers.canonical`) and `prepSecondsOverride` (`Int?`, the chef's manual time for this order).
- `order_items` and `held_invoice_items`: `kitchenBatch` (`Int`, default 0 = not sent), `kitchenStatus` (`NEW` / `PREPARING` / `READY`, default `NEW`), `kitchenSentAt`, `kitchenReadyAt`, `kitchenCancelledAt` (`Long?`).
- **Open order = held invoice.** Sent lines live in the cart (memory) until the order is held or paid, so the kitchen fields exist on both the held and the paid tables. A table number may be used by one held invoice at a time: `HeldInvoiceDao.insertHeldInvoiceWithItemsIfTableFree` checks and saves in one transaction.
- **Cancelled after sending:** the line stays visible with `kitchenCancelledAt`, needs the returns permission and a reason, and is written to `audit_log` (`KITCHEN_ITEM_CANCEL`) first. Cancelled lines are filtered out (`KitchenBatches.activeLines`) before checkout, so totals, stock deduction, returns and reports never see them.
- **Value rules:** `KitchenItemStatus` in `DbValues`; the allowed values and the non-negativity of `kitchenBatch`, `prepTimeSeconds` and `prepSecondsOverride` are enforced by `installValueTriggers`. `NULL` passes.
- **Backup / restore:** all of these fields are written and read (`BackupSerializerSectionsA/B`, `BackupSectionsSales`, `BackupSectionsCatalog`). A missing key (old backup) takes the default; a bad value is cleaned on restore (unknown status becomes `NEW`, negative numbers become 0 or `NULL`). `FORMAT_VERSION` was not raised.
- **Sync:** the merge engine works from `PRAGMA table_info`, so the fields travel with `products`, `orders` and `order_items`. Held invoices are `LOCAL_ONLY`. Because `orders` uses `STATUS_ONLY_CHANGES` and its items `IMMUTABLE_AFTER_CREATE`, kitchen status changes after creation do not sync between devices (the kitchen display runs on the same tablet).
- **`1.json` was edited by hand** for these columns (the `identityHash` is the old one, because only Room computes it). The first Gradle build rewrites the file. Then commit Room's version (the CI artifact `room-schema` of the failed "Room schema export must match the committed JSON" step has it) and run `python3 scripts/check_schema_freeze.py --freeze`, otherwise the freeze check and `Phase8SchemaFreezeTest` fail. A device that ran an older test build must be reinstalled or have its app data cleared, because Room refuses a changed schema under the same version.

## Cart draft (tables/kitchen plan, phase 13)
- `cart_drafts` holds the current unpaid cart so it survives a crash or power loss. One fixed row (`id = 1`): `payload` (JSON from `CartDrafts.encode`, with its own `v`) and `savedAt`. No foreign keys: `CartDrafts.toCartItems` drops lines whose product (or size) was deleted or renamed. Only used when the per-device setting `enableCartDraft` is on.
- Added directly to schema v1 (the app has not shipped, so no Migration); the freeze was re-recorded. `1.json` was edited by hand again (old `identityHash`): the first Gradle build rewrites it, then commit Room's version and run `python3 scripts/check_schema_freeze.py --freeze`.
- **Sync:** `LOCAL_ONLY`. **Backup:** not included (no section in `FullBackupData`). **Restore / factory reset:** `BackupDao.clearTablesForRestore` empties it (and `clearAllTables()` does too).
- The single row is enforced by `RoomCartDraftStore` (always writes `id = 1`), not by a trigger.
- The old `filesDir/cart_draft.json` is deleted once on the first start (`CartDraftStore.deleteLegacyFile`); nothing is imported from it.

## Multi-rate tax (Aronium gap plan, phase 1)
Design and numeric examples: `docs/TAX_MODEL.md`. All columns were added directly to schema v1 (the app has not shipped, so no Migration); the freeze was re-recorded and `1.json` was edited by hand (old `identityHash`): the first Gradle build rewrites it, then commit Room's version and run `scripts/check_schema_freeze.py --freeze`.
- `tax_rates`: `name`, `kind` (`PERCENT` = basis points, 1400 = 14%, or `FIXED` = qirsh per unit), `rateValue`, `isDefault`, `isActive`, `uuid`, `deletedAt`, `updatedAt`. One effective default row (`TaxRate.pickDefault`: newest `updatedAt`, then highest id). Soft delete only. **Sync:** last write wins, listed in `TABLE_DEPENDENCY_ORDER` before `products`; `products.taxRateId` is resolved by uuid through `SyncForeignKeys`. **Backup:** own section, old backup files without it restore with an empty table and the default row is recreated from the legacy rate.
- `products`: `taxRateId` (`Long?`, null = default rate) and `priceIncludesTax` (default 0). With both at their defaults nothing changes for an existing store.
- `products.scalePlu` (`String?`): the product code printed on a scale label (module `SCALE_BARCODE`), stored **without leading zeros** (`ScaleBarcodeParser.normalizePlu`), so `00123` and `123` are the same code. Unique among active products: `CatalogDao.countOtherProductsWithScalePlu` is checked before add, edit and add-with-variants (`PosRepository.isScalePluTaken`), and the save fails with `SCALE_PLU_TAKEN_ERROR`; no database index (a soft-deleted or deactivated product may keep its code). The label format (two-digit prefix range 0–99, default 20–29; 4 to 6 PLU digits, default 5; the value takes the rest of the 13 digits) is a store setting, not a column: `AppSettings.scaleBarcodePrefixFrom`, `scaleBarcodePrefixTo`, `scaleBarcodePluDigits`, read through `AppSettings.scaleBarcodeConfig()`. **Sync/backup:** the column travels with `products`; the settings are per device.
- `orders.taxExempt` (default 0): the whole invoice is exempt. Checkout refuses (returns -1) an exempt invoice without a reason; the reason is written to `audit_log` as `TAX_EXEMPT` in the same transaction.
- `order_items`: tax snapshot `taxKind` (empty = legacy invoice without a snapshot), `taxValue`, `taxName`, `taxNetAmount`, `taxAmount`, `priceIncludesTax`. Checkout verifies that the sum of line tax equals the invoice tax before committing.
- `return_items`: `refundTaxAmount`, `taxKind`, `taxValue`, `taxName`, copied from the original line, so a later rate change never changes what a return refunds. Partial returns use cumulative differences (`RefundCalculator.refundTax` with `alreadyReturned`) so the pieces add up to the original sale exactly.
- Legacy invoices (no snapshot) keep the proportional logic with the rate recorded on the invoice.

## Action permissions (Aronium gap plan, phase 2)
Design: `docs/ACTION_PERMISSIONS.md`. Added directly to schema v1 (no Migration); the freeze was re-recorded and `1.json` edited by hand.
- `users.actionPermissions TEXT NULL`: comma-separated `ActionPermission` keys. NULL = follow the role template, empty = no action permission, unknown keys ignored on read. **Sync:** travels with the user row (column-driven converter). **Backup:** `actionPermissions` in the users section; old files without it restore as NULL.
- `audit_log` actions `MANAGER_OVERRIDE`, `MANAGER_OVERRIDE_DENIED` (entity `override`, `userId` = requester, `details` = `OverrideAuditRecord`) and `USER_PERMISSIONS_CHANGE` (entity `users`).
- Settings outside the database: `enableActionPermissions` (default off) and `discountLimitPercent` (0 = no limit) in `AppSettings`.

## Per-device settings outside the database
These are not part of the backup file and do not travel with a restore on another device.
- `momen_pos_app_feature_settings` (`AppSettings`): the feature switches `enableMultiPrintStations`, `enableTableNumbers`, `enableKitchenBatches`, `enableKitchenDisplay`, `enableCartDraft`, `enableA4Printing`, `enableWarehousePrinting`, `enableAutoDiscovery`. All default to off; turning one off hides the feature and restores the old behaviour, the database columns stay.
- `momen_pos_printer_prefs`: the printer settings, the extra print stations (`PrintStationStore`, JSON, at most 8), the routing table (`PrintRoutingStore`) and the failed-print queue index. The queue bytes are files under `filesDir/print_queue` (at most 30 failed and 20 done entries). Factory reset clears these preferences (`factoryReset`, `factoryResetApp`); restoring a backup does not.

## Stock item barcode (barcode coverage plan)
- `stock_items.barcode TEXT` (nullable, unique index `index_stock_items_barcode`). `NULL` = no barcode; the app normalises blank input to `NULL` (`Barcodes.normalize`), so many items can have none.
- Uniqueness is also enforced **across** `products`, `product_variants`, `unit_conversions` and `stock_items` by `BarcodeDao.isBarcodeTaken(..., exceptStockItemId)` before every save.
- **Exception: a simple product and its linked stock item are the same item.** A SIMPLE/BATCH product (`products.stockItemId`) and its stock item may carry the **same** barcode. `isBarcodeTaken` takes `exceptStockItemId` (saving a product: pass its `stockItemId`) and `exceptProductsOfStockItemId` (saving a stock item: pass its own id). Any other clash (product vs product, vs variant, vs unit conversion, vs an unlinked stock item) is still rejected. `createProductWithStock` copies the product barcode to the new stock item; `CatalogDao.followProductBarcode` carries a later product-barcode edit to the stock item when the two were equal (or the stock item had none); a stock item with its own different barcode is left alone. The inventory scan (`StockOperations.resolveBarcode`) also falls back to the linked product's barcode, so older data whose stock item has no barcode still resolves. No schema change.
- Added directly to schema v1 (the app has not shipped, so no Migration); the freeze was re-recorded. `1.json` was edited by hand (old `identityHash`): the first Gradle build rewrites it, then commit Room's version and run `python3 scripts/check_schema_freeze.py --freeze`. Devices that already hold a v1 database need their app data cleared or a reinstall.
- **Sync:** the column travels with the row; on a barcode collision between devices `SyncMergeRowApplier` nulls the incoming barcode (same rule as `products`). **Backup:** `stock_items[].barcode` (old files without it restore as no barcode).
- Receipt barcode: Code128-B of `orderNumber`, drawn by `ReceiptBarcode` at the bottom of the image receipt; toggle `PrinterSettings.receiptShowBarcode` (default on).

## Stock count and reorder (Aronium gap plan, phase 5)
- `stock_counts` and `stock_count_lines`: see `docs/STOCK_COUNT.md`. Both are `LOCAL_ONLY` in `SyncPolicy` and belong to the `STOCK_COUNT` module in `FeatureCatalog`; `stock_count_lines.itemId` has no FK on purpose (items are soft-deleted and the approval checks existence).
- `stock_items.preferredQty INTEGER NOT NULL DEFAULT 0` (milli-units, `NON_NEGATIVE` rule) and `stock_items.supplierId INTEGER` (nullable, no FK; sync maps it through `suppliers.supplierUuid`, suppliers are applied before stock items).
- Backup: new sections `stockCounts` / `stockCountLines`; `stock_items[].preferredQty` / `supplierId` (old files restore as 0 / none).

## Schema contract for phases 3 to 9
Eleven tables and fourteen columns were added to schema v1 in one change (promotions, price lists, customer discounts, payment types, order payments, payment allocations, customer groups, loyalty tiers, table claims). The table list, sync policies and notes per lane are in `docs/SCHEMA_CONTRACT.md`. Old backup files still restore: every new section is optional and every new column has a default.
## Nested categories and extra barcodes (Aronium gap plan, phase 5 optional items)
- `categories.parentId INTEGER` (nullable, no foreign key): the parent category, null = root. Maximum 3 levels; cycles are refused by `CategoryTree.checkParent` inside `CatalogDao.setCategoryParent`. Synced as `parentUuid` (self-reference, nullable). Deleting a category re-parents its children to its own parent.
- `product_barcodes(id, productId -> products CASCADE, barcode NOT NULL UNIQUE, uuid UNIQUE, deletedAt, updatedAt)`: extra barcodes of a product (module `MULTI_BARCODES`, `SYNCED`, last-write-wins, backup section `productBarcodes`). The primary barcode stays in `products.barcode`. Uniqueness across `products`, `product_variants`, `unit_conversions`, `stock_items` and this table is checked only in `BarcodeDao.isBarcodeTaken`; the unique index is a per-table safety net.
