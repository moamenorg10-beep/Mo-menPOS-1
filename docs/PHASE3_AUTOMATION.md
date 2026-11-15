# تنفيذ المرحلة 3 آليًا (GitHub Actions)

`.github/workflows/phase3-refactor.yml` ينفّذ ما تبقّى من المرحلة 3 على GitHub بالمترجم الحقيقي، بدل التخمين بلا بناء.

## الإعداد (مرة واحدة)
1. اختر **أحد** السرّين في Settings > Secrets and variables > Actions > New repository secret:
   - `ANTHROPIC_API_KEY`: مفتاح API من console.anthropic.com (دفع حسب الاستهلاك، منفصل عن اشتراك تطبيق Claude).
   - `CLAUDE_CODE_OAUTH_TOKEN`: إن كان عندك اشتراك Claude Pro أو Max، شغّل على جهازك `npm install -g @anthropic-ai/claude-code` ثم `claude setup-token` وانسخ التوكن الناتج. الاستهلاك يُحسب من حد اشتراكك، ومع حجم هذه المرحلة قد تصل لحد الاستخدام فيتوقف التشغيل؛ ابدأ بـ `model=sonnet` وبخطوة أو خطوتين في كل تشغيل.
2. Settings > Actions > General > Workflow permissions: اختر **Read and write permissions** وفعّل **Allow GitHub Actions to create and approve pull requests**.
3. ادفع هذا الريبو إلى `main`.

## التشغيل
Actions > **Phase 3 Refactor (agent)** > Run workflow. المدخلات الافتراضية تنفّذ الخطوات 1 إلى 9 بالتتابع.
للتجربة ابدأ بـ `from_step=1` و`to_step=1` وراجع النتيجة قبل البقية.

## كيف يعمل
- الخطوات في `scripts/phase3/steps/` (01 Settings، 02 Returns/Orders، 03 Sync/Backup، 04 نقل عمليات الكتابة، 05 تفريغ `PosViewModel`، 06 طبقة domain، 07 تقسيم الملفات الكبيرة، 08 الأيقونات vector، 09 `UiState`). القواعد المشتركة في `scripts/phase3/rules.md`.
- لكل خطوة job مستقل (حد 6 ساعات). يشغّل `scripts/phase3/run_step.sh`: وكيل Claude Code يعدّل ويبني، ثم `scripts/phase3/verify.sh` (نفس بوابات `android.yml`: السكربتات، الترجمة، spotless، detekt، lint، الاختبارات، Kover، تطابق مخطط Room، بناء debug). إن فشل التحقق يُعاد تشغيل الوكيل بسجل الخطأ (حتى `max_attempts`).
- عند الأخضر: commit ثم push إلى الفرع `phase3/auto`. عند الفشل: يتوقف التسلسل، ويُدفع العمل الجزئي إلى `phase3/wip-<step>` وتُرفع السجلات كـ artifact، ثم أعد التشغيل بـ `from_step` = الخطوة الفاشلة.
- في النهاية يُفتح PR باسم `refactor: complete Phase 3 (architecture)` ويُشغَّل `Android Build CI` على الفرع (الدفع بـ `GITHUB_TOKEN` لا يشغّله وحده).

## التكلفة والأمان
- `budget_usd` سقف المحاولة الواحدة، وأقصى إنفاق نظري = الخطوات × `max_attempts` × `budget_usd`. ابدأ بسقف أقل (مثل 10) للتجربة.
- ثبّت `claude_code_version` على رقم محدد بدل `latest` بعد أول تشغيل ناجح.
- الوكيل مقيّد بأدوات محددة (قراءة وتعديل ملفات و`gradlew` وسكربتات `scripts/` وأوامر git للقراءة/النقل)، ولا يعدّل `.github/` حسب القواعد. راجع الـ PR قبل الدمج: الأخضر يعني أن الاختبارات وبوابات الجودة نجحت، لا أن السلوك صحيح بالضرورة (السلوك الحرج: بيع، طباعة، نسخ/استعادة، تفعيل، مزامنة على جهاز POS فعلي).
