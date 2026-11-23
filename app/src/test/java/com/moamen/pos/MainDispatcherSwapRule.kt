package com.moamen.pos

import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.DispatcherProvider
import com.moamen.pos.util.StandardDispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * يمنع تعليق اختبارات Robolectric اللي بتستعمل `runBlocking` وبتمرّ على كود فيه `withContext(AppDispatchers.main)`.
 *
 * السبب: في Robolectric خيط الاختبار هو نفسه الخيط الرئيسي (الـ main looper). `runBlocking` بيحجز الخيط ده لحد ما
 * الكوروتين يخلص، و`withContext(Dispatchers.Main)` بيبعت الشغل لنفس الخيط المحجوز، فكل طرف مستني التاني للأبد
 * (deadlock)، والاختبار ما بيفشلش ولا بينجح، بيفضل واقف لحد مهلة الـ Gradle ويضيّع نتيجة التشغيل كلها.
 *
 * الحل: الـ main المقصود هنا بيتنفذ في نفس الخيط اللي نادى عليه ([Dispatchers.Unconfined])، فمفيش خيط تاني يتستنّى.
 * الـ io والـ default بيفضلوا الحقيقيين. بعد كل اختبار بيرجع المزوّد الأصلي.
 */
class MainDispatcherSwapRule : TestWatcher() {
    private var previous: DispatcherProvider = StandardDispatcherProvider

    override fun starting(description: Description) {
        previous = AppDispatchers.provider
        AppDispatchers.provider =
            object : DispatcherProvider {
                override val io: CoroutineDispatcher = previous.io
                override val default: CoroutineDispatcher = previous.default
                override val main: CoroutineDispatcher = Dispatchers.Unconfined
            }
    }

    override fun finished(description: Description) {
        AppDispatchers.provider = previous
    }
}
