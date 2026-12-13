package com.moamen.pos.navigation

import com.moamen.pos.domain.feature.FeatureRegistry
import kotlinx.serialization.descriptors.elementDescriptors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** مسارات الوحدات: كل مفتاح في السجل تنتجه شاشة فعلية، وكل شاشة تتبع وحدة مسجّلة لها مفتاح في السجل. */
class RouteFeatureRegistryTest {
    /** كل المسارات الفعلية، من وصف `kotlinx.serialization` للواجهة المختومة (بلا انعكاس Kotlin). */
    private fun allRoutes(): List<AppRoute> {
        val subclasses =
            AppRoute
                .serializer()
                .descriptor
                .getElementDescriptor(1)
                .elementDescriptors
        return subclasses.map { Class.forName(it.serialName).getField("INSTANCE").get(null) as AppRoute }
    }

    @Test
    fun theRouteListIsComplete() {
        // 21 مساراً فعلياً في AppRoute (عُدّت يدوياً)؛ الحد يحرس أن تعداد المسارات بالوصف المسلسل يعمل ولم يفرغ
        assertTrue("found only ${allRoutes().size} routes", allRoutes().size >= 21)
        assertTrue(RecipeBomRoute in allRoutes() && KitchenDisplayRoute in allRoutes())
    }

    @Test
    fun everyRegistryRouteKeyIsProducedByARealScreen() {
        val produced = allRoutes().mapNotNull(::featureRouteKey).toSet()
        val declared =
            FeatureRegistry.default.all
                .flatMap { it.routes }
                .toSet()
        assertEquals(declared, produced)
    }

    @Test
    fun everyScreenWithAKeyBelongsToARegisteredModule() {
        allRoutes().forEach { route ->
            val key = featureRouteKey(route)
            if (key != null) assertTrue("$route key '$key' has no module", featureForRoute(route) != null)
        }
    }
}
