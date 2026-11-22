package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.ShoppingBag
import com.moamen.pos.ui.icons.Tune
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.ImageStorage
import com.moamen.pos.util.Money
import com.moamen.pos.util.formatQty

@Composable
fun ProductItemCard(
    productView: ProductView,
    currencySymbol: String,
    categoryName: String = "",
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onManageVariants: () -> Unit = {},
) {
    val product = productView.product
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)).background(Color.LightGray),
                contentAlignment = Alignment.Center,
            ) {
                val hasImage = remember(product.imageUri) { ImageStorage.isDisplayable(product.imageUri) }
                if (hasImage) {
                    AsyncImage(
                        model = remember(product.imageUri) { ImageStorage.imageModel(product.imageUri) },
                        contentDescription = stringResource(R.string.products_product_item_card_3, product.name.toString()),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = Color.Gray)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(product.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (categoryName.isNotBlank()) {
                    Text(categoryName, fontSize = 12.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${Money.format(product.price)} $currencySymbol", color = PosPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.width(8.dp))
                    when (product.trackingMode) {
                        "SERVICE" -> {
                            Text(
                                stringResource(R.string.products_product_item_card_2),
                                fontSize = 12.sp,
                                color = Color.DarkGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        "RECIPE" -> {
                            Text(
                                stringResource(R.string.products_product_item_card_4, productView.stockQuantity.formatQty().toString()),
                                fontSize = 12.sp,
                                color = if (productView.stockQuantity <= 0.0) Color.Red else Color.DarkGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        else -> {
                            Text(
                                stringResource(R.string.products_product_item_card_1, productView.stockQuantity.formatQty().toString()),
                                fontSize = 12.sp,
                                color = if (productView.stockQuantity <= productView.minStockAlert) Color.Red else Color.DarkGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onManageVariants) {
                Icon(Icons.Default.Tune, contentDescription = stringResource(R.string.products_product_item_card_5), tint = PosPrimary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete), tint = Color.Red)
            }
        }
    }
}
