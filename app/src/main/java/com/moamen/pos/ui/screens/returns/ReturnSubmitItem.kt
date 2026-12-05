package com.moamen.pos.ui.screens.returns

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.ui.icons.AssignmentReturn
import com.moamen.pos.ui.theme.Rose400
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Slate900
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.formatQty

fun LazyListScope.ReturnSubmitItem(
    order: Order,
    orderItems: List<OrderItem>,
    returnedQuantities: MutableMap<Long, Long>,
    alreadyReturned: Map<Long, Long>,
    currency: String,
    viewModel: ReturnsViewModel,
    onConfirmRequest: () -> Unit,
) {
    // Step 4: Submit & Summary
    item {
        val context = LocalContext.current
        // Calculate total refund amount
        val totalRefundCalculated =
            viewModel.calculateReturnRefundAmount(
                order,
                orderItems,
                returnedQuantities,
                alreadyReturned,
            )
        val totalItemsCount = returnedQuantities.values.sum()

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Slate900),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.returns_return_submit_item_1),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                        )
                        Text(
                            text = stringResource(R.string.returns_return_submit_item_3, totalItemsCount.formatQty().toString()),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    // Dynamic subtotal indicator
                    Text(
                        text = "${Money.format(totalRefundCalculated)} $currency",
                        color = Rose400,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (totalItemsCount <= 0L) {
                            Toast.makeText(context, "يرجى تحديد صنف واحد على الأقل لإرجاعه", Toast.LENGTH_LONG).show()
                        } else {
                            onConfirmRequest()
                        }
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("btn_confirm_return_process"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Rose600),
                ) {
                    Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.returns_return_submit_item_2),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
