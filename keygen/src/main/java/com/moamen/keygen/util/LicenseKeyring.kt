package com.moamen.keygen.util

/**
 * زوج مفاتيح التوقيع الثابت لهذا المشروع.
 *
 * - المفتاح العام [PUBLIC_KEY_B64] هو نفسه المكتوب في app/.../LicenseManager.kt (أول عنصر في PUBLIC_KEYS_B64)،
 *   ويحرسه اختبار LicenseKeyringTest: لو اختلف أحدهما عن الآخر يفشل البناء.
 * - المفتاح الخاص [PRIVATE_KEY_PKCS8_B64] موجود **داخل تطبيق المولّد فقط** (وحدة :keygen)،
 *   ولا يوجد في تطبيق الكاشير (:app) الذي يصل للعملاء.
 *   عند أول تشغيل للمولّد يُشفَّر بكلمة المرور التي تكتبها ويُحفظ على جهازك (انظر LicenseAdmin).
 *
 * تنبيه أمني: أي شخص يملك ملف المولّد (APK أو هذا المصدر) يستطيع إصدار مفاتيح تفعيل.
 * فلا تنشر مستودع الكود علناً ولا ترسل APK المولّد لأحد.
 */
internal object LicenseKeyring {
    const val PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEa+r96Qo5+tdl95T0haU+8AlHOeJDTBdKyN+jnerj+zAd53RXuC0zeQnvYun3fWonKBncfQEfpE7G+CLmdB2dUQ=="

    const val PRIVATE_KEY_PKCS8_B64 =
        "MIGHAgEAMBMGByqGSM49AgEGCCqGSM49AwEHBG0wawIBAQQgUUxHmdbT+GYOWGf2/Os+I7EZAV64aB1BtttFEOvGKjOhRANCAARr6v3pCjn612X3lPSFpT7wCUc54kNMF0rI36Od6uP7MB3ndFe4LTN5Ce9i6fd9aicoGdx9AR+kTsb4IuZ0HZ1R"
}
