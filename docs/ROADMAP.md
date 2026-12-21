# خطة الارتقاء بتطبيق Mo'men POS إلى المستوى الاحترافي

*مبنية على فحص ثابت (بدون بناء أو تشغيل) لمستودع MoamenPos-main: 441 ملف Kotlin، حوالي 92 ألف سطر، والوحدات `:app` و`:keygen` و`:baselineprofile`. الأرقام مستخرجة بالبحث النصي فهي تقريبية ويجب التحقق منها أثناء التنفيذ.*

## حالة التنفيذ (محدَّثة 17 نوفمبر 2026)

| المرحلة | الحالة |
| --- | --- |
| 0 أمان | ملغاة بقرار المالك |
| 1 هيكل (1.1 إلى 1.4) | منفَّذة: namespace وحزم ومسارات مطابقة، نظافة الريبو، imports. أُغلقت لاحقًا: `README.md` في الجذر، وحذف `public/assets/aistudio/` (بقايا برومبتات وصور ونسخ خطط). **المتبقي:** ضع hash الـ commit الحقيقي لـ `spotlessApply` في `.git-blame-ignore-revs` بعد تنفيذه (لا يمكن من هنا: المستودع بلا git) |
| 2 أدوات الجودة | **مكتملة (بندان متبقيان صغيران، انظر أدناه).** المنفَّذ فعليًا في المستودع: Spotless/ktlint 1.8.0 مع قواعد Compose، detekt 1.23.8 مع baseline، Android lint (`abortOnError` و`warningsAsErrors` مع baseline)، Kover مع حد أدنى `minBound`، Dependabot أسبوعي، CI من ثلاث وظائف مع `concurrency`، **وأُضيف في هذه الخطوة:** `check_architecture.py` (تطابق الحزمة/المسار، منع Dao/`AppDatabase` في `ui`، منع نصوص عربية جديدة، منع `GlobalScope`/`runBlocking`) و`check_file_length.py` (حد 500 سطر لكل الملفات مع ratchet) بـ baseline في `config/quality/`، وملخص التغطية على كل PR، واختبارات للسكربتات (35 اختبارًا)، و`.git-blame-ignore-revs`، و`docs/QUALITY.md`. **المتبقي:** (1) `allWarningsAsErrors` لمترجم Kotlin يحتاج تشغيل المترجم أولًا لإصلاح أي تحذير، (2) إعادة تفعيل قواعد Compose المعطّلة في `.editorconfig` تدريجيًا (البند 2.6د). ملاحظة: التحقق من Gradle (spotless/detekt/lint/test) يجري على GitHub Actions، وهذه الخطوة اختُبرت محليًا بسكربتاتها فقط |
| 4 بيانات وأداء | **منفَّذة 4.1 إلى 4.4 (12 نوفمبر 2026) وإعادة تسمية `passwordHash`، **وجُمِّد المخطط v1 (13 نوفمبر 2026، بعد بناء أخضر وتطابق التصدير مع الملف المرفوع): أي تغيير بعده = رفع الإصدار + Migration.** و4.5 منفَّذة (13 نوفمبر 2026: حُذف آخر `runBlocking`؛ أُضيف `AppDispatchers` وصار كل `Dispatchers.IO` في كود الإنتاج يمرّ منه (66 استخدامًا، صفر مباشر بعد الآن)؛ في `CatalogOperations` و`ReportsScreen` و`SyncManager` حُوِّل معه `Dispatchers.Main` و`Default` أيضًا لأن حدّ الطول لا يسمح بسطر import إضافي، وبقية `Main` و`Default` في `ui/viewmodel` والشاشات على حالها؛ أُضيف `PosApplication` يفعّل `StrictMode` (`detectAll` + `penaltyLog` فقط) تحت `BuildConfig.DEBUG`، فلا يغلق التطبيق ولا يعمل في الإنتاج؛ لا اختبار آلي لـ `StrictMode` ولم يُشغَّل Gradle، والتحقق على CI).** **4.1:** `allOrders` و`allOrderItems` حُذفا؛ الطلبات في الواجهة نافذة (`loadedOrders`: آخر 90 يومًا + الوردية المفتوحة + ما تطلبه الشاشة عبر `OrdersWindowEffect`) فوق `getOrdersFrom` المفهرس؛ عدد الفواتير بـ `COUNT(*)`؛ طلبات المتصل بالاستعلام؛ التصدير والنسخ يقرآن القاعدة كاملة بـ `*Sync`؛ اختبارات `Phase4OrdersWindowTest` وخطة `EXPLAIN`. **انحراف عن النص:** استُعملت نافذة زمنية لا Paging 3 (فلتر «الكل» والبحث يوسّعان النافذة عند الطلب)، و`getAllStockMovementsSync` و`getAllOrdersSync` باقيان لأن النسخ الاحتياطي يحتاج كل الصفوف. لم تُجرَّب قاعدة بـ 100 ألف طلب. **4.2:** `AppDateFormatter` (java.time، لغة ومنطقة صريحتان، آمن مع الخيوط) حلّ محل كل `SimpleDateFormat` (صفر في الكود)، مع `coreLibraryDesugaring`، واختبارات حدود اليوم والتوقيت الصيفي والخيوط. ما كان يستعمل `Locale.getDefault()` صار `Locale.US`. **4.3:** `check_schema_freeze.py` وخطوته في CI و8 اختبارات؛ **إعادة التسمية نُفِّذت:** `User.password` صار `passwordHash` مع `@ColumnInfo(name = "password")` فلا يتغير العمود ولا مفتاح JSON في النسخ الاحتياطي ولا `identityHash`؛ عُدِّل `fieldPath` في `1.json` يدويًا ويحميه `Phase4PasswordColumnTest` (العمود، مفتاح النسخة، الـ round-trip، `fieldPath`) و`Phase8SchemaFreezeTest` (بصمة التشغيل = بصمة الملف). لم يُبنَ المشروع، فالتغيير غير مُترجَم بعد. **لم يُجمَّد المخطط بعد** (ملف التجميد فارغ عمدًا): بعد أول بناء أخضر تأكد أن `git diff app/schemas` فارغ (أي أن Room ولّد الملف نفسه حرفيًا)، ثم شغّل `python3 scripts/check_schema_freeze.py --freeze` وادفع `config/quality/schema-freeze.json`. **4.4:** نسخة تلقائية قبل الاستعادة في `filesDir/pre_restore_backups` (آخر 3)، ثم `integrity_check` و`foreign_key_check`، ورجوع تلقائي عند الفشل، مع اختبارات؛ لا يوجد نسخ لملف القاعدة في التطبيق (النسخ JSON) فلا حاجة لـ WAL checkpoint. لا اختبار لرجوع الاستعادة الكامل ولا لملف تالف بعد. **لم يُشغَّل Gradle (لا شبكة):** البناء والاختبارات وspotless وdetekt وlint تُتحقق على GitHub Actions، والمنفَّذ محليًا فقط سكربتات الجودة (43 اختبارًا) |
| 5 أخطاء وسجلات | **مكتملة 5.1–5.5 (13 نوفمبر 2026).** 5.1: `AppLog` و`LogSanitizer` و`RollingFileLogSink` مع تدوير محلي وحجب بيانات العملاء؛ 5.2: `CrashHandler` و`CrashReporter` محليان بلا إرسال تلقائي؛ 5.3: تصدير تشخيص اختياري يختار المستخدم مكان حفظه. 5.4: أُضيف `AppError`/`AppResult` وتحويل الأخطاء المتوقعة إلى رسائل `strings.xml`، وأصبحت معاملات البيع والشراء والإلغاء والمرتجع تُرجع نتائج typed؛ استُبدلت catches العامة باستثناءات محددة مع إعادة رمي `CancellationException`. المتبقي 4 حدود `catch (Exception)` فقط، لكل منها تعليق مبرر وإعادة صريحة للإلغاء. 5.5: روجعت توجيهات `@Suppress` وأضيفت مبرراتها أو أزيل غير اللازم، ولا توجد `!!` في كود الإنتاج. **التحقق المحلي:** `testDebugUnitTest`, `spotlessCheck`, `detekt`, `lintDebug`, `koverVerify` نجحت جميعًا، مع ترجمة debug وrelease؛ لم يُختبر تصدير التشخيص على جهاز فعلي. |
| 8 الإصدار والتشغيل | **اكتملت إعدادات الإصدار وسلسلة التوريد والأداء:** SemVer من tag، `versionCode` من رقم تشغيل CI، معرّف debug منفصل، توقيع Release محمي، نشر الوسم الأصلي بعد فحص تشغيل R8، ورفع mapping؛ أُضيفت قوائم فحص الجهاز، Baseline Profile وMacrobenchmark، Gradle dependency verification/locking، وفحص Trivy أسبوعي، وثُبّتت Actions بـ SHA مع صلاحيات دنيا. **التحقق المحلي (13 نوفمبر 2026):** نجح `:app:assembleRelease` مع مفتاح PKCS12 مؤقت حُذف بعد البناء، وتحقق `apksigner` من توقيع APK؛ كما تأكد وجود مهمة `:app:generateBaselineProfile`. لم تتوفر صورة نظام أو AVD أو جهاز Android متصل، لذا لم يُشغّل smoke test أو benchmark محليًا؛ اختبار بدء Release على المحاكي مهيأ في CI عند إصدار tag. تبقى اختبارات البيع والطباعة والنسخ/الاستعادة والتفعيل والمزامنة على POS فعلي شرطًا يدويًا قبل التوزيع. |
| 3 المعمارية | قيد التنفيذ: أُنجز أساس 3.1 باستخدام Koin و`PosApplication` و`WorkManager.Configuration.Provider`، وحُوّلت وجهات الملاحة إلى مسارات typed، واستُبدلت جميع عمليات جمع الحالة في Compose بـ`collectAsStateWithLifecycle`. في 3.2 انتقلت تدفقات القراءة لشاشات المنتجات والعملاء والمخزون والورديات والصندوق إلى `ProductsViewModel` و`CustomersViewModel` و`InventoryViewModel` و`ShiftsViewModel` مع إبقاء عمليات التعديل على واجهة `PosViewModel` الانتقالية. في 3.3 أصبحت مُنشئات تقارير الواجهة تعتمد `ReportRepository` بدل أنواع DAO مباشرة، وتدفقات بيانات شاشة التقارير أصبحت ضمن `ReportsViewModel`؛ كما نُقلت حسابات التسعير وإقفال الوردية إلى طبقة domain مع واجهات توافق واختبارات. **أُنجز لاحقًا (16 نوفمبر 2026):** لا يوجد أي استيراد Dao في `ui` (القراءات عبر `LookupRepository` و`ExportRepository` و`DatabaseMaintenance`، والـ baseline صفر)، وقُسّمت `CancelInvoiceDialog` و`DrawerExtraDialogs` و`OrdersScreen` و`SyncSettingsScreen`. ثم قُسّمت `UserPermissionsScreen` و`ProductVariantsDialog` و`ReportRenderer` و`LoginScreen` و`CartCustomerSections` و`PrinterConfig` و`AppIcons` (400 سطر بدل 1737). المتبقي من الملفات الكبيرة ملفات الكلاس الواحد (`BackupRestorer` و`PosRepository` و`SyncManager` و`SyncMergeEngine` و`BackupSerializer` و`CatalogOperations` و`CartOperations`) وتحتاج تقسيمًا على مستوى التصميم. لم يُشغَّل Gradle، والتحقق على CI. **أُنجز لاحقًا (16 نوفمبر 2026، تتمة 3.2):** نُقلت عمليات الكتابة من `PosViewModel` (1775 سطرًا) إلى `ReturnsViewModel` (طلبات/إلغاء/مرتجعات) و`InventoryViewModel` (مخزون) و`ProductsViewModel` (كتالوج ووصفات) و`SuppliersViewModel` (مشتريات) و`SessionViewModel` (دخول ومستخدمون) و`ShiftsViewModel` (ورديات ومصروفات وحركات الدرج)، فبقي في `PosViewModel` 869 سطرًا. الحالة المشتركة عبر `SessionState` (المستخدم الحالي وعدّاد محاولات الدخول) و`SettingsState` (الإعدادات وقفل الحفظ) كـKoin singletons، مع `AppSettingsStore` و`ReceiptContext` لمنطق الإعدادات والإيصال المشترك. اختبارات الصلاحيات تعمل عبر `TestViewModels`. **المتبقي:** ما زال `PosViewModel` فوق 300 سطر ويحوي السلة والدفع والطباعة والمزامنة والنسخ الاحتياطي وتصدير/استيراد الإكسل والعملاء والموردين؛ نقل المزامنة والنسخ والإكسل مؤجَّل لأنها مرتبطة بدورة حياة `PosViewModel` على مستوى الـActivity وبقوائم الكتالوج التي يقرأ منها التصدير `.value`. (حُدِّث الوضع في فقرة 17 نوفمبر أدناه.) **قرار المالك (16 نوفمبر 2026) حلّ محلّه طلب إنهاء الجزء كاملًا (17 نوفمبر).** **3.4b (جزئي):** حُوِّلت 110 حالة نموذج بسيطة (قيمة ابتدائية حرفية: نص أو رقم أو منطقي) في 35 ملف شاشة من `remember` إلى `rememberSaveable` فلا تضيع عند تدوير الشاشة؛ استُثنيت كلمات المرور وملفات الشاشات الأربع الضخمة الموجودة في baseline (`OrdersScreen` و`CancelInvoiceDialog` و`CallerIdComponents` و`BackupRestoreScreen`) كي لا تكبر. لم يُنفَّذ نمط `UiState`/`onAction` ولا الحالات غير البسيطة (كائنات وقوائم). ملاحة typed (3.5) نُفِّذت سابقًا. نُقل إلى `domain` أيضًا `UnitConversionCalculator` (حسابات تحويل الوحدات) و`sanitizeStoredVatRate` (تنظيف نسبة الضريبة)، وهما بلا اعتماد على Android وتحميهما اختباراتهما الموجودة. المتبقي: بقية منطق الأعمال في `util/` ذات الاعتماد على Android (طباعة ونسخ) لا تنتقل كما هي. التحقق هنا بمقارنة أخطاء مترجم Kotlin قبل/بعد (ما بقي ضجيج مكتبات خارجية فقط) وسكربتات الجودة؛ Gradle والاختبارات على CI. **تحديث 17 نوفمبر 2026 (إنهاء 3.2 و3.4):** (1) `PosViewModel` نزل من 869 إلى 491 سطرًا: خرجت منه المصادقة (`SessionViewModel` مع `SessionState` المشترك وقفل المحاولات الواحد)، والورديات (`ShiftsViewModel`)، والعملاء والموردون والمتصل (`PartiesViewModel`)، والمزامنة (`SyncBackupViewModel`)، والاستيراد والتصدير (`DataTransferViewModel`)، والإعدادات (`SettingsViewModel`)؛ وتشاركت الحالة عبر singletons في Koin (`SessionState` و`SettingsState` و`CartState` و`CheckoutState`)، وما يحمل حالة محلية للنسخة (حوار المزامنة والمتصل) يُؤخذ من نطاق الـActivity (`ActivityViewModels.kt`). (2) إصلاح خطأ DI: كان `InventoryViewModel` يُسجَّل في Koin بدون `SessionState` المشترك فتُحسب صلاحياته على جلسة فارغة. (3) تقسيم الملفات الكبيرة نقلًا حرفيًا بلا تغيير سلوك: `BackupRestorer` (1082 ← 96)، `BackupSerializer` (718 ← 21)، `PosRepository` (954 ← 445؛ صار يرث `PosCatalogRepository` وتفوّض البيع والمرتجع والنسخ لـ`PosRepositoryOperations`)، `SyncMergeEngine` (923 ← 410)، `SyncManager` (889 ← 495)، `PrinterConfig` (814 ← 393)، `CatalogOperations` (742 ← 325)، `CartOperations` (558 ← 379)، `CashExpenseReports` (683 ← 383)، `StoreSalesReports` (643 ← 269)، `SyncPayloadConverter` (567 ← 440)، `ProductVariantDao` (552 ← 401) و`StockDao` (542 ← 339) (واجهة أب جديدة للاستعلامات المجردة). نزل عدد الملفات فوق 500 سطر في baseline من 31 إلى 17. (4) **المتبقي صراحةً:** ملفات فيها دالة مركّبة واحدة تتجاوز 450 سطرًا لا يُقسَّم نقلًا حرفيًا لأن حالتها المحلية مشتركة بين أجزائها: `ReceiptBitmapRenderer.draw` و`OrdersScreen` و`CallerIdComponents` و`BackupRestoreScreen` و`DashboardAlertsDialog` و`CancelInvoiceDialog` و`ActivationScreen` (بين 536 و655 سطرًا)، إضافة إلى 10 ملفات اختبار طويلة (516 إلى 1096). نمط `UiState`/`onAction` (3.4b) لم يُنفَّذ إلا في صورته الجزئية أعلاه. بقيت معاملات `viewModel: PosViewModel` غير المستخدمة في بعض الشاشات. كل هذا لم يُبنَ بـGradle هنا؛ التحقق بمقارنة أخطاء مترجم Kotlin والسكربتات، وCI هو الحَكَم. |
| 6 الواجهة | لم تبدأ |
| 7 الاختبارات | مستمرة |
| 9 التوثيق | لم تبدأ |

## 1. الوضع الحالي

**نقاط القوة (تُحفظ ولا تُمس):** المبالغ والكميات بأعداد صحيحة (`Money.kt`, `Qty.kt`)، كلمات المرور بـ PBKDF2 مع مقارنة ثابتة الزمن، تشفير النسخ الاحتياطي (`BackupCrypto`)، ترخيص بتوقيع ECDSA، مخطط Room مُصدَّر، `allowBackup=false` مع قواعد استبعاد، 85 ملف اختبار، CI يشغّل الاختبارات والـ lint، version catalog، وتقسيم الشاشات إلى مجلدات.

**الفجوات (مرتبة بالأهمية):**

- **أمان:** المفتاح الخاص للتراخيص مكتوب نصًا داخل `keygen/.../LicenseKeyring.kt` في المستودع. `TrialServer.kt` فيه `SERVER_URL` و`SERVER_KEY` ثابتان ويُرسل المفتاح في رابط GET. ملفا `generate-keystore.yml` و`generate-release-keystore.yml` يطبعان محتوى الـ keystore وكلمات المرور في ملخص تشغيل GitHub Actions.
- **هيكل:** نُقل مصدر `:app` إلى الحزمة `com.moamen.pos` وطابق الـ namespace؛ ما زالت حزم الشاشات الفرعية تحتاج إلى مطابقة مسارات مجلداتها في البند 1.2. وحدة keygen تطابق namespace الخاص بها.
- **معمارية:** لا يوجد DI ولا كلاس `Application`. `PosViewModel` فيه 1502 سطر و201 دالة وينشئ قاعدة البيانات والـ repositories بنفسه (46 موضع `getInstance/getDatabase`). شاشات التقارير (8 ملفات) تستدعي Dao أو `AppDatabase` مباشرة من الـ UI. 14 ملفًا أكبر من 700 سطر.
- **بيانات وأداء:** استعلامات بلا حد: `SELECT * FROM orders` (مرتان) و`order_items` (مرتان) و`stock_movements`، وتُعرض كلها في الذاكرة عبر `StateFlow`. 97 استخدامًا لـ `SimpleDateFormat` في 38 ملفًا.
- **أخطاء وسجلات:** 120 `catch (Exception)` عام، 36 `Log/println`، 12 `!!`، موضعان `GlobalScope/runBlocking`، 11 `@Suppress`.
- **واجهة:** حوالي 4003 نص عربي مكتوب داخل 256 ملف Kotlin، وفي `strings.xml` نص واحد، و`stringResource` لا يُستخدم أبدًا. 242 `remember { mutableStateOf }` مقابل 4 `rememberSaveable` (الحالة تضيع عند تدوير الشاشة). 201 `contentDescription = null` في 79 ملفًا. 4 `@Preview` فقط. 13 `collectAsState` بدل `collectAsStateWithLifecycle`.
- **أدوات:** لا ktlint ولا detekt ولا Spotless ولا `.editorconfig` ولا تغطية اختبارات. Compose BOM هو 2024.09.00 (قديم). `androidTest` فيه ملف نموذجي واحد فقط.
- **إصدار:** `isMinifyEnabled = false` وملف `proguard-rules.pro` فارغ فعليًا، و`versionCode = 1` ثابت.
- **نظافة الريبو:** `test_info.txt` (50KB) و`test_output.txt` وملفا zip لوجز داخل `public/assets/aistudio/` وخطتان `.md` كبيرتان في الجذر، ولا يوجد LICENSE أو CHANGELOG أو وثيقة معمارية.

## 2. قواعد التنفيذ (لأي مساعد AI ينفّذ الخطة)

1. خطوة واحدة = طلب دمج واحد (PR) صغير. ممنوع خلط إعادة الهيكلة بتغيير السلوك.
2. بعد كل خطوة: بناء كامل + كل الاختبارات + lint على GitHub Actions، ولا ينتقل للخطوة التالية قبل أن تنجح.
3. بعد كل تعديل على الكود يُسلَّم المستودع كاملًا كملف zip وليس الملفات المتغيرة فقط.
4. قاعدة البيانات حاليًا v1 والتطبيق لم يُوزَّع، فتعديل المخطط حر الآن. **نقطة التجميد:** بعد المرحلة 4 يُجمَّد المخطط، وأي تغيير بعدها = رفع الإصدار + Migration + اختبار ترحيل.
5. لا حذف لسلوك موجود دون اختبار يثبت أن السلوك لم يتغير (اختبار توصيف قبل إعادة الهيكلة).
6. التعليقات بالعربية مقبولة، لكن أسماء الأصناف والدوال والمتغيرات إنجليزية دائمًا.

## المرحلة 0: ملغاة بقرار المالك

أُبقي الوضع الحالي للمفاتيح (الترخيص وخادم التجربة) كما هو، فلا تُنفَّذ بنود هذه المرحلة. بند واحد غير متعلق بالمفاتيح نُقل إلى 4.3: إعادة تسمية `User.password` إلى `passwordHash`. المفاتيح مكتوبة نصًا داخل المستودع، فيبقى المستودع خاصًا ولا يُشارك منه ملف zip مع أحد.

## المرحلة 1: تنظيف الهيكل (ميكانيكي منخفض المخاطر)

**1.1 الـ namespace والحزم**

- `:app`: غيّر `namespace` إلى `com.moamen.pos` وانقل مجلدات المصدر من `com/example` إلى `com/moamen/pos` (الإنتاج والاختبارات). حدّث كل `package` و`import` وأي مرجع `.MainActivity` في الـ manifest.
- `:keygen`: انقل ملفاته إلى `com/moamen/keygen/...` ليطابق الـ namespace.
- معيار القبول: لا تبقى حزم افتراضية قديمة في المستودع، والبناء والاختبارات خضراء.

**1.2 مطابقة الحزمة للمجلد (189 ملفًا)**

- لكل ملف داخل `ui/screens/<feature>/` اجعل `package` مساويًا للمسار (`...ui.screens.customers` مثلًا) وحدّث الـ imports. نفّذ بسكربت ثم أصلح تعارض الأسماء الذي يظهره المترجم (الدوال `private`/`internal` المكررة بين الميزات).
- معيار القبول: سكربت يتحقق من تطابق `package` مع المسار يرجع صفر اختلافات، ويُضاف للـ CI.

**1.3 نظافة الريبو**

- احذف `test_info.txt` و`test_output.txt` وملفي الـ zip في `public/assets/aistudio/`. انقل `QUERIES_PAGE_PLAN.md` و`SETTINGS_FIXES.md` إلى `docs/` (أو احذفهما إن انتهى العمل بهما).
- أضف: `.editorconfig`، `.gitattributes` (إنهاء الأسطر)، `LICENSE` أو إشعار ملكية، `CHANGELOG.md` بصيغة Keep a Changelog، وقالب PR.
- قلّص `README.md` (18KB) إلى صفحة أو صفحتين: ما هو، كيف يُبنى، كيف يُختبر، روابط `docs/`.

**1.4 استبدل الأسماء الكاملة داخل الكود بـ imports** (مثل `com.moamen.pos.data.repository.CustomerContactsRepository(...)` في `PosViewModel`).

## المرحلة 2: أدوات الجودة التلقائية

هدفها أن تُفرض المعايير آليًا بدل الاعتماد على الانضباط اليدوي.

- **التنسيق:** Spotless مع ktlint ومعه قواعد Compose (`io.nlopez.compose.rules`). نفّذ التنسيق الشامل في commit واحد منفصل، وسجّله في `.git-blame-ignore-revs`.
  - **2.6ب (لم يُفعَّل بعد):** `allWarningsAsErrors` لمترجم Kotlin غير موجود في `build.gradle.kts` الحالي؛ تفعيله دون بناء قد يكسر الـ CI، فيُنفَّذ بعد قياس التحذيرات (الخطوات في `docs/QUALITY.md` القسم 6). أما الـ lint فمفعّل بـ `warningsAsErrors = true`.
  - **2.6ج (نُفِّذ):** ktlint 1.8.0 مع مجموعة Compose 0.6.8، وبعض القواعد معطّلة مؤقتًا في `.editorconfig` (`ktlint_compose_*` وغيرها). التنسيق الشامل لمرة واحدة: `./gradlew spotlessApply` في PR مستقل ثم تسجيل الـ hash في `.git-blame-ignore-revs` (القسم 7 من `docs/QUALITY.md`).
  - **2.6د (لاحقًا):** إعادة تفعيل قواعد Compose المعطّلة واحدة واحدة (الأقل مخالفات أولًا) في PRs مستقلة.
- **التحليل الساكن (نُفِّذ):** detekt 1.23.8 (`detekt.yml`) مع baseline للمخالفات الحالية (`app/detekt-baseline.xml` و`keygen/detekt-baseline.xml`) كي يكون الـ CI أخضر من اليوم، ثم يُشدَّد تدريجيًا. حد الدالة 60 سطرًا يفرضه detekt (`LongMethod`)، وحد 500 سطر للملف يفرضه `scripts/check_file_length.py` على كل الملفات (الموجود لا ينمو)، ومنع `!!` يفرضه `scripts/check_no_non_null_assertions.sh`، ومنع `GlobalScope` و`runBlocking` يفرضه `scripts/check_architecture.py` (مدخل `ForbiddenMethodCall` في detekt لا يعمل دون type resolution).
- **قواعد معمارية (نُفِّذت بسكربت Python بدل Konsist، انظر `docs/QUALITY.md`):** منع استيراد `*.dao.*` أو `AppDatabase` من حزم `ui` (الدَّين الحالي 20 في 15 ملفًا)، ومنع نصوص عربية جديدة داخل Kotlin في `main` (الدَّين الحالي 4056 نصًا، تذهب إلى `strings.xml` في 6.1)، وفرض تطابق الحزمة مع المجلد لكل مجموعات المصدر (صفر اختلافات).
- **Lint (نُفِّذ):** `abortOnError = true` و`warningsAsErrors = true` مع `lint-baseline.xml` للموجود، وأي مخالفة جديدة تفشل البناء. علم `allWarningsAsErrors` الخاص بمترجم Kotlin لم يُفعَّل بعد (يحتاج بناءً أولًا، انظر `docs/QUALITY.md` القسم 6).
- **التغطية (نُفِّذت):** Kover يفشل لو انخفضت التغطية عن `minBound` في `build.gradle.kts`، ويظهر جدول التغطية في ملخص الـ job وفي تعليق على كل PR مع اقتراح رفع الحد عندما يتسع (ratchet يدوي).
- **التبعيات (نُفِّذت):** Dependabot أسبوعيًا (Gradle وGitHub Actions) وكل تبعية في PR مستقل. Compose BOM الحالي 2026.09.00 مع Kotlin 2.4.21.
- **إعادة هيكلة الـ CI (نُفِّذت):** `quality` (اختبارات السكربتات، القواعد المعمارية، طول الملفات، `!!`، Spotless، detekt، lint) ثم `tests` (وحدة + Kover) ثم `build` (APK). `concurrency` يلغي التشغيلات القديمة، وبناء Release على `main`/`master` والـ tags فقط وبشرط وجود أسرار التوقيع.

## المرحلة 3: المعمارية

**تحديث التنفيذ 21 ديسمبر 2026:** استُخرجت متابعة الفواتير المعلقة والإضافات إلى `HeldInvoiceOperations`، وحساب المنتجات القريبة من انتهاء الصلاحية إلى `PosExpiryOperations`؛ واجهات `StateFlow` في `PosViewModel` بقيت كما هي. الملف انخفض من 472 إلى 436 سطرًا. اجتازت 46 اختبارات سكربت الجودة وفحوص المعمارية والطول و`!!` دون مخالفات جديدة. هذا لا يغلق المرحلة: `PosViewModel` ما زال أكبر من 300 سطر، ونمط `UiState/onAction` غير مكتمل، والحالات المعقدة لم تُحوّل كلها، كما لم تُثبت ترجمة Kotlin أو اختبارات Android عبر Gradle.

**التقدم الحالي:** اكتملت تهيئة Koin والمسارات typed وجمع التدفقات المرتبط بدورة الحياة. أُضيفت `ReportsViewModel` و`ReportRepository` لفصل بيانات التقارير عن DAO، ونُقلت حسابات النسبة المئوية للضريبة والخصم وإقفال الوردية إلى طبقة `domain` مع اختبارات JVM. انتقلت قراءات الطلبات والمنتجات والعملاء والمخزون والورديات والصندوق إلى `OrdersViewModel` و`ProductsViewModel` و`CustomersViewModel` و`InventoryViewModel` و`ShiftsViewModel`، مع بقاء عمليات التعديل على واجهة `PosViewModel` الانتقالية. قُسّم `SupplierReports` إلى ملفات منشئات أصغر، كل منها دون 500 سطر. تبقى المرحلة **قيد التنفيذ**: تفكيك بقية `PosViewModel`، نقل بقية منطق الأعمال، تقسيم الملفات الكبيرة وتحويل الأيقونات، واستكمال نمط حالة الواجهة.

**3.1 كلاس `Application` وحقن التبعيات**

- أنشئ `PosApplication` (مسجّل في الـ manifest) تهيّئ: السجلات، معالج الأعطال، `WorkManager`، وتُنشئ الرسم البياني للتبعيات.
- اعتمد Hilt (قياسي ويفحص وقت التجميع، وKSP موجود أصلًا). تحقق أولًا من توافقه مع AGP 9.1.1، فإن تعذّر فاستخدم Koin. معيار القبول: لا يوجد `getInstance` ولا `getDatabase` خارج وحدة الحقن.

**3.2 تفكيك `PosViewModel` (الأولوية القصوى معماريًا)**

- النمط: Strangler. استخرج ViewModel واحدًا في كل PR مع اختبارات، وأبقِ `PosViewModel` كواجهة انتقالية حتى تنتقل كل الشاشات، ثم احذفه.
- المقترح: `SessionViewModel` (المستخدم والصلاحيات)، `PosViewModel` (السلة والدفع فقط)، `OrdersViewModel`، `ProductsViewModel`، `InventoryViewModel`، `CustomersViewModel`، `SuppliersViewModel` (مع المشتريات)، `ReturnsViewModel`، `ShiftsViewModel` (مع الصندوق)، `ReportsViewModel`، `SettingsViewModel` (التطبيق والطابعة)، `SyncBackupViewModel`.
- الحد الأقصى لأي ViewModel حوالي 300 سطر، وتُحقن فيه Repositories وليس Dao.

**3.3 فصل الطبقات**

- الاتجاه الوحيد المسموح: UI ← ViewModel ← UseCase/Repository ← Dao. أنشئ `ReportRepository` تلتف عليه ملفات التقارير الثمانية بدل الوصول المباشر للـ Dao.
- انقل منطق الأعمال الموجود في `util/` (حساب الضريبة والخصم وإقفال الوردية) إلى طبقة `domain` نقية بلا اعتماد على Android، لتُختبر كاختبارات JVM سريعة.

**3.4 تقسيم الملفات الكبيرة** إلى أقل من 500 سطر: `BackupRestorer` (1037)، `PrinterConfig` (994)، `CancelInvoiceDialog` (918)، `UserPermissionsScreen` (879)، `SyncManager` (866)، `SyncMergeEngine` (837)، `OrdersScreen` (788)، `PosRepository` (747)، `CustomerReports` (734)، `BackupSerializer` (712)، `ReportDao` (708). **أُنجز تقسيم `SupplierReports`** إلى `SupplierReports` و`SupplierStatementReports` و`SupplierPaymentReports`، وكلها دون 500 سطر. و`AppIcons.kt` (1146 سطرًا) تُحوَّل إلى ملفات vector drawable.

**3.4b إدارة الحالة في الواجهة**

- كل شاشة لها `UiState` (data class) و`UiEvent`/`onAction` بنمط تدفق أحادي الاتجاه، بدل 242 حالة محلية.
- حالة النماذج تصبح `rememberSaveable` أو داخل الـ ViewModel، حتى لا تضيع عند تدوير الشاشة أو إعادة إنشاء العملية.
- استبدل الـ 13 `collectAsState` بـ `collectAsStateWithLifecycle`.

**3.5 الملاحة:** انقل مسارات النصوص (20 route) إلى مسارات typed بـ `@Serializable` (مدعومة في Navigation 2.8) مع kotlinx-serialization.

## المرحلة 4: البيانات والأداء

**4.1 الاستعلامات بلا حد**

- استبدل `SELECT * FROM orders` (مرتان في `OrderDao`) و`SELECT * FROM order_items` (مرتان) و`stock_movements` في `StockDao` باستعلامات مفلترة (نطاق تاريخ، وردية، حالة) أو تصفيح Paging 3 للقوائم الطويلة (سجل الطلبات، حركات المخزون، دفعات العملاء).
- احذف `allOrders` و`allOrderItems` من `PosViewModel`. التقارير تحسب المجاميع بـ SQL (`SUM`/`GROUP BY` في `ReportDao`) ولا تحمّل القوائم كاملة في الذاكرة.
- راجع الفهارس على `orders` (`createdAt` و`customerId` و`shiftId`) من ملف `schemas/.../1.json`، وتحقق بـ `EXPLAIN QUERY PLAN` في اختبار أن أهم الاستعلامات لا تمسح الجدول كله.
- معيار القبول: قاعدة تجريبية بـ 100 ألف طلب، شاشة الطلبات والتقارير تفتحان بلا تقطيع واستهلاك الذاكرة ثابت تقريبًا.

**4.2 التواريخ**

- استبدل 97 استخدامًا لـ `SimpleDateFormat` (غير آمن مع الخيوط ويعتمد على Locale الجهاز) بـ `java.time` مع `coreLibraryDesugaring` (لأن `minSdk = 24` و`java.time` يحتاج API 26).
- كلاس واحد `AppDateFormatter` بـ Locale ومنطقة زمنية محددتين صراحة. تُخزَّن التواريخ دائمًا كـ epoch بالمللي ثانية وتُعرض بالتوقيت المحلي.
- اختبارات لحدود اليوم التجاري (منتصف الليل، تغيير التوقيت) لأنها تؤثر على تقارير الورديات.

**4.3 سياسة المخطط والترحيل (نقطة التجميد)**

- قبل أول إصدار يُمسك بالمخطط v1: نفّذ كل تعديلات المخطط المؤجلة (منها إعادة تسمية حقل password إلى passwordHash والفهارس في 4.1).
- بعده: كل تغيير = رفع `version` + `Migration` صريح + اختبار `MigrationTestHelper` (مكتبة `room-testing` موجودة)، وملفات `schemas/*.json` تُدفَع للمستودع وليس للـ CI فقط. لا `fallbackToDestructiveMigration` أبدًا (التعليق في `AppDatabase` يطبّقه الآن).
- أضف قاعدة CI تفشل إذا تغيّر مخطط JSON دون ملف ترحيل جديد.

**4.4 سلامة البيانات**

- قبل أي استعادة: نسخة تلقائية للحالة الحالية، وبعدها `PRAGMA integrity_check` و`foreign_key_check`، ورجوع تلقائي للنسخة لو فشلت.
- `WAL checkpoint` قبل نسخ ملف القاعدة. اختبار استعادة ملف تالف أو ناقص وتأكد أن الرسالة واضحة وأن بيانات المتجر لا تتغير.

**4.5 الخيوط**

- احذف موضعي `GlobalScope/runBlocking`. أنشئ `DispatcherProvider` يُحقن بدل `Dispatchers.IO` المكتوب مباشرة (66 موضعًا) لتسهيل الاختبار. فعّل `StrictMode` في نسخة debug لكشف أي عمل ثقيل على الخيط الرئيسي.

## المرحلة 5: الأخطاء والسجلات

- **نموذج أخطاء:** `sealed interface AppError` ونتيجة `AppResult`. استبدل الـ 120 `catch (Exception)` باستثناءات محددة (`IOException` و`SQLiteException` إلخ). لا تبتلع `CancellationException` أبدًا، ورسائل المستخدم تأتي من `strings.xml`.
- **السجلات:** غلاف `AppLog` بدل 36 `Log/println`. في الإصدار: تحذيرات وأخطاء فقط في ملف محلي محدود الحجم ويدور. **ممنوع تسجيل** أرقام هواتف أو أسماء عملاء أو مبالغ عميل محدد.
- **الانهيارات:** `UncaughtExceptionHandler` في `PosApplication` يكتب تقريرًا محليًا، مع زر "تصدير ملف التشخيص" في الإعدادات (التطبيق يعمل أوفلاين). إرسال تلقائي (Crashlytics) اختياري وبموافقة صريحة فقط.
- **`!!` و`@Suppress`:** راجع الـ 12 والـ 11 واحدًا واحدًا، إما تزال أو يتبعها تعليق يشرح السبب.

## المرحلة 6: الواجهة والنصوص وإمكانية الوصول

**6.1 النصوص:** انقل حوالي 4003 نص إلى `strings.xml` ميزة ميزة بسكربت (مجلد شاشة في كل PR). المفاتيح بصيغة `feature_element_purpose`، و`plurals` للأعداد، ومعاملات `%1$s` بدل الدمج اليدوي. النصوص العربية تبقى في `values/` ويُضاف `values-en/` عند الحاجة. قوالب الطباعة (ESC/POS) يشملها النقل أيضًا حتى تكون قابلة للتخصيص.

**6.2 نظام التصميم:** اجمع الألوان المكتوبة داخل الشاشات (5 مواضع `Color(0x...)`) في الـ theme، وأنشئ قيمًا موحدة للمسافات والأشكال والخط. مكوّنات مشتركة في `ui/components`: `AppDialog` و`AppTextField` و`MoneyField` و`ConfirmDialog` و`EmptyState` و`ErrorState`. وحّد مئات الحوارات المتشابهة عليها.

**6.3 إمكانية الوصول:** راجع 201 `contentDescription = null` (الزخرفي يبقى null، أما الأزرار والأيقونات التفاعلية فتحتاج وصفًا عربيًا). أهداف لمس لا تقل عن 48dp، ودعم حجم خط حتى 200% بلا قصّ، وتباين ألوان 4.5:1، وترتيب تنقل التركيز من اليمين لليسار، ودعم قارئ الباركود المتصل كلوحة مفاتيح.

**6.4 المعاينات:** لكل مكون مشترك `@Preview` (الحالي 4 فقط) بحالات فاتح/داكن وحجم خط كبير وRTL و`@PreviewParameter`.

**6.5 التجاوب:** `WindowSizeClass` لتصميم منفصل للتابلت والوضع الأفقي (POS غالبًا يعمل على تابلت)، مع بقاء الحالة عند التدوير.

**6.6 حالات الواجهة:** كل قائمة لها حالة تحميل وفارغ وخطأ، وكل عملية مدمّرة (حذف، إلغاء فاتورة، إقفال وردية) لها تأكيد واضح.

## المرحلة 7: الاختبارات (تسير بالتوازي مع كل مرحلة)

الحالي: 85 ملف اختبار وحدة، و`androidTest` فيه اختبار نموذجي واحد فارغ. أضف:

- اختبارات DAO بقاعدة في الذاكرة، واختبارات الترحيل (4.3).
- اختبارات ViewModel بـ repositories وهمية و`StandardTestDispatcher` وTurbine.
- اختبارات Compose لستة مسارات حرجة: بيع نقدي، بيع آجل، مرتجع، إقفال وردية، نسخ/استعادة، تفعيل الترخيص. تُشغَّل ليليًا على Gradle Managed Devices.
- اختبارات screenshot (Roborazzi) للإيصال وتقرير Z وأهم الشاشات بـ RTL وحجم خط كبير.
- اختبارات خاصة بالتقريب في `Money` و`Qty` والضريبة والخصم (property-based)، واختبارات التقاء النتائج (convergence) وidempotency لـ `SyncMergeEngine`.
- بوابة Kover: المنطق والبيانات ≥ 80٪، والكل ≥ 60٪ (تُرفع تدريجيًا من القيمة الحالية).

## المرحلة 8: الإصدار والتشغيل

- **R8:** فعّل `isMinifyEnabled = true` و`isShrinkResources = true`، واكتب قواعد `proguard-rules.pro` (Room وML Kit وCoil وأي كلاس يُقرأ بالـ reflection في النسخ الاحتياطي). اختبار دخان إلزامي على نسخة Release: بيع، طباعة، نسخ/استعادة، تفعيل، مزامنة. احفظ ملف `mapping.txt` كـ artifact.
- **الإصدارات:** `versionName` من الـ tag (SemVer)، و`versionCode` تُحسب تلقائيًا من رقم تشغيل CI بدل `1` الثابت، وملاحظات الإصدار من `CHANGELOG.md`.
- **أنواع البناء:** أضف `applicationIdSuffix = ".debug"` لنسخة debug حتى تتعايش مع Release على نفس الجهاز.
- **الأداء:** Baseline Profile وMacrobenchmark للإقلاع وتمرير شبكة المنتجات.
- **سلسلة التوريد:** `gradle/verification-metadata.xml`، تنبيهات Dependabot، فحص ثغرات أسبوعي (OWASP dependency-check أو Trivy)، ثبّت إضافات GitHub Actions بـ SHA، واضبط `permissions:` الأدنى في كل workflow.
- **اختياري:** زر "فحص التحديث" يجلب آخر إصدار من GitHub Releases مع التحقق من التوقيع. ولو تقرر النشر على Google Play: نموذج Data safety وسياسة خصوصية وتصريح `READ_CALL_LOG`.

## المرحلة 9: التوثيق

- `docs/ARCHITECTURE.md`: الطبقات، خريطة الحزم، تدفق البيانات، المزامنة، الترخيص.
- `docs/adr/`: قرار موثّق لكل خيار مهم (المبالغ بالقرش، خيار DI، نهج المزامنة ونطاقها، سياسة الترحيل).
- مخطط ER مولد من `schemas/*.json`.
- `docs/RUNBOOK.md`: النسخ والاستعادة، إصدار التراخيص، خادم التجربة، تدوير المفاتيح، خطوات الإصدار، وحل مشاكل المزامنة.
- `CONTRIBUTING.md`: التسمية، قائمة مراجعة الـ PR، ورسائل commit بنمط Conventional Commits. KDoc للواجهات العامة في طبقة domain.

## 10. الترتيب والتقديرات

*تقديرات تقريبية لمساعد AI ينفّذ مع مراجعتك.*

| المرحلة | الجهد | المخاطرة | تعتمد على |
| --- | --- | --- | --- |
| 0 أمان (ملغاة) | 1–2 يوم | منخفضة | — |
| 1 هيكل | 2–3 أيام | منخفضة إلى متوسطة | 0 |
| 2 أدوات الجودة | 2 يوم | منخفضة | 1 |
| 3 معمارية | 2–4 أسابيع | عالية | 2 |
| 4 بيانات وأداء | 1–2 أسبوع | متوسطة | 2 (وجزئيًا 3.3) |
| 5 أخطاء وسجلات | 3–5 أيام | منخفضة | 3.1 |
| 6 واجهة | 2–3 أسابيع | متوسطة | 2 و3.4b |
| 7 اختبارات | مستمرة | — | بالتوازي |
| 8 إصدار | 3–5 أيام | متوسطة | 4 |
| 9 توثيق | مستمر | — | بالتوازي |

**الحد الأدنى قبل أول توزيع:** المرحلة 1، ثم المرحلة 2، ثم 4.1 إلى 4.4 (تجميد المخطط)، ثم 5 (عدا الانهيارات الاختيارية) والمرحلة 8 (R8 والتوقيع والإصدارات). باقي المراحل (المعمارية الكاملة، النصوص، نظام التصميم) تُنفَّذ بعده دون أن تمنع الإطلاق، لأنها لا تغيّر مخطط البيانات.

## 11. مؤشرات "المستوى الاحترافي" (قابلة للقياس في الـ CI)

- المستودع يبقى خاصًا ولا يُشارك منه ملف zip (المفاتيح الحالية مكتوبة فيه).
- لا تبقى حزم افتراضية قديمة، ولا اختلاف بين `package` والمسار.
- صفر نصوص عربية داخل Kotlin في `main`.
- صفر استيرادات Dao/`AppDatabase` داخل `ui`.
- أكبر ملف ≤ 500 سطر، وأكبر ViewModel ≤ 300 سطر.
- صفر `SimpleDateFormat` و`GlobalScope` و`runBlocking` و`!!` في كود الإنتاج.
- أقل من 10 حالات `catch (Exception)` عامة، كل واحدة مبررة بتعليق.
- تغطية Kover ≥ 80٪ للمنطق والبيانات.
- `isMinifyEnabled = true` ونسخة Release تجتاز اختبار الدخان.
- شاشة الـ POS تفتح في أقل من ثانيتين على جهاز متوسط، وسجل الطلبات سلس مع 100 ألف طلب.
- CI أخضر لكل PR ومدته أقل من 15 دقيقة.

## 12. تحفظات

- الفحص ثابت ولم يُبنَ أو يُشغَّل المشروع، والأرقام تقريبية.
- لم أراجع: منطق المزامنة الداخلي، صحة حسابات الضريبة والخصم، وكل شاشة على حدة. هذه تحتاج مراجعة مستقلة.
- توافق Hilt مع AGP 9.1.1 وترقية Compose BOM يحتاجان تحققًا وقت التنفيذ، فقد تظهر أخطاء ترجمة تحتاج إصلاحًا.
- المفاتيح التي وُجدت مكتوبة نصًا داخل هذا المستودع (ترخيص، خادم تجربة) تبقى كما هي بقرار المالك (المرحلة 0 ملغاة)، لذلك يجب أن يظل المستودع خاصًا.

> **تحديث تنفيذ المرحلة الثالثة (21 ديسمبر 2026):** استمر العمل على استعادة حالة النماذج، ونُقلت حالات primitive/form إضافية إلى `rememberSaveable` في محررات المنتجات والإضافات، الدفع/الورديات، المستخدمين، المرتجعات، والوصفات. العدد المقاس حاليًا هو **113** موضعًا لـ`remember { mutableStateOf(...) }` داخل `ui/screens`؛ ليس كلها حقولًا بسيطة، فبعضها كائنات نطاق أو مجموعات أو Jobs أو كلمات مرور تحتاج تصميم `UiState`/`Saver` صريحًا. اختبارات الجودة النصية (60 اختبارًا + architecture + file length + schema freeze + no `!!`) ناجحة. البناء بـGradle لم يبدأ لأن تنزيل Gradle 9.9.1 فشل بسبب DNS لـ`services.gradle.org`. المرحلة الثالثة **قيد التنفيذ وليست مكتملة**.


> **تحديث متابعة المرحلة الثالثة (21 ديسمبر 2026، دفعة جديدة):** فُصلت مسؤولية تدفقات كتالوج شاشة البيع والبحث والتصفية وأسماء الفئات إلى `PosCatalogOperations` بدل جمعها داخل `PosViewModel`، مع إبقاء واجهة التدفقات والدوال الحالية متوافقة للشاشات. انخفض `PosViewModel.kt` من 509 إلى 472 سطرًا. أُعيد قياس حالات Compose: 118 موضعًا `remember { mutableStateOf(...) }` و196 موضعًا `rememberSaveable { mutableStateOf(...) }` داخل `ui/screens`؛ الرقم السابق 113 كان غير دقيق. فحوص المعمارية وطول الملفات والمخطط وغياب `!!` واختبارات سكربتات الجودة الـ60 نجحت بعد التعديل. محاولة `:app:compileDebugKotlin` لم تصل إلى مرحلة الترجمة لأن Gradle Wrapper تعذر عليه حل `services.gradle.org` (DNS). لا تزال المرحلة الثالثة غير مكتملة: نمط `UiState/onAction` الشامل واختبارات Kotlin/Android لم يثبتا، و`PosViewModel` لا يزال أعلى من حد 300 سطر.

## المرحلة 3 (المعمارية): الحالة في 21 ديسمبر 2026

**غير مكتملة، ولم تُترجَم بعد.**

- أُنجز: إصلاح أخطاء الترجمة من الدفعة السابقة، حذف أعضاء غير مستخدمة (الخطوة 2، جزئياً)، إزالة `GlobalContext` من مُنشئ `PosViewModel` (الخطوة 4، جزئياً).
- متبقٍّ: الخطوتان 1 و3 (35 ملفاً خارج `ui/screens/pos` تذكر `PosViewModel`)، `CheckoutViewModel`، الملفات فوق 500 سطر (7 ملفات)، الخطوتان 6 و7.
- الخطوة 8 (`AppIcons`): مؤجَّلة بقرار.
- ملاحظة خلل (لم يُصلَح): `CheckoutState.printErrorNotification` لا تعرضه أي شاشة.
