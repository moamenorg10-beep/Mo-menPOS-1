# Rules for every Phase 3 step (read first, they apply to all steps)

You are completing **Phase 3 (architecture)** of the plan in `docs/ROADMAP.md` for the Android POS app in this repository
(Kotlin, Compose, Room, Koin; modules `:app`, `:keygen`, `:baselineprofile`). The owner cannot review every line, so the
build, tests and quality gates are the only judge. Work like a careful senior engineer.

## Hard rules
1. **Behaviour must not change.** Refactor only. If a behaviour looks wrong, leave it and note it in `docs/ROADMAP.md`.
   Before moving logic that has no test, add a characterization test first.
2. **Room schema is frozen (v1).** Do not touch `@Entity`, `@Database`, DAO `@Query` text, or `app/schemas/**`.
3. **No new debt.** The ratchet baselines (`config/quality/*.json`, `app/detekt-baseline.xml`, `app/lint-baseline.xml`) may only
   shrink. The one exception: code you *moved or renamed* may be re-keyed in the baseline (same finding, new file/name).
   New code must be clean: no `!!`, no `GlobalScope`/`runBlocking`, no `android.util.Log` (use `AppLog`), no new Arabic string
   literals in production Kotlin (add them to `res/values/strings.xml` and use `stringResource`/`context.getString`), no
   `Dispatchers.IO` directly (use `AppDispatchers`), no `SimpleDateFormat` (use `AppDateFormatter`).
4. **Layering:** UI -> ViewModel -> Repository/UseCase -> Dao. `ui` must never import `data.dao.*` or `AppDatabase`.
5. **Names are English; comments may be Arabic.** Package must equal the folder path.
6. **Limits:** every Kotlin file <= 500 lines, every function <= 60 lines, every ViewModel <= ~300 lines.
7. **Do not edit** `.github/**`, `gradle/libs.versions.toml`, signing/keystore files, `app/proguard-rules.pro` (unless a moved class
   needs a keep rule that the old one provided), or `config/quality/schema-freeze.json`.
8. Keep tests green. Existing tests construct `PosViewModel(application)` and call its members: when you move a member, update the
   tests that used it in the same step (do not delete tests to make the build pass; port them).
9. New ViewModels are registered in `app/src/main/java/com/moamen/pos/di/AppModule.kt` and obtained in Compose with `koinViewModel()`.
   Shared state objects (`SessionState`, `SettingsState`, `CartState`, `CheckoutState`) must become Koin singletons when two
   ViewModels need the same instance. Never duplicate state.
10. Strangler pattern: migrate screens first, then delete the now-unused member from `PosViewModel`. Never leave a member that
    nothing uses.

## How to work
- Start with `git status` and `git log --oneline -5` (a previous attempt may have left partial work; continue from it).
- Explore with Grep/Glob/Read before editing. Make changes in small batches.
- Run `./gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin --no-daemon -q` often and fix errors immediately.
- When you believe the step is done run `bash scripts/phase3/verify.sh`. It must pass completely. Fix every failure it reports
  (formatting is auto-applied by `spotlessApply`; detekt, lint, tests, architecture and file-length gates are not).
- At the end update `docs/ROADMAP.md` (the Phase 3 row and section: what is done, what is deliberately left, with numbers)
  and add a short entry to `CHANGELOG.md` under `[Unreleased]`.
- If something truly cannot be done safely, do the safe part, document precisely why in `docs/ROADMAP.md`, and still finish green.
- Finish by printing a short summary (files moved/created, line counts before/after). Do not ask questions.
