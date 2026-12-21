package com.moamen.pos.util

import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.util.BackupHelper.FullBackupData
import org.json.JSONArray
import org.json.JSONObject

/** الباركودات الإضافية للمنتجات (بند اختياري في المرحلة 5). القسم اختياري في النسخ القديمة فيُقرأ فارغاً. */
internal fun appendProductBarcodeBackupSection(
    root: JSONObject,
    data: FullBackupData,
) {
    val arr = JSONArray()
    for (b in data.productBarcodes) {
        val obj = JSONObject()
        obj.put("id", b.id)
        obj.put("productId", b.productId)
        obj.put("barcode", b.barcode)
        obj.put("uuid", b.uuid)
        obj.put("deletedAt", b.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", b.updatedAt)
        arr.put(obj)
    }
    root.put("productBarcodes", arr)
}

internal fun readProductBarcodes(root: JSONObject): MutableList<ProductBarcode> {
    val rows = mutableListOf<ProductBarcode>()
    val arr = root.optJSONArray("productBarcodes") ?: return rows
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        val barcode =
            com.moamen.pos.data.Barcodes
                .normalize(obj.optString("barcode", "")) ?: continue
        rows.add(
            ProductBarcode(
                id = obj.optLong("id", 0L),
                productId = obj.optLong("productId", 0L),
                barcode = barcode,
                uuid = optUuid(obj),
                deletedAt = optLongOrNull(obj, "deletedAt"),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            ),
        )
    }
    return rows
}
