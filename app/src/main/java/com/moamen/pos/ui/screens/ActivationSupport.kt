package com.moamen.pos.ui.screens

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.moamen.pos.R
import java.net.URLEncoder

// رقم الدعم على واتساب بالصيغة الدولية بدون + أو مسافات (لا يظهر في الواجهة)
const val SUPPORT_WHATSAPP = "201014729296"

/** يفتح واتساب برسالة جاهزة فيها كود الجهاز. لو فشل يفتح قائمة المشاركة العادية. */
fun openActivationWhatsApp(
    context: Context,
    code: String,
) {
    val message =
        URLEncoder
            .encode(
                context.getString(R.string.activation_support_whatsapp_message, code),
                "UTF-8",
            ).replace("+", "%20")
    val uri = "https://api.whatsapp.com/send?phone=$SUPPORT_WHATSAPP&text=$message".toUri()
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: android.content.ActivityNotFoundException) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, context.getString(R.string.license_activation_dialog_12, code))
            }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.activation_support_send_device_code)))
    } catch (_: SecurityException) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, context.getString(R.string.license_activation_dialog_12, code))
            }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.activation_support_send_device_code)))
    }
}
