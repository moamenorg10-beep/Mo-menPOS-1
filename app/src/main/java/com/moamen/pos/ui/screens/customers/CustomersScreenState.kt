package com.moamen.pos.ui.screens.customers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.Customer

/**
 * حالة شاشة العملاء: البحث، والحوارات الظاهرة، وحقول الإضافة والتعديل، وملف CSV المؤقت.
 * تُنشأ مرة في CustomersScreen وتُمرَّر إلى الأجزاء كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class CustomersScreenState {
    var searchQuery by mutableStateOf("")
    var showAddDialog by mutableStateOf(false)
    var selectedCustomerForDetails by mutableStateOf<Customer?>(null)
    var customerToEdit by mutableStateOf<Customer?>(null)
    var customerToDelete by mutableStateOf<Customer?>(null)
    var nameInput by mutableStateOf("")
    var phoneInput by mutableStateOf("")
    var addressInput by mutableStateOf("")
    var notesInput by mutableStateOf("")
    var extraPhonesInput by mutableStateOf(listOf<String>())
    var extraAddressesInput by mutableStateOf(listOf<String>())
    var editNameInput by mutableStateOf("")
    var editPhoneInput by mutableStateOf("")
    var editAddressInput by mutableStateOf("")
    var editNotesInput by mutableStateOf("")
    var editExtraPhonesInput by mutableStateOf(listOf<String>())
    var editExtraAddressesInput by mutableStateOf(listOf<String>())
    var pendingCsvContent by mutableStateOf<String?>(null)
}
