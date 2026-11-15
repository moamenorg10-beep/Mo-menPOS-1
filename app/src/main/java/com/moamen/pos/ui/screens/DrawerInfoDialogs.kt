package com.moamen.pos.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moamen.pos.ui.icons.HelpOutline
import com.moamen.pos.ui.icons.Receipt
import com.moamen.pos.ui.icons.Share
import com.moamen.pos.ui.theme.Amber400
import com.moamen.pos.ui.theme.Blue900
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.util.AppLog

@Composable
fun HelpSupportDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(38.dp))
        },
        title = {
            Text("المساعدة والدعم الفني", fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("مرحباً بك في نظام MPOS لنقاط البيع وإدارة المطاعم والمحلات:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("• نقطة البيع: أضف الأصناف بنقرة واحدة أو امسح الباركود بالكاميرا.", fontSize = 12.sp, color = Slate600)
                Text("• تعديل وإلغاء الفواتير: متاح من القائمة الجانبية مع إرجاع المخزون التلقائي.", fontSize = 12.sp, color = Slate600)
                Text("• إدارة الورديات: قفل الصندوق واستخراج تقارير Z.", fontSize = 12.sp, color = Slate600)
                Text("• النسخ الاحتياطي: حفظ واسترجاع البيانات محلياً أو عبر إكسيل.", fontSize = 12.sp, color = Slate600)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "الدعم الفني متاح 24/7 عبر البريد والنظام المباشر.",
                    fontSize = 11.sp,
                    color = PosPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text("إغلاق", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

/**
 * About Application Dialog for "عن البرنامج"
 */
@Composable
fun AboutAppDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(shape = RoundedCornerShape(12.dp), color = Blue900, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Receipt, contentDescription = null, tint = Amber400, modifier = Modifier.size(28.dp))
                }
            }
        },
        title = {
            Text(
                "Mo'menPOS - Micro Point Of Sale",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("الإصدار: 2.5.0 Pro Edition", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PosPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "نظام سحابي ومحلي متكامل لإدارة نقاط البيع، المخزون، التكاليف، وفواتير الكاشير مع دعم الطابعات الحرارية وكاميرا الباركود.",
                    fontSize = 11.sp,
                    color = Slate600,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("جميع الحقوق محفوظة © 2026", fontSize = 11.sp, color = Color.Gray)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text("حسناً", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

/**
 * Share App helper
 */
fun shareApp(context: Context) {
    try {
        val sendIntent =
            Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, "جرب نظام Mo'menPOS الذكي لنقاط البيع وإدارة المطاعم والمحلات التجارية على أندرويد!")
                type = "text/plain"
            }
        context.startActivity(Intent.createChooser(sendIntent, "مشاركة تطبيق Mo'menPOS"))
    } catch (e: android.content.ActivityNotFoundException) {
        AppLog.w("DrawerExtraDialogs", "App share failed: ${e.javaClass.simpleName}")
    } catch (e: SecurityException) {
        AppLog.w("DrawerExtraDialogs", "App share failed: ${e.javaClass.simpleName}")
    }
}
