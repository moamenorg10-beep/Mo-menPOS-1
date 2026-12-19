package com.moamen.pos.data.dao

import androidx.room.Dao

/** واجهة DAO الموحّدة المستعملة في التطبيق. الدوال موزّعة على واجهات فرعية بالوراثة. */
@Dao
interface PosDao :
    AuditDao,
    BackupDao,
    BarcodeDao,
    CartDraftDao,
    CatalogDao,
    CustomerDao,
    ExpenseCashDao,
    HeldInvoiceDao,
    KitchenDisplayDao,
    NumberingDao,
    OrderDao,
    ProductVariantDao,
    PurchaseDao,
    ReconciliationDao,
    RecipeDao,
    ReportDao,
    ReturnsDao,
    ShiftDao,
    StockCountTransactions,
    SupplierDao,
    SyncDao,
    TaxRateTransactions,
    UnitConversionDao,
    UserDao
