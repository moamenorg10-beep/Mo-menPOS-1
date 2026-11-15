package com.moamen.pos

import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.DispatcherProvider
import com.moamen.pos.util.StandardDispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Test

/** خطة 4.5: `AppDispatchers` يعيد dispatchers المكتبة افتراضيًا ويمكن استبداله في الاختبارات ثم إعادته. */
class DispatcherProviderTest {
    @After
    fun restoreProvider() {
        AppDispatchers.provider = StandardDispatcherProvider
    }

    @Test
    fun defaultProvider_returnsTheLibraryDispatchers() {
        assertSame(Dispatchers.IO, AppDispatchers.io)
        assertSame(Dispatchers.Default, AppDispatchers.default)
        assertSame(Dispatchers.Main, AppDispatchers.main)
    }

    @Test
    fun replacedProvider_isUsedByEveryAccessor() {
        val test: CoroutineDispatcher = StandardTestDispatcher()
        AppDispatchers.provider =
            object : DispatcherProvider {
                override val io: CoroutineDispatcher = test
                override val default: CoroutineDispatcher = test
                override val main: CoroutineDispatcher = test
            }
        assertSame(test, AppDispatchers.io)
        assertSame(test, AppDispatchers.default)
        assertSame(test, AppDispatchers.main)
    }
}
