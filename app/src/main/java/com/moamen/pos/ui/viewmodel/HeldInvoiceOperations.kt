package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Owns the add-on lookup and hydrated held-invoice stream used by POS cart operations. */
internal class HeldInvoiceOperations(
    scope: CoroutineScope,
    repository: PosRepository,
) {
    private val addons = MutableStateFlow<List<ProductAddon>>(emptyList())
    val allProductAddons: StateFlow<List<ProductAddon>> = addons.asStateFlow()

    private val details = MutableStateFlow<List<HeldInvoiceWithDetails>>(emptyList())
    val heldInvoicesWithDetails: StateFlow<List<HeldInvoiceWithDetails>> = details.asStateFlow()

    init {
        scope.launch {
            repository.allProductAddons.collect { addons.value = it }
        }
        scope.launch {
            combine(repository.allHeldInvoices, repository.allProducts, allProductAddons) { held, products, productAddons ->
                buildHeldInvoicesWithDetails(repository, held, products, productAddons)
            }.collect { details.value = it }
        }
    }
}
