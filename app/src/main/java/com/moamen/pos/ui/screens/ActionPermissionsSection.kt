package com.moamen.pos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.domain.permission.ActionGroup
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.permission.ActionPermissions
import com.moamen.pos.ui.viewmodel.ActionPermissionsViewModel
import org.koin.androidx.compose.koinViewModel

private val TEMPLATE_ROLES =
    listOf(
        UserRole.CASHIER to R.string.action_perms_role_cashier,
        UserRole.SUPERVISOR to R.string.action_perms_role_supervisor,
        UserRole.INVENTORY_MANAGER to R.string.action_perms_role_inventory,
    )

/**
 * صلاحيات العمليات لمستخدم: قوالب جاهزة بزر واحد ثم مفتاح لكل عملية مجمّعة. تنبّه إن كان النظام غير مفعّل في الإعدادات
 * (الاختيارات تُحفظ وتسري عند التفعيل). المدير لا تُعرض له لأنه يملك كل العمليات دائماً.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionPermissionsSection(
    role: String,
    selected: Set<ActionPermission>,
    onChange: (Set<ActionPermission>) -> Unit,
) {
    if (role == UserRole.ADMIN) return
    val viewModel: ActionPermissionsViewModel = koinViewModel()
    val enforced by viewModel.enforced.collectAsStateWithLifecycle()
    Text(
        stringResource(R.string.action_perms_section_title),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (!enforced) {
        Text(
            stringResource(R.string.action_perms_disabled_note),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TEMPLATE_ROLES.forEach { (templateRole, labelRes) ->
            FilterChip(
                selected = selected == ActionPermissions.template(templateRole),
                onClick = { onChange(ActionPermissions.template(templateRole)) },
                label = { Text(stringResource(R.string.action_perms_apply_template, stringResource(labelRes)), fontSize = 11.sp) },
            )
        }
    }
    ActionGroup.entries.forEach { group ->
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            stringResource(group.labelRes()),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Column {
            ActionPermission.entries.filter { it.group == group }.forEach { action ->
                PermissionSwitchRow(stringResource(action.labelRes()), action in selected) { on ->
                    onChange(if (on) selected + action else selected - action)
                }
            }
        }
    }
}
