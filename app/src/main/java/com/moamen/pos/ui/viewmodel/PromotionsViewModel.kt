package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.data.repository.PricingRepository
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.pricing.engine.PromotionSchedule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_MILLIS = 5_000L

data class PromotionForm(
    val name: String,
    val productId: Long?,
    val categoryId: Long?,
    val isPercent: Boolean,
    val value: String,
    val buyUnits: String,
    val getUnits: String,
    val daysMask: Int = PromotionSchedule.ALL_DAYS,
    /** بصيغة HH:mm، وكلاهما فارغ = طوال اليوم. */
    val fromTime: String = "",
    val toTime: String = "",
    /** آخر يوم للعرض بصيغة yyyy-MM-dd، وفارغ = بلا نهاية. */
    val lastDay: String = "",
    /** أول يوم للعرض بصيغة yyyy-MM-dd، وفارغ = يبدأ فوراً. */
    val firstDay: String = "",
    /** true: يُخفَّض الكل عند بلوغ الكمية [buyUnits]؛ false: «اشترِ وخذ». */
    val allUnits: Boolean = false,
)

class PromotionsViewModel(
    private val pricing: PricingRepository,
    repository: PosRepository,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
) : ViewModel() {
    private val permissions = PermissionGate { sessionState.currentUser.value }
    private val sharing = SharingStarted.WhileSubscribed(STOP_MILLIS)

    val promotions =
        pricing.rules
            .map { rules -> rules.promotions.filter { it.deletedAt == null } }
            .stateIn(viewModelScope, sharing, emptyList<PromotionEntity>())
    val products = repository.allProducts.stateIn(viewModelScope, sharing, emptyList<Product>())
    val items =
        pricing.rules
            .map { it.promotionItems }
            .stateIn(viewModelScope, sharing, emptyList<PromotionItemEntity>())
    val categories = repository.allCategories.stateIn(viewModelScope, sharing, emptyList<Category>())

    fun allowed(): Boolean {
        val enabled = settingsState.features.isOn(FeatureId.PRICING_RULES)
        return enabled && permissions.has(Permission.SETTINGS) && permissions.isAdmin()
    }

    /** false إن لم يكن مأذوناً أو كانت البيانات غير صالحة. [editingId] = تعديل عرض قائم. */
    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    fun save(
        form: PromotionForm,
        editingId: Long? = null,
    ): Boolean {
        val item = toItem(form)
        if (!allowed() || item == null || form.name.isBlank()) return false
        val header = toHeader(form) ?: return false
        val existing = editingId?.let { id -> promotions.value.firstOrNull { it.id == id } ?: return false }
        viewModelScope.launch {
            if (existing == null) {
                pricing.createPromotion(header, item)
            } else {
                val updated =
                    header.copy(
                        id = existing.id,
                        uuid = existing.uuid,
                        isActive = existing.isActive,
                        updatedAt = System.currentTimeMillis(),
                    )
                pricing.updatePromotion(updated, item)
            }
        }
        return true
    }

    /** نموذج مملوء من عرض محفوظ، أو null إن لم يوجد. */
    fun formOf(id: Long): PromotionForm? {
        val header = promotions.value.firstOrNull { it.id == id }
        val item = items.value.firstOrNull { it.promotionId == id && it.deletedAt == null }
        return if (header == null || item == null) null else promotionForm(header, item)
    }

    fun setActive(
        id: Long,
        active: Boolean,
    ) {
        if (allowed()) viewModelScope.launch { pricing.setPromotionActive(id, active) }
    }

    fun delete(id: Long) {
        if (allowed()) viewModelScope.launch { pricing.deletePromotion(id) }
    }
}
