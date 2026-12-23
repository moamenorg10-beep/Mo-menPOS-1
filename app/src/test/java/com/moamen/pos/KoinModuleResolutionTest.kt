package com.moamen.pos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * يبني فعلياً كل تعريف مسجل في Koin (عبر PosApplication كما في التشغيل الحقيقي)،
 * فأي اعتماد ناقص يفشل الاختبار بدل أن يظهر كانهيار عند فتح الشاشة.
 */
@OptIn(ExperimentalCoroutinesApi::class, KoinInternalApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KoinModuleResolutionTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun everyRegisteredDefinitionResolves() {
        val koin = GlobalContext.get()
        val definitions =
            koin.instanceRegistry.instances.values
                .map { it.beanDefinition }
                .distinct()
        assertTrue("No Koin definitions found", definitions.isNotEmpty())

        val failures =
            definitions.mapNotNull { definition ->
                runCatching { koin.get<Any>(definition.primaryType, definition.qualifier) }
                    .exceptionOrNull()
                    ?.let { error ->
                        val cause = generateSequence(error) { it.cause }.last()
                        "${definition.primaryType.qualifiedName}: ${cause.message}"
                    }
            }

        assertTrue(failures.joinToString(separator = "\n"), failures.isEmpty())
    }
}
