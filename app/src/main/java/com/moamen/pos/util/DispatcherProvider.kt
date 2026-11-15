package com.moamen.pos.util

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * مصدر الـ dispatchers في التطبيق (خطة 4.5): بدل كتابة `Dispatchers.IO` مباشرة في كل مكان، يمرّ كل استعمال
 * من [AppDispatchers] فيمكن للاختبارات استبدال المزوّد بـ dispatcher اختباري دون تغيير الكود الإنتاجي.
 */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

/** المزوّد الفعلي: dispatchers المكتبة نفسها. */
object StandardDispatcherProvider : DispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val main: CoroutineDispatcher = Dispatchers.Main
}

/** نقطة الوصول الوحيدة؛ لا يُبدَّل [provider] إلا في الاختبارات (ويُعاد إلى [StandardDispatcherProvider] بعدها). */
object AppDispatchers {
    @Volatile
    var provider: DispatcherProvider = StandardDispatcherProvider

    val io: CoroutineDispatcher
        get() = provider.io

    val default: CoroutineDispatcher
        get() = provider.default

    val main: CoroutineDispatcher
        get() = provider.main
}
