package com.moamen.pos.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.viewmodel.ActionPermissionsViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * هل يرى المستخدم الحالي التكلفة والربح؟ (صلاحية «عرض التكلفة والربح»؛ قبل تفعيل صلاحيات العمليات تبقى مسموحة كما كانت).
 * للعرض فقط: الشاشات تخفي ما لا يحق له رؤيته ولا تعرض بديلاً مضلّلاً مثل صفر.
 */
@Composable
internal fun rememberCanViewCost(): Boolean {
    val viewModel: ActionPermissionsViewModel = koinViewModel()
    val allowed by viewModel.allowed.collectAsStateWithLifecycle()
    return ActionPermission.COST_VIEW in allowed
}
