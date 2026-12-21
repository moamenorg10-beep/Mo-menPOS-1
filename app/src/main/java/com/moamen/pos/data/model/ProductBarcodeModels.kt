package com.moamen.pos.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * باركود **إضافي** لمنتج (بند اختياري في المرحلة 5): عبوات ومورّدون مختلفون لنفس الصنف. الباركود الأساسي يبقى في
 * `products.barcode`؛ هذا الجدول للباركودات الأخرى فقط، فيجد المسح بأي منها المنتج نفسه.
 *
 * التفرد **عبر** الجداول الخمسة (منتج، متغير، وحدة، مادة، وهذا الجدول) يُفحص في مكان واحد: `BarcodeDao.isBarcodeTaken`.
 * الفهرس الفريد هنا شبكة أمان على الجدول وحده. الحذف حذف فعلي (تتبّعه المزامنة بمشغّل الحذف كبقية الجداول).
 */
@Entity(
    tableName = "product_barcodes",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("productId"),
        Index(value = ["barcode"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class ProductBarcode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    /** مطبَّع عبر `Barcodes.normalize` (بلا مسافات، غير فارغ). */
    val barcode: String,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
