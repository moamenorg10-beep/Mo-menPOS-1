# Stock count, reorder and import (Aronium gap plan, phase 5)

## Stock count (5a)
- Tables `stock_counts` (document: number, count date, DRAFT/APPROVED, user, note) and `stock_count_lines` (item, frozen name/unit, expected, counted, unit cost). Number comes from `NumberingDao` (`DocType.STOCK_COUNT`).
- **Expected** is never typed: `expected = current balance - net movement after the count date` (`StockCountDao.netStockDeltaAfter`). A count dated yesterday therefore ignores today's sales. Movements written by an approved count use the count's own date as their effective time.
- **Approval** (`approveStockCount`, one `@Transaction`): needs a DRAFT with at least one counted line; every item must still exist; an item already in an approved count dated the same or later blocks approval (`NewerCountExists`). It freezes expected and cost on each counted line, then applies `counted - expected` on top of the *current* balance as an `ADJUSTMENT` movement via the stock gateway (`stockIn` / `stockOut(allowNegative = true)`), so a sale made during the count survives. Uncounted lines are never adjusted. Audit: `STOCK_COUNT_APPROVE`.
- UI: inventory top bar, behind the `STOCK_COUNT` module. One field takes barcodes repeatedly (Enter or camera, the scanner stays open); typing a name lists items to add; "add all items"; tap a line to edit the counted quantity. Approval needs `Permission.INVENTORY` and the `STOCK_ADJUST` action permission. Print uses `WarehouseDocuments` (`StockCountDocuments`); cost columns are hidden without `cost.view`.
- Sync/backup: the documents are `LOCAL_ONLY` (do not count the same items on two devices at once); the resulting `ADJUSTMENT` movements sync like any other. Backup carries both tables (old files restore with none).

## Reorder (5b)
- `stock_items.preferredQty` (milli-units, >= 0) and `stock_items.supplierId` (optional, no FK; a missing supplier is nulled on restore). Edited in the threshold dialog when the `REORDER` module is on.
- Report: items with `preferredQty > 0` and balance below it, required = preferred - balance, grouped by supplier (no supplier last), one printable order per supplier (`ReorderPlanner`, `StockCountDocuments.reorder`).
- Selling without stock is now `AppSettings.outOfStockPolicy`: `allow` / `block` / `override` (manager approval, only meaningful with action permissions on). Empty falls back to the old `allowNegativeStock` switch (`OutOfStockRule`).

## Import wizard (5c)
Pick file -> map columns -> preview (new / change / skip / error per row, errors with line and reason) -> execute in one transaction. Targets: products or stock items. Fields: name, barcode, category, price, wholesale, cost, unit, opening balance, min alert, preferred qty, tax rate, description. Duplicate policy: skip, merge (fill empty fields only) or update. Opening balance only applies to new items (existing stock changes through counts or purchases). Missing tax rates are created only if the user ticks the box. Barcodes go through `BarcodeDao.isBarcodeTaken`; a barcode repeated inside the file is an error. Auto-mapping uses the synonym arrays `import_syn_*` in `strings_stock_count.xml`.

## Schema
All additions are in Room v1 (schema unfrozen, no Migration). `app/schemas/.../1.json` was edited by hand; the first Gradle build regenerates it (including `identityHash`). Test devices need their app data cleared.
