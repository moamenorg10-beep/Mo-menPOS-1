# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed
- Release crash on launch before any window: R8 stripped ML Kit component registrars, so `MlKitInitProvider` threw "Unsatisfied dependency for component ...barcode.internal.zzg". Added keep rules for `com.google.mlkit.common`, `com.google.firebase.components` and `ComponentRegistrar` implementations.

### Added
- Phase 8 release pipeline: app `versionName` is taken from SemVer tags and `versionCode` from the CI run number; debug builds use a separate application ID. Tagged releases now run an R8 startup smoke test on an emulator, publish under the original version tag, and use matching `CHANGELOG.md` notes. Release checklists cover hardware-only sale, printing, backup/restore, activation, and sync validation.
- Phase 8 performance and supply chain: added Baseline Profile/startup and product-grid Macrobenchmarks, strict Gradle dependency verification and locking, weekly Trivy dependency scanning, and SHA-pinned GitHub Actions with least-privilege workflow permissions.
- Phase 5.1, logging: `util/AppLog` is now the only way to log (`d/i/w/e`). `LogSanitizer` redacts phone-like numbers (7+ digits, any digit script) and emails from messages and exception text, and exceptions are written as class + redacted message + at most 25 frames + 3 causes. `RollingFileLogSink` keeps a local log in `filesDir/logs` (`app.log`, `app.1.log`, `app.2.log`, 256 KB each, written on a background thread, failures ignored). Release builds log warnings and errors only; debug builds log everything. All 40 direct `android.util.Log` calls were moved to it and `PosApplication` initialises it. Fixed what the first CI runs found: three `spotlessKotlinCheck` violations (two fully-qualified `AppLog` calls and one long assertion) and one detekt `LongParameterList` (the rotation limits are now grouped in `RollingPolicy`).
- Phase 5.3, diagnostics export: new "Diagnostics file" section in Settings > Data (`appSettingsDiagnosticsSection`) with an export button. It opens the system save dialog (`CreateDocument`, no `FileProvider` or permission needed) and then writes one text file built by `DiagnosticsExporter` on the IO dispatcher: version/Android/device header, crash reports newest first, then the rolling log files oldest first (`momenpos-diagnostics-yyyyMMdd-HHmmss.txt`). File contents are already redacted when written, so they are not redacted again (the redactor would mangle full dates). UI texts and search keywords live in `strings.xml`. Added `RollingFileLogSink.logFilesIn`, `CrashReporter.reportFilesIn` and `util/AppDiagnostics.kt`. Tests: `DiagnosticsExporterTest`. Fixed what the first CI runs found: one `spotlessKotlinCheck` violation in the test, then three detekt issues (two `FunctionNaming`: the section is now a lower-case function with no separate composable, and one `MaxLineLength` in the test helper, now a block body).
- Phase 5.2, crash reports: `PosApplication` installs `CrashHandler`, an uncaught-exception handler that writes a local report through `CrashReporter` to `filesDir/crashes` (`crash-yyyyMMdd-HHmmss-SSS.txt`, newest 5 kept). Each report has the time, app version, Android API level, device model, thread name and the exception rendered by `LogSanitizer.describe` (class, redacted message, at most 25 frames and 3 causes). The write is synchronous (the process is dying) and failures are ignored; the previous handler is always called from a `finally`, so crash behaviour is unchanged. Nothing is sent anywhere. Tests: `CrashReporterTest`.
- `scripts/check_architecture.py` rule `no-direct-log`: no `android.util.Log`, `println` or `printStackTrace` in production code outside `AppLog.kt` (baseline empty).
- Root `README.md` (build commands, quality scripts, docs map). Removed `public/assets/aistudio/` (prompt files, screenshots and plan copies).
- Dedicated Categories tab (`ProductCategoriesTab`) in Products screen with statistics, search, and type filters.
- `AddEditCategoryDialog` and `DeleteCategoryConfirmDialog` with safety checks for linked products.
- Standard `.editorconfig` and `.gitattributes` configuration files.
- `docs/` directory housing architecture and feature roadmaps.
- Phase 2 quality gates (see `docs/QUALITY.md`): `scripts/check_architecture.py` (package equals folder for all source sets, no `data.dao`/`AppDatabase` imports in `ui`, no new Arabic string literals in production Kotlin, no `GlobalScope`/`runBlocking` in production code) and `scripts/check_file_length.py` (500-line limit for every Kotlin file, existing long files may not grow). Existing debt is recorded in `config/quality/*.json` and can only shrink.
- `scripts/kover_summary.py`: coverage table in the CI job summary and as a pull request comment, with a hint when `minBound` can be raised.
- Unit tests for the gate scripts (`scripts/tests`), run first in the CI quality job.
- `.git-blame-ignore-revs` for the future whole-repo formatting commit.
- Dependabot commit-message prefixes (`chore(deps)`, `ci(deps)`).

### Changed (Phase 4: data and performance)
- `User.password` renamed to `User.passwordHash` (plan 4.3). The column and the backup JSON key stay `password` via `@ColumnInfo(name = "password")`, so no migration and old backup files still restore; only `fieldPath` changed in `schemas/.../1.json`. Guarded by `Phase4PasswordColumnTest`.
- Orders are no longer fully loaded into memory: `PosViewModel.loadedOrders` is a window (last 90 days + the open shift + whatever a screen asks for through `OrdersWindowEffect`) backed by `OrderDao.getOrdersFrom` (index on `createdAt`). The invoice count uses `COUNT(*)`, caller-ID order history is queried by customer/phone, and exports/backups read the whole database with `*Sync` queries. Removed `allOrders`, `allOrderItems`, `OrderDao.getAllOrders` and `observeAllOrderItems`.
- `SimpleDateFormat` (97 uses, 38 files) replaced by `util/AppDateFormatter` (java.time: thread-safe, explicit locale and zone) with `coreLibraryDesugaring` for minSdk 24. Formatters that used `Locale.getDefault()` now use `Locale.US`.
- Room schema v1 is now frozen (`config/quality/schema-freeze.json`): any later change to the schema needs a new version and a `Migration`.
- `util/DispatcherProvider.kt`: `AppDispatchers` (default = the library dispatchers) replaces direct `Dispatchers.IO` everywhere in production code (66 call sites, zero direct left) so tests can swap the dispatchers (plan 4.5). `Dispatchers.Main`/`Default` still appear directly in `ui/viewmodel` and screens. `PosApplication` enables `StrictMode` (log only) in debug builds. No behaviour change.
- CI (tests job): fails when the Room schema exported during the build differs from the committed `app/schemas` JSON, so the schema can be frozen safely (plan 4.3).
- `AutoBackupWorker` is now a `CoroutineWorker`: the last `runBlocking` in production code is gone (plan 4.5) and the whole backup runs on `Dispatchers.IO`; `CancellationException` is rethrown so WorkManager can cancel it. The `no-blocking-calls` baseline is now empty.
- Restore is now safe: the current data is saved first to `filesDir/pre_restore_backups` (last 3 kept), the restore runs in one transaction, then `PRAGMA integrity_check` and `foreign_key_check` run and the previous data is restored automatically if either reports a problem.
- `scripts/check_schema_freeze.py` (CI step): a frozen schema JSON can never change without a new version and a `Migration`; `fallbackToDestructiveMigration` is forbidden. Schema v1 is frozen (`config/quality/schema-freeze.json`, hash verified against the exported file).
- Refactored `ProductsFab` into single contextual FAB per tab (Products, Categories, Addons).
- Normalized SQLite bind parameters in sync components (`SyncCoordinator`, `SyncJoinService`, `SyncManager`, `SyncMergeEngine`) with explicit `arrayOf<Any>` types.
- Cleaned and consolidated root repository structure.
- Migrated `:keygen` module files to `com.moamen.keygen.*` packages matching its namespace.
- Aligned `ui/screens/sync`, `ui/screens/barcode`, `ui/screens/dashboard`, `ui/screens/printer`, `ui/screens/customers`, `ui/screens/suppliers`, and `ui/screens/shifts` packages to match their feature folder paths with explicit cross-feature imports.
- Enabled release R8 minification and resource shrinking for the app and added focused ProGuard rules for Room and barcode scanning dependencies.
- CI: `scripts/verify_ui_screen_packages.sh` and `scripts/check_kotlin_file_length.sh` were replaced by the broader Python gates above (the old length check only looked at files changed in a pull request and failed on any touched file over 500 lines). The CI quality job no longer needs `fetch-depth: 0`.
- CI: runners pinned to `ubuntu-24.04`. `ubuntu-latest` now resolves to 26.04, where Gradle failed to download ~98 plugin jars from Maven Central while configuring the root project (confirmed: the same build reaches `spotlessKotlinCheck` on 24.04).
- CI: the unit-test job now has least-privilege `permissions` (`contents: read`, `pull-requests: write`).
- CI: fixed the GitHub Release title, whose `date` call was missing quotes and always failed.

### Fixed
- Fixed the Release APK crashing on launch: R8 (AGP 9 strict full mode) no longer kept the default constructors of `AppDatabase_Impl`, `PosViewModel` and the WorkManager workers. `proguard-rules.pro` now keeps them explicitly, keeps readable stack traces, and CI uploads `mapping.txt` for release builds.
- Fixed CI lint failure: the `ObsoleteLintCustomCheck` baseline entry in `:keygen` embedded a Gradle cache path (`caches/9.6.0/transforms/<hash>`) that changes with the Gradle version. Disabled `ObsoleteLintCustomCheck` and the online version-advisory checks (`GradleDependency`, `NewerVersionAvailable`, `AndroidGradlePluginVersion`) in `:app` and `:keygen` (Dependabot covers updates), removed their stale baseline entries, and run `lint --continue` in CI so every module is reported in one run.
- Fixed Robolectric PDF document closing issue in `QueriesPhase8PdfTest`.
- Fixed compiler reified intersection type inference warnings.
