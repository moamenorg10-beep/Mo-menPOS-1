# Strings Extraction Progress

Branch: `feature/strings`  
Rule: `no-arabic-literals` in `scripts/check_architecture.py` (baseline: `config/quality/architecture-baseline.json`).

| الدفعة | الملف | المنقول | المتروك | السبب / ملاحظات |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/moamen/pos/ui/screens/ActivationScreen.kt` | 7 | 0 | نُقلت جميع النصوص إلى `strings_ui.xml` باستخدام `LocalResources.current` داخل lambdas؛ كما تم تقليص الـ baseline للديون المنخفضة مسبقاً في `ShiftCashCalculator.kt` (4→0) و`CashDrawerScreen.kt` (6→4) و`ReturnReasonItem.kt` (4→0) ليصبح الإجمالي `2053`. |
| 2 | `app/src/main/java/com/moamen/pos/ui/screens/ActivationSupport.kt` | 5 | 0 | أُضيفت نصوص رسالة واتساب وعنوان المشاركة، وأُعيد استخدام `license_activation_dialog_12` (`context.getString` في دالة مساعدة تستقبل `Context`). |
| 2 | `app/src/main/java/com/moamen/pos/ui/screens/BackupRestoreScreen.kt` | 6 | 0 | أُضيفت 5 نصوص إلى `strings_ui.xml` وأُعيد استخدام `common_share` (`LocalResources.current` داخل lambdas؛ طول الملف `498` ≤ `500`). |
| 2 | `app/src/main/java/com/moamen/pos/ui/screens/CallerIdComponents.kt` | 11 | 0 | أُضيفت 9 نصوص إلى `strings_ui.xml` وأُعيد استخدام `common_cancel` مرتين (`LocalResources.current` داخل lambdas). |
| 2 | `app/src/main/java/com/moamen/pos/ui/screens/DrawerInfoDialogs.kt` | 2 | 0 | نُقل نص وعنوان مشاركة التطبيق إلى `strings_ui.xml` (`context.getString` في `shareApp`). |
| 2 | `app/src/main/java/com/moamen/pos/ui/screens/LicenseActivationDialog.kt` | 5 | 0 | أُعيد استخدام 4 نصوص من `activation_screen_*` وأُضيف `license_activation_error_invalid_key` (`LocalResources.current`). |
| 2 | `app/src/main/java/com/moamen/pos/ui/screens/LoginScreen.kt` | 5 | 0 | أُضيفت 5 نصوص إلى `strings_ui.xml` (بصيغة `%1$s` و`%1$d`) باستخدام `LocalResources.current`. الإجمالي الجديد: `2019`. |
| 3 | `app/src/main/java/com/moamen/pos/ui/screens/CancelInvoiceDialog.kt` | 10 | 3 | أُضيفت 5 نصوص وأُعيد استخدام `cancel_invoice_dialog_4`/`5` و`cart_kitchen_cancel_confirm` مرتين. تُركت قيم `cancelReason` الافتراضية (`"طلب العميل"` مرتين، `"إلغاء توريد / بضاعة معيبة"`) لأنها تُخزَّن في قاعدة البيانات. |
| 3 | `app/src/main/java/com/moamen/pos/ui/screens/CashDrawerScreen.kt` | 3 | 1 | نُقلت تسميات أنواع الحركة (`مبيعات كاش`، `قبض`، `صرف`) إلى `strings_ui.xml`. تُركت القيمة الافتراضية للمعامل `currencySymbol: String = "ج.م"` لتجنّب تغيير التوقيع أو السلوك. |
| 3 | `app/src/main/java/com/moamen/pos/ui/screens/ExpensesScreen.kt` | 13 | 3 | أُضيفت 6 نصوص (منها رسالة الحذف المجمّعة من 3 أجزاء مع `\"`) وأُعيد استخدام `common_back` و`cash_drawer_screen_1` و`common_cancel` و`common_save` و`expenses_screen_13` (`LocalResources.current` داخل lambdas). تُركت `"مستلزمات وتعبئة"` و`"مصروفات عامة"` (فئات افتراضية تُخزَّن في DB) و`"ج.م"` (معامل افتراضي). |
| 3 | `app/src/main/java/com/moamen/pos/ui/screens/OrdersListComponents.kt` | 0 | 1 | تُركت القيمة الافتراضية للمعامل `currencySymbol: String = "ج.م"` بدون تغيير لتجنّب تغيير التوقيع أو السلوك. الإجمالي الجديد: `1993`. |
