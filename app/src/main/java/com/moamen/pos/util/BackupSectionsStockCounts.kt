package com.moamen.pos.util

import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.util.BackupHelper.FullBackupData
import org.json.JSONArray
import org.json.JSONObject

/** مستندات الجرد وبنودها (خطة Aronium 5أ). القسمان اختياريان في النسخ القديمة فيُقرآن فارغين. */
internal fun appendStockCountBackupSections(
    root: JSONObject,
    data: FullBackupData,
) {
    val countsArr = JSONArray()
    for (c in data.stockCounts) {
        val obj = JSONObject()
        obj.put("id", c.id)
        obj.put("countNumber", c.countNumber)
        obj.put("deviceId", c.deviceId)
        obj.put("seq", c.seq)
        obj.put("countDate", c.countDate)
        obj.put("status", c.status)
        obj.put("userId", c.userId ?: JSONObject.NULL)
        obj.put("userName", c.userName)
        obj.put("note", c.note)
        obj.put("branchId", c.branchId ?: JSONObject.NULL)
        obj.put("createdAt", c.createdAt)
        obj.put("approvedAt", c.approvedAt ?: JSONObject.NULL)
        obj.put("approvedBy", c.approvedBy ?: JSONObject.NULL)
        obj.put("uuid", c.uuid)
        countsArr.put(obj)
    }
    root.put("stockCounts", countsArr)

    val linesArr = JSONArray()
    for (l in data.stockCountLines) {
        val obj = JSONObject()
        obj.put("id", l.id)
        obj.put("countId", l.countId)
        obj.put("itemId", l.itemId)
        obj.put("itemName", l.itemName)
        obj.put("unit", l.unit)
        obj.put("expectedQty", l.expectedQty)
        obj.put("actualQty", l.actualQty ?: JSONObject.NULL)
        obj.put("unitCostMilli", l.unitCostMilli)
        obj.put("uuid", l.uuid)
        linesArr.put(obj)
    }
    root.put("stockCountLines", linesArr)
}

internal fun readStockCounts(root: JSONObject): MutableList<StockCount> {
    val counts = mutableListOf<StockCount>()
    val arr = root.optJSONArray("stockCounts") ?: return counts
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        counts.add(
            StockCount(
                id = obj.optLong("id", 0L),
                countNumber = obj.optString("countNumber", ""),
                deviceId = obj.optString("deviceId", ""),
                seq = obj.optLong("seq", 0L),
                countDate = obj.optLong("countDate", 0L),
                status = obj.optString("status", StockCountStatus.DRAFT),
                userId = optLongOrNull(obj, "userId"),
                userName = obj.optString("userName", ""),
                note = obj.optString("note", ""),
                branchId = optStringOrNull(obj, "branchId"),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                approvedAt = optLongOrNull(obj, "approvedAt"),
                approvedBy = optLongOrNull(obj, "approvedBy"),
                uuid = optUuid(obj),
            ),
        )
    }
    return counts
}

internal fun readStockCountLines(root: JSONObject): MutableList<StockCountLine> {
    val lines = mutableListOf<StockCountLine>()
    val arr = root.optJSONArray("stockCountLines") ?: return lines
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        lines.add(
            StockCountLine(
                id = obj.optLong("id", 0L),
                countId = obj.optLong("countId", 0L),
                itemId = obj.optLong("itemId", 0L),
                itemName = obj.optString("itemName", ""),
                unit = obj.optString("unit", ""),
                expectedQty = optQty(obj, "expectedQty"),
                actualQty = if (obj.isNull("actualQty")) null else optQty(obj, "actualQty"),
                unitCostMilli = optUnitCost(obj, "unitCostMilli"),
                uuid = optUuid(obj),
            ),
        )
    }
    return lines
}
