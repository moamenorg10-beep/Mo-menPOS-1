package com.moamen.pos

import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.LicensePlan
import com.moamen.pos.util.AppSettings

/** بوابة وحدات للاختبارات: الخطة المتقدمة (لا تغيّر السلوك) وبلا مزامنة، وتقرأ [settings] عند كل سؤال. */
internal fun testFeatures(settings: () -> AppSettings): FeatureGate = FeatureGate(settings, { LicensePlan.ADVANCED }, { false })
