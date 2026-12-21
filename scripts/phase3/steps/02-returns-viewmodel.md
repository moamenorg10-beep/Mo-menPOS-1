# Step 02 - ReturnsViewModel and OrdersViewModel actions (plan 3.2)

Goal: move order-history and returns actions out of `PosViewModel`.

Scope: `reprintOrder`, `reprintOrderWithKitchen`, `cancelOrder`, `processReturn` (both overloads), `reprintReturnReceipt`,
`loadReturnItems`, `loadOrderItems`, `loadDecimalQtyOrderItemIds`, `loadReturnableQuantities`, `calculateReturnRefundAmount`
(both overloads), `OrderOperations`.

Do:
1. Create `ReturnsViewModel` (returns + refunds + their loaders) and move the order actions (`reprint*`, `cancelOrder`) into the
   existing `OrdersViewModel`; both own what they need from `OrderOperations` (split the class if it mixes concerns).
2. `loadOrderForEdit` writes cart state: keep it with the cart code for now (it is handled in step 05).
3. Migrate all screens (`OrdersScreen`, `CancelInvoiceDialog`, returns dialogs, receipt dialogs...) and tests; delete the members
   from `PosViewModel`.
4. Add ViewModel tests with fake or in-memory repositories (`StandardTestDispatcher`) for `processReturn` and `cancelOrder`.
