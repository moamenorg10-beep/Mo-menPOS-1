package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.repository.ImportRepository
import com.moamen.pos.domain.imports.ColumnMapper
import com.moamen.pos.domain.imports.CsvReader
import com.moamen.pos.domain.imports.CsvTable
import com.moamen.pos.domain.imports.DuplicatePolicy
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.domain.imports.ImportOutcome
import com.moamen.pos.domain.imports.ImportPlan
import com.moamen.pos.domain.imports.ImportRequest
import com.moamen.pos.domain.imports.ImportTarget
import com.moamen.pos.domain.imports.RowAction
import com.moamen.pos.domain.permission.ActionPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ImportStep {
    PICK,
    MAP,
    PREVIEW,
    DONE,
}

/** سبب رفض الخطوة التالية (تُترجم الرسالة في الشاشة). */
enum class ImportBlock {
    NONE,
    DENIED,
    EMPTY_FILE,
    NO_NAME_COLUMN,
    NO_PRICE_COLUMN,
    NOTHING_TO_IMPORT,
    FAILED,
}

data class ImportUiState(
    val step: ImportStep = ImportStep.PICK,
    val target: ImportTarget = ImportTarget.PRODUCTS,
    val policy: DuplicatePolicy = DuplicatePolicy.SKIP,
    val table: CsvTable? = null,
    val mapping: Map<ImportField, Int> = emptyMap(),
    val plan: ImportPlan? = null,
    val createMissingTaxRates: Boolean = false,
    val outcome: ImportOutcome? = null,
    val block: ImportBlock = ImportBlock.NONE,
    val busy: Boolean = false,
)

/**
 * معالج الاستيراد بأربع خطوات: اختيار الملف، ربط الأعمدة، معاينة بالأخطاء، تنفيذ.
 * `INVENTORY` مطلوبة دائماً، و`STOCK_ADJUST` إذا مست الخطة التكلفة أو الرصيد الافتتاحي (يُفحص عند التنفيذ).
 */
class ImportViewModel(
    private val repository: ImportRepository,
    private val sessionState: SessionState = SessionState(),
    private val settingsState: SettingsState? = null,
) : ViewModel() {
    private val permissions = sessionState.gate { settingsState?.appSettings?.value?.enableActionPermissions == true }
    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state

    /** المرادفات تُمرَّر من الشاشة (مبنية من strings.xml). */
    private var synonyms: Map<ImportField, List<String>> = emptyMap()

    /** هل نسب الضريبة المتعددة مفعّلة؟ العمود يُهمل بدونها. */
    val multiTaxEnabled: Boolean get() = settingsState?.appSettings?.value?.enableMultiTaxRates == true

    val canImport: Boolean get() = permissions.has(Permission.INVENTORY)

    fun reset() {
        _state.value = ImportUiState()
    }

    fun setTarget(target: ImportTarget) {
        _state.update { it.copy(target = target, mapping = emptyMap(), plan = null, block = ImportBlock.NONE) }
        _state.remap(synonyms)
    }

    fun setPolicy(policy: DuplicatePolicy) {
        _state.update { it.copy(policy = policy, plan = null) }
    }

    fun setCreateTaxRates(allow: Boolean) {
        _state.update { it.copy(createMissingTaxRates = allow) }
    }

    fun setSynonyms(value: Map<ImportField, List<String>>) {
        synonyms = value
        _state.remap(synonyms)
    }

    /** يقرأ نص الملف؛ null = تعذرت القراءة. */
    fun load(text: String?) {
        if (!canImport) return _state.block(ImportBlock.DENIED)
        val table = text?.let { CsvReader.parse(it) }
        if (table == null || table.header.isEmpty() || table.rows.isEmpty()) return _state.block(ImportBlock.EMPTY_FILE)
        _state.update { it.copy(table = table, step = ImportStep.MAP, plan = null, block = ImportBlock.NONE) }
        _state.remap(synonyms)
    }

    fun setColumn(
        field: ImportField,
        column: Int?,
    ) {
        _state.update { current ->
            val next = current.mapping.toMutableMap()
            next.remove(field)
            if (column != null) {
                // العمود الواحد لا يخدم حقلين
                next.entries.removeAll { it.value == column }
                next[field] = column
            }
            current.copy(mapping = next, plan = null)
        }
    }

    fun back() {
        _state.update {
            when (it.step) {
                ImportStep.PREVIEW -> it.copy(step = ImportStep.MAP, plan = null, block = ImportBlock.NONE)
                ImportStep.MAP -> it.copy(step = ImportStep.PICK, table = null, mapping = emptyMap(), block = ImportBlock.NONE)
                else -> it
            }
        }
    }

    fun preview() {
        val current = _state.value
        val table = current.table
        val block =
            when {
                table == null -> {
                    ImportBlock.NONE
                }

                !canImport -> {
                    ImportBlock.DENIED
                }

                ImportField.NAME !in current.mapping -> {
                    ImportBlock.NO_NAME_COLUMN
                }

                current.target == ImportTarget.PRODUCTS && ImportField.PRICE !in current.mapping -> {
                    ImportBlock.NO_PRICE_COLUMN
                }

                else -> {
                    null
                }
            }
        if (block != null) {
            _state.block(block)
        } else if (table != null) {
            _state.update { it.copy(busy = true, block = ImportBlock.NONE) }
            viewModelScope.launch {
                val request = request(current, table, defaultUnit = "", multiTaxEnabled, sessionState)
                val plan = repository.preview(request)
                _state.update { it.copy(plan = plan, step = ImportStep.PREVIEW, busy = false) }
            }
        }
    }

    /** ينفّذ الاستيراد؛ [defaultUnit] وحدة الأصناف الجديدة التي لا وحدة لها في الملف. */
    fun execute(defaultUnit: String) {
        val current = _state.value
        val table = current.table
        val plan = current.plan
        val block =
            when {
                table == null || plan == null -> null
                current.busy -> null
                !canImport -> ImportBlock.DENIED
                plan.touchesStock && !permissions.authorize(ActionPermission.STOCK_ADJUST) -> ImportBlock.DENIED
                plan.count(RowAction.CREATE) + plan.count(RowAction.CHANGE) == 0 -> ImportBlock.NOTHING_TO_IMPORT
                else -> null
            }
        if (block != null) {
            _state.block(block)
        } else if (table != null && plan != null && !current.busy) {
            _state.update { it.copy(busy = true, block = ImportBlock.NONE) }
            viewModelScope.launch {
                val importRequest = request(current, table, defaultUnit, multiTaxEnabled, sessionState)
                val outcome = runCatching { repository.execute(importRequest) }.getOrNull()
                _state.update {
                    if (outcome == null) {
                        it.copy(busy = false, block = ImportBlock.FAILED)
                    } else {
                        it.copy(busy = false, outcome = outcome, step = ImportStep.DONE)
                    }
                }
            }
        }
    }
}

private fun request(
    current: ImportUiState,
    table: CsvTable,
    defaultUnit: String,
    multiTaxEnabled: Boolean,
    sessionState: SessionState,
) = ImportRequest(
    target = current.target,
    policy = current.policy,
    mapping = if (multiTaxEnabled) current.mapping else current.mapping - ImportField.TAX_RATE,
    table = table,
    createMissingTaxRates = current.createMissingTaxRates && multiTaxEnabled,
    defaultUnit = defaultUnit,
    userId = sessionState.currentUser.value?.id,
)

private fun MutableStateFlow<ImportUiState>.remap(synonyms: Map<ImportField, List<String>>) {
    update { current ->
        val table = current.table ?: return@update current
        current.copy(mapping = ColumnMapper.guess(table.header, synonyms, current.target))
    }
}

private fun MutableStateFlow<ImportUiState>.block(reason: ImportBlock) {
    update { it.copy(block = reason, busy = false) }
}
