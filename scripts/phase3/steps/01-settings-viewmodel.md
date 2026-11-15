# Step 01 - SettingsViewModel (plan 3.2)

Goal: extract app settings and printer settings from `PosViewModel` into a new `SettingsViewModel`.

Scope (members of `PosViewModel` and the helper classes behind them): `appSettings`, `printerSettings`, `updateAppSettings`,
`toggleDarkMode`, `resetAppSettings`, `updatePrinterSettings`, `testPrint`, `testKitchenPrint`, `kitchenPreviewText`,
`printKitchenTicket`, `receiptSettings`, cashier-name handling, print-error notification (`printErrorNotification`,
`clearPrintErrorNotification`) - everything backed by `SettingsState` / `SettingsPrintingOperations`.

Do:
1. Make `SettingsState` (and `CheckoutState` if the print-error state lives there) Koin singletons created from `androidContext()`;
   `PosViewModel` and `SettingsViewModel` must share the same instances (so a settings change is visible everywhere).
2. Create `SettingsViewModel` owning a `SettingsPrintingOperations` (or its successor) and exposing the members above.
3. Migrate every screen/composable that used these members from `PosViewModel` to `SettingsViewModel` (`koinViewModel()` where a
   screen needs it; pass the values/lambdas down instead of the whole ViewModel where that is simple).
4. Remove the migrated members from `PosViewModel` (and anything left unused). Keep other operations working: the ones that
   still live in `PosViewModel` and need settings (`checkout`, orders, shifts...) must read them from the shared `SettingsState`.
5. Port the tests that used these members (for example `SettingsTogglesFixesTest`). Add `SettingsViewModelTest` covering update,
   dark-mode toggle and reset.
