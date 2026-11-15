# Database Architecture & Migration Notes — Mo'men POS

## Schema Version & Freeze Status
- **Current Version:** `1` (exported to `app/schemas/com.moamen.pos.data.AppDatabase/1.json`). **Not frozen yet.**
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
