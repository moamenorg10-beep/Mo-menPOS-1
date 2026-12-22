package com.moamen.pos.ui.screens.customers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone

/**
 * حالة نافذة ملف العميل: الحوارات الفرعية (هاتف، عنوان، سداد دين) والعنصر المحدد لكل منها.
 */
class CustomerProfileState {
    var showDebtPaymentDialog by mutableStateOf(false)
    var unpaidOnly by mutableStateOf(false)
    var phoneToEdit by mutableStateOf<CustomerPhone?>(null)
    var phoneToDelete by mutableStateOf<CustomerPhone?>(null)
    var showAddPhoneDialog by mutableStateOf(false)
    var showEditPrimaryPhoneDialog by mutableStateOf(false)
    var showEditPrimaryAddressDialog by mutableStateOf(false)
    var addressToEdit by mutableStateOf<CustomerAddress?>(null)
    var addressToDelete by mutableStateOf<CustomerAddress?>(null)
    var showAddAddressDialog by mutableStateOf(false)
}
