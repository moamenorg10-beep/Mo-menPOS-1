package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppDateFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Date
import java.util.Locale

private const val STOP_TIMEOUT_MS = 5_000L
private const val EXPIRY_WINDOW_DAYS = 30L
private const val MILLIS_PER_DAY = 86_400_000L

/** Derives the near-expiry product stream independently from cart and checkout orchestration. */
internal class PosExpiryOperations(
    scope: CoroutineScope,
    repository: PosRepository,
) {
    private val expiringBatches =
        run {
            val thirtyDaysAhead =
                AppDateFormatter("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + EXPIRY_WINDOW_DAYS * MILLIS_PER_DAY))
            repository.getBatchesExpiringBefore(thirtyDaysAhead)
        }

    val nearExpiryProducts: StateFlow<List<ProductView>> =
        expiringBatches
            .combine(repository.allProductViews) { batches: List<StockBatch>, products: List<ProductView> ->
                val expiringIds = batches.map { it.itemId }.toSet()
                products.filter { product -> product.product.stockItemId?.let(expiringIds::contains) == true }
            }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
}
