# Step 04 - move the remaining write operations to feature ViewModels (plan 3.2)

Goal: the read-only ViewModels (`ProductsViewModel`, `InventoryViewModel`, `CustomersViewModel`, `SuppliersViewModel`,
`ShiftsViewModel`, `SessionViewModel`, `ReportsViewModel`) become the owners of their write operations too.

Mapping (each `*Operations` class moves with its feature; one commit-sized batch per feature, build between batches):
- `StockOperations`, unit conversions, waste, reconcile, movements -> `InventoryViewModel`
- `CatalogOperations`, `VariantRecipeOperations`, product/category/add-on management, cost analysis -> `ProductsViewModel`
- `PartiesOperations` (customers, caller id, contacts) -> `CustomersViewModel`
- `PurchaseOperations`, suppliers, supplier payments -> `SuppliersViewModel`
- `ShiftOperations`, `FinanceOperations` (expenses, cash drawer) -> `ShiftsViewModel`
- `AuthOperations` (login, users, permissions, password change) -> `SessionViewModel`
- `ReportOperations` -> `ReportsViewModel`

Rules for this step:
- ViewModels receive repositories and shared state objects through Koin, never the old `AppContainer`/`GlobalContext` default
  parameter trick and never a `PosViewModel`.
- Cross-feature callbacks that used lambdas into `PosViewModel` (current user, app settings, cashier name, `selectCustomer`)
  become injected shared state or a small interface; do not create circular ViewModel dependencies.
- If a ViewModel would exceed ~300 lines, split by sub-feature (`CategoriesViewModel`, `AddonsViewModel`, `UsersViewModel`...).
- Migrate screens and tests, then delete the members from `PosViewModel`.
