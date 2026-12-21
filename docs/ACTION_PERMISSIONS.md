# Action permissions and manager override (Aronium gap plan, phase 2)

Module permissions (`Permission`: POS, inventory, reports...) say which **screens** a user may open. Action permissions
say which **sensitive operations** a user may do inside them. They are an extra gate on top of the module permission,
never a replacement: a user without the module permission gains nothing from an action permission.

## Catalog (`domain/permission/ActionPermission.kt`)
Keys are stored text and never renamed. A key missing from a user's set means "not granted"; unknown keys (a newer backup) are ignored on read.

| Key | Meaning | Enforced in |
| --- | --- | --- |
| `discount.apply` | manual discount on a line or the invoice | `CartDiscountOperations` |
| `discount.limit` | exceed `AppSettings.discountLimitPercent` | `CartDiscountOperations` |
| `invoice.cancel` | cancel an invoice (also cancelling a sent kitchen item) | `OrderOperations.cancelOrder`, `KitchenOperations` |
| `invoice.edit` | load a paid invoice for editing | `CartOperations.loadOrderForEdit` |
| `sale.return` | return sold goods | `OrderOperations.processReturn` |
| `price.override` | change a price while selling | defined; enforced in phase 3 (no such path yet) |
| `tax.exempt` | exempt an invoice from tax | `TaxCartOperations.setExempt`, `CheckoutOperations` |
| `stock.sell_out` | sell more than the stock balance | `CheckoutOperations` |
| `stock.adjust` | manual stock changes (count, waste, restock) | `StockOperations` |
| `cash.movement` | cash in/out of the drawer | `FinanceOperations.addCashAdjustment` |
| `cost.view` | see cost and profit | inventory card, profit and stocktake queries (UI) |
| `reports.export` | export reports and data | `DataTransferOperations`, `ReportsScreen.openExport` |

## Storage and defaults
`users.actionPermissions TEXT NULL`: comma-separated keys. **null = follow the role template**, empty text = no action permission.
Admin always has everything. Role templates (`ActionPermissions.template`) mirror what each role did before this phase:
supervisor everything except `tax.exempt` (admin-only since phase 1), cashier discount/cancel/return/edit, inventory manager stock adjust and cost view.

## The store switch
`AppSettings.enableActionPermissions` (default **off**, admin only). Off: nothing changes for existing stores (every action is allowed to a user who has
the module permission, except `tax.exempt`, which stays admin-only as in phase 1, and `stock.sell_out`, which keeps following `allowNegativeStock`).
On: each action needs the permission or a manager override, and `stock.sell_out` follows the user's permission instead of `allowNegativeStock`.
`discountLimitPercent` (0 = no limit) only applies while the switch is on.

## Enforcement lives in the ViewModels
`PermissionGate.authorize(actions, scope)` is true when the user holds every action or a live override grant covers the missing ones (the grant is consumed).
The UI only asks `ActionPermissionsViewModel.missing(...)` beforehand to decide whether to show the override dialog; calling a ViewModel directly without a grant is refused.

## Manager override (`ManagerOverrideOperations`)
1. The cashier hits an operation they lack; `OverrideGate` (Compose) shows `ManagerOverrideDialog`: manager username, password, mandatory reason.
2. Checks: signed-in requester, non-blank reason, lockout (`LoginLockout`, same policy as login but separate key `override:<user>`, so it cannot lock the manager out of login), active approver, password, and the approver must hold **all** requested actions.
3. On success an `audit_log` row `MANAGER_OVERRIDE` is written **before** the grant is issued (no approval without a trace): `userId` = requester, `details` = `OverrideAuditRecord` (actions, approver id, scope, reason), `afterValue` = approver name. Failures are logged as `MANAGER_OVERRIDE_DENIED` with the denial code and never contain the password.
4. The grant is in memory only: single use, bound to the requester and the actions, scoped to an invoice id when given, expires after 2 minutes, cleared on logout or user switch, at most 8 pending.

Changing a user's action permissions writes `USER_PERMISSIONS_CHANGE` (before/after text). Nobody can grant a permission they do not hold (`ActionPermissions.isGrantAllowed`), so a user with "manage users" cannot promote themselves.

## Sync and backup
The column travels with the user row (the sync converter is column-driven). Backup writes `actionPermissions` (null stays null); old backups without the key restore as null (role template).
No format version bump, like phase 1: the app has not shipped, so the column went directly into schema v1 and the freeze was re-recorded.
