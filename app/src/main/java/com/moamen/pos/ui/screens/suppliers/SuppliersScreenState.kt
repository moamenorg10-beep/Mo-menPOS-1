package com.moamen.pos.ui.screens.suppliers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.Supplier

/**
 * حالة شاشة الموردين: البحث، والحوارات الظاهرة والمورد المحدد لكل منها، وحقول الإضافة والتعديل، وملف CSV المؤقت.
 * تُنشأ مرة في SuppliersScreen وتُمرَّر إلى الأجزاء كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class SuppliersScreenState {
    var searchQuery by mutableStateOf("")
    var showAddDialog by mutableStateOf(false)
    var selectedSupplierForDetails by mutableStateOf<Supplier?>(null)
    var supplierToPayDebt by mutableStateOf<Supplier?>(null)
    var supplierToEdit by mutableStateOf<Supplier?>(null)
    var supplierToDelete by mutableStateOf<Supplier?>(null)

    var nameInput by mutableStateOf("")
    var categoryInput by mutableStateOf("")
    var phoneInput by mutableStateOf("")
    var addressInput by mutableStateOf("")
    var emailInput by mutableStateOf("")

    var editSupplierNameInput by mutableStateOf("")
    var editSupplierCategoryInput by mutableStateOf("")
    var editSupplierPhoneInput by mutableStateOf("")
    var editSupplierAddressInput by mutableStateOf("")
    var editSupplierEmailInput by mutableStateOf("")

    var pendingCsvContent by mutableStateOf<String?>(null)
}
