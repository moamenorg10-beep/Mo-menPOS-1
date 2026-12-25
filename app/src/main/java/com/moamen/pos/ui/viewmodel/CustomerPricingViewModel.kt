package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.pricing.PricingRules
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.data.repository.PricingRepository
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_MILLIS = 5_000L
private const val MAX_PERCENT = 100.0

/** قوائم الأسعار وإسنادها للعملاء وخصومات العملاء. للمدير فقط. */
class CustomerPricingViewModel(
    private val pricing: PricingRepository,
    private val repository: PosRepository,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
) : ViewModel() {
    private val permissions = PermissionGate { sessionState.currentUser.value }
    private val sharing = SharingStarted.WhileSubscribed(STOP_MILLIS)

    val rules = pricing.rules.stateIn(viewModelScope, sharing, PricingRules())
    val customers = repository.allCustomers.stateIn(viewModelScope, sharing, emptyList<Customer>())
    val products = repository.allProducts.stateIn(viewModelScope, sharing, emptyList<Product>())

    val categories = repository.allCategories.stateIn(viewModelScope, sharing, emptyList<Category>())

    fun setAllowPromotions(
        listId: Long,
        allow: Boolean,
    ) = ifAllowed { pricing.setListAllowPromotions(listId, allow) }

    /** ينسخ سعر الجملة لكل منتج له سعر جملة إلى القائمة، فيمر بيع الجملة بمسار قوائم الأسعار نفسه. */
    fun fillFromWholesale(listId: Long) =
        ifAllowed {
            if (!wholesaleEnabled) return@ifAllowed
            products.value.filter { it.wholesalePrice > 0L }.forEach { pricing.setListPrice(listId, it.id, it.wholesalePrice) }
        }

    val wholesaleEnabled: Boolean get() = settingsState.appSettings.value.enableWholesale

    fun allowed(): Boolean {
        val enabled = settingsState.features.isOn(FeatureId.PRICING_RULES)
        return enabled && permissions.has(Permission.SETTINGS) && permissions.isAdmin()
    }

    private fun ifAllowed(block: suspend () -> Unit) {
        if (allowed()) viewModelScope.launch { block() }
    }

    fun createList(name: String) {
        if (name.isNotBlank()) ifAllowed { pricing.createPriceList(name.trim()) }
    }

    fun deleteList(id: Long) = ifAllowed { pricing.deletePriceList(id) }

    /** سعر فارغ يحذف المنتج من القائمة. */
    fun setPrice(
        listId: Long,
        productId: Long,
        text: String,
    ) {
        val price = text.toInputDouble()?.takeIf { it.isFinite() && it >= 0.0 }
        if (price == null && text.isNotBlank()) return
        ifAllowed { pricing.setListPrice(listId, productId, price?.let { Money.fromPounds(it) }) }
    }

    fun assignList(
        customer: Customer,
        listId: Long?,
    ) = ifAllowed {
        repository.updateCustomer(
            customer.copy(priceListId = listId, updatedAt = System.currentTimeMillis()),
            sessionState.currentUser.value?.id,
        )
    }

    /** خصم على منتج أو تصنيف، أو على كل الأصناف إن كان الاثنان فارغين. */
    fun addDiscount(
        customerId: Long,
        productId: Long?,
        percentText: String,
        categoryId: Long? = null,
    ) {
        if (productId != null && categoryId != null) return
        val percent = percentText.toInputDouble()?.takeIf { it > 0.0 && it <= MAX_PERCENT } ?: return
        ifAllowed {
            pricing.addCustomerDiscount(
                CustomerDiscountEntity(
                    customerId = customerId,
                    productId = productId,
                    categoryId = categoryId,
                    percentBasisPoints = TaxRateSpec.percentToBasisPoints(percent),
                ),
            )
        }
    }

    fun deleteDiscount(id: Long) = ifAllowed { pricing.deleteCustomerDiscount(id) }
}
