# تعليمات إكمال المرحلة 3 (المعمارية) — Mo'men POS

نسخة المستودع المقيسة: `Mo-menPOS-1-main (6)` بتاريخ 17 نوفمبر 2026. هذه التعليمات ملزمة لأي مطوّر أو وكيل ذكاء اصطناعي ينفّذها. تُنفَّذ بالترتيب، ولا يبدأ المنفِّذ خطوة قبل نجاح `scripts/phase3/verify.sh` على التي قبلها.

## 1. الحالة المقيسة (نقطة البداية)

- `PosViewModel.kt` = 492 سطراً (الحد \~300). كل أعضائه العامة الـ67 ما زالت مستخدمة بالاسم في مكان ما.
- 104 ملفات تذكر `PosViewModel`. 25 ملفاً منها تقرأ منه `appSettings` فقط (أو معه `printerSettings`) وهي لا تخص البيع.
- `PosViewModel` ما زال يحمل `container: AppContainer = GlobalContext.get().get()` كقيمة افتراضية (مخالف للقاعدة 9 في `scripts/phase3/rules.md`).
- ملفات الكود الرئيسي فوق 500 سطر: `ReceiptBitmapRenderer` (655)، `OrdersScreen` (624)، `CallerIdComponents` (618)، `BackupRestoreScreen` (574)، `DashboardAlertsDialog` (565)، `CancelInvoiceDialog` (558)، `ActivationScreen` (536).
- `UiState` موجود مرة واحدة فقط (`SyncUiState`).
- منجز ولا يُعاد العمل عليه: البند 3.1 (الحقن)، Koin، `collectAsStateWithLifecycle` (لا `collectAsState(` متبقية)، فصل الطبقات (لا استيراد `dao` أو `AppDatabase` في `ui`)، طبقة `domain` للتسعير والوردية والمخزون، `ReportsViewModel`.

## 2. القواعد الحديدية (تُخرق = تُرفض الدفعة)

1. **السلوك لا يتغير.** إعادة هيكلة فقط. عند ملاحظة خلل لا يُصلَح، يُسجَّل في `docs/ROADMAP.md`. قبل نقل منطق بلا اختبار تُكتب له characterization test أولاً.
2. **مخطط Room مجمَّد (v1).** ممنوع لمس `@Entity` و`@Database` ونصوص `@Query` و`app/schemas/**`.
3. **لا دَين جديد.** ممنوع في الكود الجديد: `!!`، `GlobalScope`، `runBlocking`، `android.util.Log` (استخدم `AppLog`)، `Dispatchers.IO` مباشرة (استخدم `AppDispatchers`)، `SimpleDateFormat` (استخدم `AppDateFormatter`)، وأي نص عربي ثابت في Kotlin الإنتاجي (ضعه في `res/values/strings.xml`). الاستثناء الوحيد: نقل نص موجود حرفياً إلى ملف آخر.
4. **الطبقات:** UI ← ViewModel ← Repository/UseCase ← Dao. ممنوع في `ui` استيراد `data.dao.*` أو `AppDatabase`.
5. **الحدود:** كل ملف Kotlin ≤ 500 سطر، كل دالة ≤ 60 سطراً، كل ViewModel ≤ \~300 سطر. الأسماء إنجليزية (التعليقات يجوز أن تكون عربية) والـ package يطابق المجلد.
6. **ممنوع تعديل:** `.github/**` و`gradle/libs.versions.toml` وملفات التوقيع و`app/proguard-rules.pro` (إلا لقاعدة keep لصنف نُقل) و`config/quality/schema-freeze.json`.
7. **الحالة المشتركة** (`SessionState`, `SettingsState`, `CartState`, `CheckoutState`) تبقى Koin singletons. ممنوع نسخ حالة بين ViewModelين. ممنوع أن يستدعي ViewModel ViewModel آخر.
8. **نمط Strangler:** رحِّل القرّاء أولاً، ثم احذف العضو من `PosViewModel` فقط حين يعطي `grep -rn "\bاسم_العضو\b" app/src` صفراً خارج تعريفه. ممنوع ترك عضو لا يستخدمه أحد.
9. **الاختبارات:** تُنقل مع الكود الذي تغطيه ولا تُحذف ولا تُعطَّل (`@Ignore` ممنوع) لتمرير البناء.
10. **تسجيل الـ ViewModels الجديدة** في `app/src/main/java/com/moamen/pos/di/AppModule.kt` وتُؤخذ في Compose بـ `koinViewModel()` عند مستوى الشاشة فقط، لا داخل الحوارات الفرعية.

## 3. إجراء كل دفعة (إلزامي)

1. `git status` و`git log --oneline -5` أولاً.
2. دفعة واحدة = ميزة واحدة أو مجموعة شاشات مترابطة، لا أكثر من \~15 ملفاً.
3. بعد كل دفعة: `./gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin --no-daemon -q` ولا يُنتقل قبل نجاحه.
4. نهاية كل خطوة: `bash scripts/phase3/verify.sh` يجب أن ينجح بالكامل.
5. **ضبط الـ baselines عند نقل أو إعادة تسمية كود** (إعادة مفتاح فقط، ممنوع إضافة جديد):
   - `app/detekt-baseline.xml`: مفاتيح `Rule:File.kt$توقيع`. إذا انتقلت دالة إلى ملف آخر فغيِّر اسم الملف في مفاتيحها. احذف مفاتيح الكود المحذوف. لا تُضف أي `<ID>` جديد.
   - `app/lint-baseline.xml`: المفاتيح تعتمد مسار الملف، فأعد تسمية المسار للكود المنقول.
   - `config/quality/architecture-baseline.json`: عدّاد النصوص العربية لكل ملف. بعد النقل شغّل `python3 scripts/check_architecture.py` وعدّل أرقام الملفات يدوياً بحيث **لا يزيد المجموع** (حالياً 4041).
   - `config/quality/file-length-baseline.json`: احذف سطر أي ملف نزل إلى 500 سطر أو أقل.
6. تنسيق: `./gradlew spotlessApply` ثم راجع الفرق. الاستيرادات مرتبة أبجدياً، ولا استيراد غير مستخدم في الملف القديم ولا الجديد.
7. في النهاية حدِّث صف المرحلة 3 في `docs/ROADMAP.md` (ما أُنجز وما تُرك عمداً، بالأرقام) وأضف سطراً في `CHANGELOG.md` تحت `[Unreleased]`.

## 4. الخطوات

### الخطوة 1 — فك اعتماد الشاشات على `PosViewModel` للحالة المشتركة

**الهدف:** شاشات غير البيع لا تمسك `PosViewModel` إطلاقاً.

1. في `SettingsViewModel` أضف `val appSettings: StateFlow<AppSettings> = settingsState.appSettings.asStateFlow()` و`val printerSettings: StateFlow<PrinterSettings> = settingsState.printerSettings.asStateFlow()` (المعامل `settingsState` متاح في المُنشئ، ولا تُنشئ نسخة ثانية من الحالة).
2. لكل ملف خارج `ui/screens/pos/` يستقبل `PosViewModel` فقط ليقرأ `appSettings` أو `printerSettings`: غيِّر المعامل إلى قيمة (`settings: AppSettings`) تُجمَع عند أقرب شاشة أم بـ `collectAsStateWithLifecycle()` من `SettingsViewModel`. لا تُضف `koinViewModel()` داخل حوار فرعي.
3. الملفات الـ7 غير البيعية التي تستخدم أعضاء أخرى (`printKitchenTicket` و`setOrderType` و`selectCustomer` و`checkout` ...) تُؤجَّل إلى الخطوة 3.
4. بعد أن يصبح `grep -rn "appSettings" app/src/main/java/com/moamen/pos/ui/screens | grep -i posViewModel` فارغاً، أبقِ `appSettings` داخل `PosViewModel` فقط إذا استخدمه داخلياً (مثل `allCategoryNames`)، وإلا احذفه.

**القبول:** عدد الملفات خارج `ui/screens/pos/` التي تذكر `PosViewModel` يهبط من 7+17 إلى ما يخص الخطوة 3 فقط. الترجمة والاختبارات خضراء.

### الخطوة 2 — حذف الأعضاء الميتة من `PosViewModel`

مرشَّحة (استخدامها صفر عبر الشاشات بحسب القياس، وقد تكون مستخدمة بأسماء مستقبِل أخرى): `allProductAddons`، `allProducts`، `printErrorNotification`، `clearPrintErrorNotification`، `printLastOrderReceipt`، `updateCartItemAddons`، `updateCartItemNote`، `dismissProductVariantSelection`، `currentUser`.

**الإجراء الإلزامي لكل عضو:** `grep -rn "\bالاسم\b" app/src/main app/src/test app/src/androidTest`. لا تحذف إلا إذا كانت كل نتيجة خارج `PosViewModel.kt` تعود لـ ViewModel آخر يملك العضو نفسه (مثل `currentUser` في `SessionViewModel`) أو لا نتائج. إذا وجدت استخداماً حقيقياً، انقله إلى مالكه الصحيح بدل الحذف. بعد الحذف احذف أيضاً الحقول والاستيرادات التي صارت بلا استخدام.

**القبول:** لا عضو عام في `PosViewModel` بلا مستخدم. الاختبارات خضراء.

### الخطوة 3 — نقل الأعضاء غير الخاصة بالبيع إلى مالكيها

| العضو الحالي في `PosViewModel` | المالك الجديد |
| --- | --- |
| `allCategories`, `allCategoryNames` | `ProductsViewModel` (إن كان يملك تدفقاً مطابقاً فأعد استخدامه ولا تكرر) |
| `nearExpiryProducts` (+`expiringBatches`) | `InventoryViewModel` |
| `createAndSaveCustomer` | `CustomersViewModel` / `PartiesViewModel` (ثم تستدعي الشاشة `selectCustomer` من حالة السلة، لا من الـ ViewModel الآخر) |
| `reports` (`ReportOperations`) | `ReportsViewModel` |
| `loadOrderForEdit`, `cancelOrderEdit` | تبقى في طبقة السلة (تعديل طلب يحمّل السلة) |

احذف كل عضو من `PosViewModel` بعد ترحيل قرّائه (القاعدة 8). لا تعتمد `ViewModel` على آخر: مرِّر البيانات عبر الشاشة أو عبر حالة مشتركة.

**القبول:** `PosViewModel` لا يحتوي أي عضو خارج: بحث وفلتر المنتجات، السلة، نوع الطلب والتوصيل والخصم، اختيار العميل للسلة، الفواتير المعلّقة، الباركود، تعديل الطلب، الدفع والإيصال.

### الخطوة 4 — إزالة `AppContainer`/`GlobalContext` وتقسيم الدفع

1. احذف القيمة الافتراضية `GlobalContext.get().get()` والقيم الافتراضية لـ `SessionState` و`SettingsState` و`CartState` و`CheckoutState` من مُنشئ `PosViewModel`. المُنشئ يستقبل مستودعات وحالة مشتركة فقط (لا `AppContainer`). سجِّله في `AppModule.kt` بـ `viewModel { PosViewModel(...) }` مع `get()`.
2. حدِّث الاختبارات التي تبنيه: `TestViewModels.kt` (يمرر المعاملات صراحةً حالياً)، `UiSmokeTest.kt`، `ReportsQueriesPageTest.kt`. لا تحذف اختباراً.
3. إذا بقي `PosViewModel.kt` > 300 سطر بعد الخطوات 1–3، فاستخرج **`CheckoutViewModel`**: `checkout`، حالة الإيصال (`lastCheckoutReceipt`, `lastCheckoutOrder`, `lastCheckoutItems`, `checkoutInProgress`, `printErrorNotification`)، `retryLastPrint`، `printLastOrderReceipt`، `printOrderDirectly`، `kitchenPreviewText`، `printKitchenTicket`، `dismissReceipt`. يقرأ السلة من `CartState` المشتركة (singleton) ولا يعتمد على `PosViewModel`. تحصل شاشات البيع على الاثنين بـ `koinViewModel()`.
4. احذف `PosViewModel.kt` من `config/quality/file-length-baseline.json` ومفاتيحه المنتهية من `app/detekt-baseline.xml`.

**القبول:** `wc -l` لكل ViewModel ≤ \~300، و`grep -rn "GlobalContext\|AppContainer" app/src/main/java/com/moamen/pos/ui/viewmodel` لا يعطي نتيجة داخل مُنشئ أي ViewModel، و`grep -R "PosViewModel" app/src/main` لا يظهر إلا في شاشات البيع و`AppModule.kt` و`MainActivity.kt` (لأجل التوجيه).

### الخطوة 5 — تقسيم الملفات السبعة فوق 500 سطر

كل ملف من الستة الأولى هو composable واحد ضخم، و`ReceiptBitmapRenderer` هو `object` واحد. يُقسَّم بالاستخراج وليس بإعادة الكتابة:

- استخرج المقاطع المتجانسة (رأس، قائمة، حوار فرعي، شريط إجراءات) إلى composables جديدة في ملفات جديدة بنفس المجلد، **اسم كل ملف = اسم الدالة العامة فيه**.
- ارفع الحالة (state hoisting): الدالة المستخرجة تأخذ القيم ودوال الاستدعاء كمعاملات، ولا تقرأ ViewModel.
- اجعل `private` المنقولة `internal` فقط عند الحاجة. قبل ذلك تحقق أن الاسم فريد داخل نفس الـ package (`grep -rn "fun الاسم(" المجلد`) لأن `internal` ينهي سماح التكرار الذي توفره `private`.
- كل دالة مستخرجة ≤ 60 سطراً، وكل ملف ≤ 500 (الأفضل ≤ 350).
- `ReceiptBitmapRenderer`: انقل مجموعات دوال الرسم المتجانسة إلى ملفات extension أو كائنات `internal` مساعدة، وأبقِ الواجهة العامة (`ReceiptBitmapRenderer.render...`) بلا تغيير في التواقيع. يوجد له اختبارات/أنماط طباعة، فشغّلها.
- تغيير السلوك أو الترتيب البصري ممنوع. التعديل الوحيد المسموح هو الاستخراج.
- بعد كل ملف: أعد مفاتيح detekt/lint للدوال المنقولة (البند 5 من الإجراء)، واحذف الملف من `file-length-baseline.json`.

الترتيب المقترح (الأقل مخاطرة أولاً): `ActivationScreen` ثم `DashboardAlertsDialog` ثم `BackupRestoreScreen` ثم `CancelInvoiceDialog` ثم `CallerIdComponents` ثم `OrdersScreen` ثم `ReceiptBitmapRenderer`.

**القبول:** `find app/src/main -name '*.kt' | xargs wc -l | awk '$1>500 && $2!="total"'` لا يعطي شيئاً.

### الخطوة 6 — طبقة `domain`

التسعير والوردية والمخزون منجزة. المطلوب فقط: افحص `*Operations` و`util/` بحثاً عن منطق أعمال نقي (حسابات بلا `Context` ولا `Flow`) وانقله إلى `domain/` بنفس الكود مع اختبار JVM. **لا تخترع منطقاً جديداً.** إن لم تجد شيئاً، سجِّل ذلك في `ROADMAP.md` وانتقل.

**القبول:** `grep -rln "import android" app/src/main/java/com/moamen/pos/domain` لا يعطي شيئاً.

### الخطوة 7 — `UiState` (حالة الواجهة)

1. قِس أولاً: `grep -rc "mutableStateOf" app/src/main/java/com/moamen/pos/ui/screens | sort -t: -k2 -nr | head -10`.
2. لأعلى 5 شاشات فقط في كل دفعة: `data class XxxUiState` + `sealed interface XxxUiEvent` (أو `onAction`) داخل ViewModel الشاشة، والشاشة تجمع `uiState` وتُرسل أحداثاً (تدفق أحادي الاتجاه).
3. حالة النماذج المؤقتة تبقى `rememberSaveable` أو تنتقل للـ ViewModel. لا تنقل حالة عرض بحتة (تمرير، توسيع قائمة).
4. ممنوع إنشاء `UiState` فارغ أو شكلي.

**القبول:** لكل شاشة مُهاجَرة `UiState` حقيقي ومُختبَر، ولا يتجاوز أي ViewModel \~300 سطر.

### الخطوة 8 — `AppIcons` إلى vector drawables (مؤجَّلة)

الملفات الأربعة (`AppIcons`, `AppIconsPartA/B/C`) كلها أقل من 500 سطر، فلا تخالف بوابة الطول. التحويل يحتاج مقارنة بصرية على جهاز لا يمكن أتمتتها، ولا فائدة معمارية تُذكر. **لا تُنفَّذ ضمن هذه المرحلة** إلا بطلب صريح من المالك، وتُسجَّل في `ROADMAP.md` كقرار مؤجَّل.

## 5. تعريف الاكتمال (أرقام قابلة للفحص)

- `bash scripts/phase3/verify.sh` ينجح. وCI الرئيسي أخضر (البناء، الاختبارات، spotless، detekt، lint، Kover ≥ 39%، تطابق مخطط Room).
- لا ViewModel فوق \~300 سطر، ولا ملف إنتاجي فوق 500 سطر.
- `GlobalContext` و`AppContainer` غائبان عن مُنشئات الـ ViewModels.
- `config/quality/file-length-baseline.json` لا يحوي ملفات إنتاجية.
- مجموع `no-arabic-literals` في `architecture-baseline.json` لم يزد عن 4041.
- `docs/ROADMAP.md` و`CHANGELOG.md` محدَّثان بالأرقام.
- **اختبار يدوي إلزامي على جهاز قبل الدمج** (الأخضر لا يثبت صحة السلوك): بيع كامل بكل طرق الدفع، تعليق واسترجاع فاتورة، طباعة إيصال وتذكرة مطبخ، إلغاء فاتورة، نسخ احتياطي واستعادة، تفعيل، مزامنة.

## 6. المحظورات النهائية

لا تُعدِّل تعريفات الاختبارات لتمريرها، ولا تُضف `@Suppress` أو مفاتيح baseline جديدة، ولا تُغيّر منطق الأعمال أثناء النقل، ولا تدمج خطوتين في دفعة واحدة، ولا تتجاوز فشل `verify.sh`. إن تعذّر إنجاز جزء بأمان فنفِّذ الجزء الآمن وسجِّل السبب بدقة في `docs/ROADMAP.md` وأنهِ الدفعة خضراء.
