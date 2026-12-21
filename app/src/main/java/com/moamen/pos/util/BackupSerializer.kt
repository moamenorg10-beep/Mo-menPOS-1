package com.moamen.pos.util

import com.moamen.pos.util.BackupHelper.FullBackupData
import org.json.JSONObject

object BackupSerializer {
    fun createFullBackupJson(data: FullBackupData): String {
        val root = JSONObject()
        root.put("version", data.version)
        root.put("appName", data.appName)
        root.put("timestamp", data.timestamp)
        root.put("createdAt", data.createdAtFormatted)

        appendCoreSalesBackupSections(root, data)
        appendPartiesPurchasesBackupSections(root, data)
        appendCatalogPeopleBackupSections(root, data)
        appendStockAuditBackupSections(root, data)
        appendStockCountBackupSections(root, data)
        appendGapPlanTablesSections(root, data.gapPlan)
        appendProductBarcodeBackupSection(root, data)

        return root.toString(2)
    }
}
