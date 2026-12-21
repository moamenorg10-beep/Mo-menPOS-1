# Step 05 - PosViewModel becomes the POS screen only (plan 3.2)

Goal: `PosViewModel` keeps only: product search/category filter, cart, order type/delivery/discount/customer selection for the
cart, held invoices, checkout and receipt printing for the sale, barcode scan, incoming-call hand-off, and edit-order loading.
Everything else was moved in steps 01-04.

Do:
1. Delete every unused or duplicated member (the old read-only flows like `allProducts`, `allCustomers`, `allReturnItems`...) and
   inject repositories instead of `AppContainer`; remove the `GlobalContext.get()` default parameter (use Koin `viewModel { }`
   injection; update the tests that call `PosViewModel(application)` to construct it through a small test factory or Koin test
   module).
2. Result: `PosViewModel.kt` <= 300 lines; if cart + checkout cannot fit, split into `CartViewModel` and `CheckoutViewModel`
   (screens obtain both with `koinViewModel()`).
3. Remove it from `config/quality/file-length-baseline.json` (it must no longer be a baseline entry) and from
   `app/detekt-baseline.xml`.
4. Update `app/proguard-rules.pro` only if it names a class you renamed.
5. `grep -R "PosViewModel" app/src/main` must only show the POS screen(s) and the DI module.
