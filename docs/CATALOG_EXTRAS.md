# Nested categories and extra product barcodes

The two optional items of phase 5 in `docs/ARONIUM_GAP_PLAN.md`. Both are modules, off by default
(`enableNestedCategories`, `enableMultiBarcodes`), section Stock, tier Basic.

## Nested categories (`NESTED_CATEGORIES`)
- Data: `categories.parentId` (nullable, no foreign key). `categories` stays a core table.
- Rules (pure, `domain/catalog/CategoryTree`, 13 tests): no self parent, no cycles, at most 3 levels counting the moved subtree.
  An orphan (parent unknown after a partial sync) is shown as a root; a corrupt cycle still shows every node once.
- Enforcement: `CatalogDao.setCategoryParent` re-checks inside the transaction, so the UI picker (which already hides invalid parents) is not the only guard.
  Permission (inventory) is checked in `CatalogOperations`, the module in `ProductsViewModel`.
- Delete: children go to the grandparent (or become roots). Merge by rename: the duplicate's children move to the survivor.
- Views: products filter and POS filter include descendants (`categoryIdsForFilter`, `filterPosProducts`), categories tab shows an indented tree.
- Sync: `ForeignKeyDef("parentId", "categories", "parentUuid", nullable = true)`; a child arriving before its parent waits in `sync_pending`.
- Backup: `parentId` is written; on restore a parent that was merged is remapped and an unknown or self parent is cleared.

## Extra barcodes (`MULTI_BARCODES`)
- Data: `product_barcodes` (see `docs/DATABASE.md`), owned by the module in `FeatureCatalog`.
- One uniqueness rule: `BarcodeDao.isBarcodeTaken` checks five tables. Every writer uses it: product save, stock item save, import, generated barcodes, and `ProductBarcodeDao.addProductBarcode` (the only way to add an extra).
- Scan: `CatalogDao.getProductByBarcode` matches the primary barcode or an extra one (primary first). Scanning keeps working if the module is switched off later; only the editor is hidden.
- Search: the products screen search also matches extras (`observeUnitConversionBarcodesByProduct` unions them).
- Sync merge: a colliding incoming barcode gets a `~2` suffix instead of failing the merge; the user sees it in the product editor.
- Backup: section `productBarcodes`, restored after products; rows whose product is missing or whose barcode already belongs to another record are dropped.
