package com.moamen.pos.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.viewmodel.CustomerPricingViewModel
import org.koin.androidx.compose.koinViewModel

private const val MAX_OPTIONS = 5

private const val BASIS_POINTS_PER_PERCENT = 100.0

@Composable
fun CustomerPricingDialog(onDismiss: () -> Unit) {
    val viewModel: CustomerPricingViewModel = koinViewModel()
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pricing_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (viewModel.allowed()) {
                    PriceListsSection(viewModel)
                    HorizontalDivider()
                    CustomerSection(viewModel)
                } else {
                    Text(stringResource(R.string.promotions_not_allowed))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.promotions_close)) } },
    )
}

@Composable
private fun PriceListsSection(viewModel: CustomerPricingViewModel) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    var newName by rememberSaveable { mutableStateOf("") }
    var listId by rememberSaveable { mutableStateOf<Long?>(null) }
    var productId by rememberSaveable { mutableStateOf<Long?>(null) }
    var price by rememberSaveable { mutableStateOf("") }
    val lists = rules.priceLists.filter { it.deletedAt == null }

    Field(newName, R.string.pricing_list_name) { newName = it }
    TextButton(
        onClick = {
            viewModel.createList(newName)
            newName = ""
        },
    ) { Text(stringResource(R.string.pricing_add_list)) }
    lists.forEach { list ->
        FilterChip(selected = list.id == listId, onClick = { listId = list.id }, label = { Text(list.name) })
    }
    val selected = lists.firstOrNull { it.id == listId } ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.pricing_allow_promotions), Modifier.weight(1f))
        Switch(selected.allowPromotions, onCheckedChange = { viewModel.setAllowPromotions(selected.id, it) })
    }
    if (viewModel.wholesaleEnabled) {
        TextButton(onClick = { viewModel.fillFromWholesale(selected.id) }) {
            Text(stringResource(R.string.pricing_fill_wholesale))
        }
    }
    Picker(products.map { it.id to it.name }, productId) { productId = it }
    Field(price, R.string.pricing_price) { price = it }
    Row {
        TextButton(onClick = { productId?.let { viewModel.setPrice(selected.id, it, price) } }) {
            Text(stringResource(R.string.pricing_save_price))
        }
        TextButton(onClick = { viewModel.deleteList(selected.id) }) {
            Text(stringResource(R.string.pricing_delete_list))
        }
    }
}

@Composable
private fun CustomerSection(viewModel: CustomerPricingViewModel) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    var customerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var productId by rememberSaveable { mutableStateOf<Long?>(null) }
    var percent by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    Text(stringResource(R.string.pricing_customer))
    Picker(customers.map { it.id to it.name }, customerId) { customerId = it }
    val customer = customers.firstOrNull { it.id == customerId } ?: return
    FilterChip(
        selected = customer.priceListId == null,
        onClick = { viewModel.assignList(customer, null) },
        label = { Text(stringResource(R.string.pricing_no_list)) },
    )
    rules.priceLists.filter { it.deletedAt == null }.forEach { list ->
        FilterChip(
            selected = customer.priceListId == list.id,
            onClick = { viewModel.assignList(customer, list.id) },
            label = { Text(list.name) },
        )
    }
    rules.discounts.filter { it.deletedAt == null && it.customerId == customer.id }.forEach { discount ->
        val name =
            products.firstOrNull { it.id == discount.productId }?.name
                ?: categories.firstOrNull { it.id == discount.categoryId }?.name
                ?: stringResource(R.string.pricing_all_items)
        TextButton(onClick = { viewModel.deleteDiscount(discount.id) }) {
            Text(stringResource(R.string.pricing_delete_discount, name, discount.percentBasisPoints / BASIS_POINTS_PER_PERCENT))
        }
    }
    Text(stringResource(R.string.promotions_product))
    Picker(products.map { it.id to it.name }, productId) {
        productId = if (productId == it) null else it
        categoryId = null
    }
    Text(stringResource(R.string.promotions_category))
    Picker(categories.map { it.id to it.name }, categoryId) {
        categoryId = if (categoryId == it) null else it
        productId = null
    }
    Field(percent, R.string.promotions_percent) { percent = it }
    TextButton(
        onClick = {
            viewModel.addDiscount(customer.id, productId, percent, categoryId)
            percent = ""
        },
    ) { Text(stringResource(R.string.pricing_add_discount)) }
}

/** بحث مع أول النتائج؛ المختار يبقى ظاهراً. */
@Composable
private fun Picker(
    options: List<Pair<Long, String>>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    Field(search, R.string.promotions_search) { search = it }
    val selected = options.filter { it.first == selectedId }
    val matches = options.filter { it.first != selectedId && it.second.contains(search.trim(), ignoreCase = true) }
    (selected + matches.take(MAX_OPTIONS)).forEach { (id, label) ->
        FilterChip(selected = id == selectedId, onClick = { onSelect(id) }, label = { Text(label) })
    }
}
