# Step 03 - SyncBackupViewModel (plan 3.2)

Goal: move backup/restore, factory reset, import/export and device sync out of `PosViewModel`.

Scope: `sync` (`SyncOperations`), `BackupOperations` (`exportFullBackup`, `restoreFullBackup`, `exportEncryptedBackup`,
`restoreEncryptedBackup`, `factoryReset`, auto-backup settings), `DataTransferOperations` (Excel/CSV export and import of
customers, products, inventory, suppliers, orders, expenses), and related state.

Do:
1. Create `SyncBackupViewModel` (split into `BackupViewModel` and `SyncViewModel` if it would exceed ~300 lines).
2. Backup restore needs to clear the current user and reset settings: do this through the shared `SessionState` and
   `SettingsState` singletons instead of lambdas into `PosViewModel`.
3. Keep `SyncOperations.onShiftClosed()` working for shift closing (inject the sync object where `ShiftOperations` is created).
4. Migrate screens (`BackupRestoreScreen`, sync settings, import/export dialogs, app settings sections) and tests; delete the
   members from `PosViewModel`. The sync auto-start (`sync.start()`) must still happen exactly once per process.
