package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.TableMapRules
import com.moamen.pos.data.model.TableShape
import com.moamen.pos.data.model.TableStatus
import com.moamen.pos.ui.theme.Amber400
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.CarbonGreen60
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Red800
import com.moamen.pos.ui.theme.Slate900

/** ألوان الحالات: أخضر فاضية، أصفر محجوزة، أحمر مشغولة. الأصفر بنص غامق علشان التباين. */
internal fun tableFillColor(status: TableStatus): Color =
    when (status) {
        TableStatus.FREE -> Emerald600
        TableStatus.RESERVED -> Amber400
        TableStatus.OCCUPIED -> Red600
    }

internal fun tableBorderColor(status: TableStatus): Color =
    when (status) {
        TableStatus.FREE -> CarbonGreen60
        TableStatus.RESERVED -> Amber600
        TableStatus.OCCUPIED -> Red800
    }

internal fun tableTextColor(status: TableStatus): Color = if (status == TableStatus.RESERVED) Slate900 else Color.White

/**
 * رسم طاولة واحدة بالشكل الهندسي من غير كراسي: دائرة أو مربع أو مستطيل بمقاس يكبر مع عدد المقاعد.
 * اللون بيدل على الحالة، والمشغولة بس بتعرض إجمالي الطلب ([amountText]) بدل كلمة «مشغولة».
 * [selected] = الطاولة المحددة للطلب الحالي (إطار سميك). من غير [onClick] الرسم للعرض بس (معاينة المحرر).
 */
@Composable
internal fun TableTile(
    number: String,
    shape: String,
    seats: Int,
    status: TableStatus,
    amountText: String?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val size = TableMapRules.sizeDp(shape, seats)
    val tileShape: Shape = if (TableShape.normalize(shape) == TableShape.ROUND) CircleShape else RoundedCornerShape(14.dp)
    val textColor = tableTextColor(status)
    val borderColor = if (selected) MaterialTheme.colorScheme.onSurface else tableBorderColor(status)
    val description =
        when (status) {
            TableStatus.FREE -> stringResource(R.string.table_map_a11y_free, number)
            TableStatus.RESERVED -> stringResource(R.string.table_map_a11y_reserved, number)
            TableStatus.OCCUPIED -> stringResource(R.string.table_map_a11y_occupied, number, amountText.orEmpty())
        }
    val clickModifier = if (onClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick) else Modifier

    Box(
        modifier =
            modifier
                .size(width = size.width.dp, height = size.height.dp)
                .clip(tileShape)
                .background(tableFillColor(status))
                .border(width = if (selected) 4.dp else 2.dp, color = borderColor, shape = tileShape)
                .then(clickModifier)
                .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.table_map_tile_label),
                fontSize = 10.sp,
                color = textColor,
                maxLines = 1,
            )
            Text(
                text = number,
                fontSize = if (number.length > 5) 14.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (amountText != null) {
                Text(
                    text = amountText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
