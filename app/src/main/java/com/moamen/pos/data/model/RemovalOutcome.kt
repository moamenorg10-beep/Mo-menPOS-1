package com.moamen.pos.data.model

/**
 * نتيجة "حذف" كيان له تاريخ مالي (عميل، مورد، منتج) منذ المرحلة 5-ج:
 * - [DELETED]: لا أثر له فحُذف فعلياً.
 * - [DEACTIVATED]: له سجل (طلبات/فواتير) فأُوقف بدل الحذف: يُخفى من القوائم ويبقى في تاريخه، ويمكن إعادة تفعيله.
 * - [REFUSED]: رُفض (مثلاً رصيد غير مسدد): سدّد أولاً.
 * - [NOT_FOUND]: المعرّف غير موجود.
 */
enum class RemovalOutcome { DELETED, DEACTIVATED, REFUSED, NOT_FOUND }
