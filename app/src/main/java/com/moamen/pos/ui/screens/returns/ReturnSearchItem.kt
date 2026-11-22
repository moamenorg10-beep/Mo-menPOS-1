package com.moamen.pos.ui.screens.returns

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.screens.INVOICE_FILTER_ACTIVE
import com.moamen.pos.ui.screens.INVOICE_FILTER_RETURNED
import com.moamen.pos.ui.screens.InvoiceStatusFilterChips
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Rose600

fun LazyListScope.ReturnSearchItem(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onScanClick: () -> Unit,
    availableCount: Int,
    isOrderSelected: Boolean,
    selectedFilter: String = INVOICE_FILTER_ACTIVE,
    onFilterSelected: (String) -> Unit = {},
) {
    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Rose600.copy(alpha = 0.12f),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "1",
                                fontWeight = FontWeight.Bold,
                                color = Rose600,
                                fontSize = 15.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.returns_return_search_item_1),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag("return_search_order_input"),
                    placeholder = {
                        Text(
                            stringResource(R.string.returns_return_search_item_4),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.returns_return_search_item_3),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = onScanClick) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = stringResource(R.string.returns_return_search_item_5),
                                tint = PosPrimary,
                            )
                        }
                    },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(12.dp),
                )

                if (!isOrderSelected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    // نفس فلاتر صفحة الإلغاء: قابلة للإرجاع / الكل / مرتجعة
                    InvoiceStatusFilterChips(
                        selectedFilter = selectedFilter,
                        onFilterSelected = onFilterSelected,
                        activeLabel = stringResource(R.string.returns_create_purchase_1),
                        doneLabel = stringResource(R.string.common_5),
                        accent = Rose600,
                        doneKey = INVOICE_FILTER_RETURNED,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.returns_return_search_item_2, availableCount.toString()),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
