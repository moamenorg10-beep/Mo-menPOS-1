# Mo'men POS

تطبيق نقطة بيع (POS) لأندرويد بواجهة عربية (Jetpack Compose وRoom). الوحدات: `:app` (التطبيق)، `:keygen` (أداة إصدار التراخيص)، و`:baselineprofile` (ملف الأداء والقياسات).

> المستودع خاص: المفاتيح الحالية (الترخيص وخادم التجربة) مكتوبة فيه، فلا يُشارك منه ملف zip مع أحد.

## البناء والفحص

```bash
./gradlew :app:assembleDebug            # نسخة debug
./gradlew :app:testDebugUnitTest        # اختبارات الوحدة (Robolectric)
./gradlew spotlessCheck detekt lint     # التنسيق والتحليل الساكن
./gradlew koverVerify                   # حد التغطية الأدنى
./gradlew :app:generateBaselineProfile                  # إنشاء Baseline Profile على جهاز متصل
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest # قياس الإقلاع وتمرير شبكة المنتجات
```

تُشتق نسخة التطبيق من وسم SemVer في CI (`v1.2.3`) ورقم تشغيل GitHub Actions، وتحمل نسخة debug معرّف حزمة مستقلًا (`.debug`). بناء Release يتطلب أسرار توقيع خارج المستودع؛ الوسم يطلق فحص تشغيل Release على محاكي قبل النشر. راجع [قائمة فحص الإصدار](docs/RELEASE_SMOKE_TEST.md) لاختبارات جهاز POS الفعلية.

فحوص الجودة السريعة (بلا Gradle، وهي نفسها التي يشغّلها الـ CI أولًا):

```bash
python3 -m unittest discover -s scripts/tests
python3 scripts/check_architecture.py
python3 scripts/check_file_length.py
python3 scripts/check_schema_freeze.py
bash scripts/check_no_non_null_assertions.sh
```

## أين أجد ماذا

| الملف | المحتوى |
| --- | --- |
| `docs/ROADMAP.md` | خطة الارتقاء بالمشروع وحالة كل مرحلة |
| `docs/QUALITY.md` | بوابات الجودة الآلية والـ baseline |
| `docs/DATABASE.md` | المخطط وسياسة التجميد والترحيل |
| `CHANGELOG.md` | سجل التغييرات |

## ملاحظات سريعة

- قاعدة البيانات حاليًا الإصدار 1 وغير مجمَّدة بعد؛ بعد التجميد أي تغيير في المخطط يتطلب رفع الإصدار مع `Migration` (انظر `docs/DATABASE.md`).
- لا يوجد `fallbackToDestructiveMigration` عمدًا.
- النسخ الاحتياطي JSON، والاستعادة تحفظ نسخة من البيانات الحالية أولًا وتفحص السلامة بعدها.
