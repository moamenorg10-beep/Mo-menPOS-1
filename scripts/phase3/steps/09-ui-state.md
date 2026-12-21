# Step 09 - UiState and state hoisting (plan 3.4b)

Goal: screens use one-way data flow and do not lose form state on rotation or process death.

Do (most complex screens first; commit-sized batches, compile between them):
1. For every screen that owns a ViewModel (`ui/screens/*`), introduce a `data class XxxUiState` and `sealed interface XxxAction`
   (or `onAction(XxxAction)`); the ViewModel exposes one `StateFlow<XxxUiState>` built with `combine`, and the screen collects it with
   `collectAsStateWithLifecycle()`.
2. Replace `remember { mutableStateOf(...) }` that holds form fields, dialog visibility or selections with the ViewModel state or
   `rememberSaveable` (use a `Saver` for non-Parcelable types). Purely visual transient state (animation, focus) may stay.
3. Target: no `remember { mutableStateOf(` for user-entered data in `ui/screens`; report the remaining count in `docs/ROADMAP.md`.
4. Add ViewModel tests for the new `UiState` transitions (Turbine is available) and a Robolectric Compose test that rotates the
   activity (`recreate`) for at least the login, cart-customer and expenses forms.
