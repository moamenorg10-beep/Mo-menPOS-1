# بوابات الجودة الآلية (المرحلة 2)

هذه الوثيقة تشرح كل فحص يعمل في الـ CI، وكيف تشغّله محليًا، وكيف تتعامل مع الـ baseline. الهدف أن تُفرض المعايير آليًا بدل الاعتماد على الانضباط اليدوي.

## 1. الفحوص وترتيبها في الـ CI

الملف: `.github/workflows/android.yml`. ثلاث وظائف متسلسلة: `quality` ثم `tests` ثم `build`. تُلغى التشغيلات القديمة تلقائيًا (`concurrency`)، ويُبنى Release على `main`/`master` والـ tags فقط وبشرط وجود أسرار التوقيع.

| # | الفحص | الأداة | يفشل متى | الـ baseline |
| --- | --- | --- | --- | --- |
| 1 | اختبارات السكربتات نفسها | `python3 -m unittest discover -s scripts/tests` | أي اختبار فاشل | لا |
| 2 | القواعد المعمارية | `scripts/check_architecture.py` | مخالفة جديدة (انظر 2) | `config/quality/architecture-baseline.json` |
| 3 | طول الملفات | `scripts/check_file_length.py` | ملف جديد فوق 500 سطر أو ملف قديم نما | `config/quality/file-length-baseline.json` |
| 3ب | تجميد مخطط Room | `scripts/check_schema_freeze.py` | تغيّر JSON مجمَّد، أو رفع الإصدار بلا `Migration(v, v+1)`، أو `fallbackToDestructiveMigration` | `config/quality/schema-freeze.json` (v1 مجمَّد منذ 13 نوفمبر 2026) |
| 4 | منع `!!` في الإنتاج | `scripts/check_no_non_null_assertions.sh` | أي `!!` | لا (صفر الآن) |
| 5 | التنسيق | Spotless + ktlint 1.8.0 + قواعد Compose | أي ملف غير منسَّق | `.editorconfig` (قواعد معطّلة مؤقتًا) |
| 6 | التحليل الساكن | detekt 1.23.8 (`detekt.yml`) | مخالفة غير موجودة في الـ baseline | `app/detekt-baseline.xml` و`keygen/detekt-baseline.xml` |
| 7 | Android lint | `abortOnError` و`warningsAsErrors` | مخالفة جديدة | `app/lint-baseline.xml` و`keygen/lint-baseline.xml` |
| 8 | اختبارات الوحدة | Gradle + Robolectric | أي اختبار فاشل | لا |
| 9 | التغطية | Kover `koverVerify` | تغطية الأسطر أقل من `minBound` في `build.gradle.kts` | الحد نفسه |
| 10 | ملخص التغطية | `scripts/kover_summary.py` | لا يفشل أبدًا (للعرض فقط) | لا |

## 2. القواعد المعمارية (`check_architecture.py`)

بديل عن Konsist (انظر القسم 6). كل قاعدة تقرأ ملفات Kotlin بعد حذف التعليقات ومحتوى النصوص، فلا تُخدع بكلمة مكتوبة داخل تعليق أو نص.

- **`package-matches-path`** (صارمة، بلا baseline): `package` يساوي مسار المجلد، لكل ملفات `:app` و`:keygen` في كل مجموعات المصدر (main وtest وdebug وandroidTest).
- **`ui-no-data-access`**: ممنوع في `app/.../ui/` استيراد `com.moamen.pos.data.dao.*` أو `AppDatabase`، أو استخدام اسمهما الكامل. المخالفات الحالية 20 في 15 ملفًا (شاشات التقارير وطبقة `ui/viewmodel`) وتُزال في البند 3.3 من الخطة.
- **`no-arabic-literals`**: ممنوع نص عربي داخل علامات اقتباس في كود الإنتاج (`main` و`debug`). يُحسب النص النصي فقط، ولا تُحسب التعليقات ولا الحروف المفردة مثل `'ء'` (جداول تشكيل الطباعة). المخالفات الحالية 4056 وتُنقل إلى `strings.xml` في البند 6.1.
- **`no-blocking-calls`**: ممنوع `GlobalScope` و`runBlocking` في كود الإنتاج. الاختبارات مستثناة. لا مخالفات حاليًا (أُزيلت في البند 4.5).
- **`no-direct-log`**: ممنوع `android.util.Log` و`println` و`printStackTrace` في كود الإنتاج؛ كل تسجيل يمرّ من `util/AppLog` (البند 5.1). الاختبارات مستثناة، وملف `AppLog.kt` وحده يستعمل `Log`. لا مخالفات حاليًا.
- **تنبيه تنسيق (ktlint):** أي سلسلة استدعاءات فيها 4 نقاط فأكثر يفرض `spotlessCheck` تقسيمها على أسطر، فلا تكتب `com.moamen.pos.util.AppLog.w(...)` بالاسم الكامل (يضيف سطرًا ويكسر حد الملفات الطويلة). استعمل `import` عاديًا، وإن كان الملف في baseline الطول فعوّض السطر المضاف بتبسيط سطر قريب.

ملاحظة: مدخل `ForbiddenMethodCall` في `detekt.yml` يحتاج type resolution وهذا لا يتوفر في مهمة `detekt` العادية، لذلك هذه القاعدة هي التي تُنفِّذ المنع فعليًا.

## 3. آلية الـ ratchet (الـ baseline لا يكبر أبدًا)

الـ baseline يسجّل المخالفات الموجودة اليوم لكل ملف. القاعدة: **يجوز أن ينقص العدد ولا يجوز أن يزيد، والملف غير المسجَّل يجب أن يكون بصفر مخالفات.**

```bash
# تشغيل الفحص كما يفعل الـ CI
python3 scripts/check_architecture.py
python3 scripts/check_file_length.py
bash scripts/check_no_non_null_assertions.sh
python3 -m unittest discover -s scripts/tests

# بعد أن تُصلح مخالفات قديمة: ثبّت التحسّن (يرفض الأمر لو وُجدت مخالفة جديدة)
python3 scripts/check_architecture.py --update-baseline
python3 scripts/check_file_length.py --update-baseline
```

- يطبع الفحص تحذيرًا (`::warning`) عند أي ملف تحسّن عدّه كي تُحدَّث الـ baseline، لكنه لا يفشل بسبب ذلك.
- الخيار `--allow-increase` يقبل دَينًا جديدًا ولا يُستخدم إلا بقرار صريح من المالك ومع شرح في الـ PR.
- أنشئت ملفات الـ baseline لأول مرة من الحالة الراهنة للمستودع (4056 نصًا، 20 استيرادًا، 1 `runBlocking`، 47 ملفًا فوق 500 سطر بينها ملفات اختبار).
- حد الدالة 60 سطرًا يفرضه detekt (`LongMethod`) مع `detekt-baseline.xml`، وهو ratchet من نوع آخر: أي دالة جديدة طويلة تفشل البناء.

## 4. التغطية (Kover)

- `build.gradle.kts` (الجذر) يجمع `:app` و`:keygen` ويفرض `minBound` على تغطية الأسطر عبر `koverVerify`.
- بعد كل تشغيل يُكتب جدول التغطية في ملخص الـ job، ويُنشر تعليقًا واحدًا محدَّثًا على الـ PR (للفروع من نفس المستودع فقط). إذا زادت التغطية عن الحد بنقطتين أو أكثر يقترح الجدول رفع `minBound`، وهذا هو الـ ratchet: ارفع الرقم يدويًا في PR مستقل ولا تخفضه أبدًا.

## 5. التبعيات

- Dependabot أسبوعيًا (الاثنين) لـ Gradle وGitHub Actions، وكل تبعية في PR مستقل، ورسائل الـ commit بنمط `chore(deps)` و`ci(deps)`.
- Compose BOM الحالي `2026.09.00` مع Kotlin `2.4.21` (رُفع سابقًا).

## 6. قرارات وتحفظات

- **سكربتات Python بدل Konsist:** Konsist اختبارات Kotlin تحتاج بناءً كاملًا وتتأثر بإصدار المترجم، أما السكربتات فتعمل في ثوانٍ بلا Gradle، ولها اختبارات خاصة بها، وتُحاسب بنفس الـ baseline. إن رغبتم لاحقًا بـ Konsist فالقواعد الأربع أعلاه هي مواصفاتها.
- **`allWarningsAsErrors` لمترجم Kotlin غير مفعّل:** لا توجد في `build.gradle.kts` الحالي، وتفعيلها دون تشغيل المترجم قد يكسر البناء إن وُجد أي تحذير. للتفعيل: شغّل `./gradlew :app:compileDebugKotlin :keygen:compileDebugKotlin` وأصلح التحذيرات، ثم أضف في `build.gradle.kts` لكل وحدة (خارج كتلة `android {}`) `kotlin { compilerOptions { allWarningsAsErrors.set(true) } }` وتحقق من نجاح البناء قبل الدمج. الـ lint يفرض `warningsAsErrors = true` فعلًا.
- **قواعد Compose المعطّلة مؤقتًا** في `.editorconfig` (`ktlint_compose_*`) تُعاد واحدة واحدة، الأقل مخالفات أولًا، كل قاعدة في PR مستقل: عطّل سطرها، شغّل `./gradlew spotlessApply`، راجع الفرق، ثم ادمج.

## 7. التنسيق الشامل (مرة واحدة)

إذا ظهرت مخالفات في `spotlessCheck`: شغّل `./gradlew spotlessApply` في PR يحتوي هذا التنسيق فقط، وأضف hash الـ commit الناتج إلى `.git-blame-ignore-revs`، واضبط محليًا `git config blame.ignoreRevsFile .git-blame-ignore-revs`.
