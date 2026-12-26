# Strings Extraction Progress

Branch: `feature/strings`  
Rule: `no-arabic-literals` in `scripts/check_architecture.py` (baseline: `config/quality/architecture-baseline.json`).

| الدفعة | الملف | المنقول | المتروك | السبب / ملاحظات |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/moamen/pos/ui/screens/ActivationScreen.kt` | 7 | 0 | نُقلت جميع النصوص إلى `strings_ui.xml` باستخدام `LocalResources.current` داخل lambdas؛ كما تم تقليص الـ baseline للديون المنخفضة مسبقاً في `ShiftCashCalculator.kt` (4→0) و`CashDrawerScreen.kt` (6→4) و`ReturnReasonItem.kt` (4→0) ليصبح الإجمالي `2053`. |
