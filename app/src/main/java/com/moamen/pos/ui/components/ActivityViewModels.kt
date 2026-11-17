package com.moamen.pos.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import org.koin.androidx.compose.koinViewModel

private tailrec fun Context.findComponentActivity(): ComponentActivity =
    when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findComponentActivity()
        else -> error("No ComponentActivity in this composition context")
    }

/**
 * نسخة [SyncBackupViewModel] المرتبطة بالنشاط (واحدة لكل التطبيق). المزامنة وطلب «ارفع أولاً» حالتهما داخل النسخة،
 * فلو أخذت كل شاشة نسختها لما رأى حوار التأكيد في الواجهة العلوية طلباً صدر من شاشة النسخ الاحتياطي.
 */
@Composable
fun activitySyncBackupViewModel(): SyncBackupViewModel =
    koinViewModel(viewModelStoreOwner = LocalContext.current.findComponentActivity())

/** نسخة [PartiesViewModel] المرتبطة بالنشاط: حالة المكالمة الواردة داخلها وتصل إليها واجهة المتصل والمستقبِل معاً. */
@Composable
fun activityPartiesViewModel(): PartiesViewModel =
    koinViewModel(viewModelStoreOwner = LocalContext.current.findComponentActivity())
