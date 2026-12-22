# Schema contract: tables and columns for phases 3 to 9

One schema change that adds every table and column the Aronium gap plan still needs, so the lanes of `PARALLEL_PLAN.md` can work at the same time without touching `AppDatabase.kt`, `1.json`, `SyncPolicy` or the backup format again. The schema is still **v1, not frozen, no Migration** (trial stage). Freeze only after CI is green on this change.

Conventions kept: money is `Long` qirsh, quantities are milli-units, rates are basis points (14% = 1400), every synced table has `uuid` (unique) and `deletedAt`, reference columns added to existing core tables have no Room foreign key (like `products.taxRateId`; the sync foreign-key map translates them), and no composite unique index on a synced table (a merge between two devices would fail; uniqueness is checked in code).

## New tables

| Table | Phase | Sync policy | Purpose |
| --- | --- | --- | --- |
| `promotions` | 3 | last write wins | Scheduled promotion: name, days mask, daily window, date range, active flag |
| `promotion_items` | 3 | last write wins | Target (`productId` or `categoryId`, both null is not allowed in code), effect kind and value, quantity mode (`minQtyMilli`, buy X get Y) |
| `customer_discounts` | 3 | last write wins | Discount percent (basis points) for a `customerId` or a `groupId`, on a `productId` or `categoryId`; both targets null = all items |
| `price_lists` / `price_list_items` | 3 | last write wins | Named price list and its per-product unit price |
| `payment_types` | 4 | last write wins | Payment type with `accountingKind` (CASH, CARD, WALLET, CREDIT, OTHER), `countsAsPaid`, `allowsChange`, optional `systemKey` |
| `order_payments` | 4 | immutable after create | One row per payment line of an order, with snapshots (`typeName`, `accountingKind`, `countsAsPaid`) |
| `customer_payment_allocations` | 4 | immutable after create | How a customer payment was spread over orders; phase 4 writes no reversal rows (remaining is computed at read time) |
| `customer_groups` | 7 | last write wins | Customer group (target of group discounts and default price list) |
| `loyalty_tiers` | 7 | last write wins | Tier by `minPoints` with `earnMultiplierBasisPoints` (default 10000); the tier of a customer is derived from points, not stored |
| `table_claims` | 9 | last write wins (temporary) | Which device holds a table number and until when |

## New columns on existing tables

- `customers`: `priceListId`, `groupId`, `cardNumber` (non-unique index, like `products.scalePlu`), `email`, `birthDate`.
- `products`: `priceChangeAllowed` (default 0).
- `orders`: `roundingAdjustment` (default 0), `publicNote`, `internalNote`.
- `order_items`: `originalUnitPrice` (0 = no snapshot), `promotionId`, `promotionName`, `promotionDiscountAmount`, `customerDiscountAmount`.

## Notes for each lane

- **Lane A (pricing):** the pricing engine must accept a null target in `customer_discounts`. The pricing tables are listed in `coreTables` of `FeatureCatalog` until the advanced module that owns them exists; move them then.
- **Lane B (payments):** system payment types (`systemKey`) must be seeded with uuids derived from the key so two devices do not create duplicates. The `cashRoundingStep` setting is not part of this schema change.
- **Lane D / phase 9:** `table_claims` is a placeholder; revise its conflict policy when the multi-device option is chosen.

## Where each table is registered

`AppDatabase` entities, `1.json`, `SyncPolicy` (+ `updatedAtTables`), `SyncForeignKeys`, `SyncMergeEngine.TABLE_DEPENDENCY_ORDER`, `FeatureCatalog`, `DbValues` rules, backup (`GapPlanTables`, `BackupSectionsGapPlan`, `BackupDao`). A new table must appear in all of them; `check_architecture.py` (`module-tables-registered`) and `Phase8SchemaFreezeTest` catch the common omissions.
