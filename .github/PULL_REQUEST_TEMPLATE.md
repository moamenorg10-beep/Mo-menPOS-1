## الملخص


## نطاق التغيير


## التحقق

- [ ] `./gradlew :app:testDebugUnitTest :keygen:testDebugUnitTest`
- [ ] `./gradlew :app:assembleDebug :keygen:assembleDebug`
- [ ] `./gradlew lint`
- [ ] `./gradlew spotlessCheck :app:detekt :keygen:detekt`
- [ ] `python3 scripts/check_architecture.py && python3 scripts/check_file_length.py`

## قائمة المراجعة

- [ ] التغيير ضمن نطاق هذا الطلب ولا يخلط إعادة الهيكلة بتغيير السلوك.
- [ ] أُضيفت اختبارات أو حُدّثت عند الحاجة.
- [ ] أُرفقت Migration واختبارها إذا تغيّر مخطط قاعدة البيانات.
- [ ] لا تتضمن التغييرات مفاتيح أو بيانات اعتماد.
- [ ] لم أرفع أي baseline (`config/quality/*.json`, `detekt-baseline.xml`, `lint-baseline.xml`)؛ الـ baseline يتقلّص فقط. إن حسّنتُ الوضع شغّلتُ `--update-baseline` وضمّنتُ الملف.
- [ ] لا نصوص عربية جديدة داخل Kotlin، ولا استيراد Dao/`AppDatabase` جديد داخل `ui`.
