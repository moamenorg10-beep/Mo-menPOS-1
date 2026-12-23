package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.PauseCircle
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.icons.ShoppingCart
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Yellow600

/** شريط العنوان لشاشة نقطة البيع: زر الرجوع، والفواتير المعلقة، وأيقونة السلة مع عدادها. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosTopBar(
    onBack: () -> Unit,
    heldCount: Int,
    cartCount: Int,
    onOpenHeldInvoices: () -> Unit,
    onOpenCart: () -> Unit,
    showTableMap: Boolean = false,
    onOpenTableMap: () -> Unit = {},
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.pos_top_bar_3),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pos_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
            }
        },
        actions = {
            Spacer(modifier = Modifier.width(16.dp))
            // خريطة الطاولات (لما تكون مفعّلة من الإعدادات)
            if (showTableMap) {
                IconButton(onClick = onOpenTableMap, modifier = Modifier.testTag("open_table_map_button")) {
                    Icon(
                        Icons.Default.Restaurant,
                        contentDescription = stringResource(R.string.table_map_open),
                        tint = Color.White,
                    )
                }
            }
            // الفواتير المعلقة
            BadgedBox(
                badge = {
                    if (heldCount > 0) {
                        Badge(
                            containerColor = Red500,
                            contentColor = Color.White,
                        ) {
                            Text(text = "$heldCount", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                modifier =
                    Modifier
                        .padding(start = 8.dp, end = 8.dp)
                        .clickable { onOpenHeldInvoices() }
                        .testTag("open_held_invoices_button"),
            ) {
                Icon(
                    Icons.Default.PauseCircle,
                    contentDescription = stringResource(R.string.pos_top_bar_2),
                    tint = Color.White,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // سلة الطلب الحالية
            BadgedBox(
                badge = {
                    if (cartCount > 0) {
                        Badge(
                            containerColor = Yellow600,
                            contentColor = Color.Black,
                        ) {
                            Text(text = "$cartCount", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                modifier =
                    Modifier
                        .padding(start = 8.dp, end = 8.dp)
                        .clickable { onOpenCart() }
                        .testTag("open_cart_button"),
            ) {
                Icon(
                    Icons.Default.ShoppingCart,
                    contentDescription = stringResource(R.string.pos_top_bar_1),
                    tint = Color.White,
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}
