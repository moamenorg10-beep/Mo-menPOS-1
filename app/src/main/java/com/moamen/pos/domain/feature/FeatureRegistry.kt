package com.moamen.pos.domain.feature

/**
 * سجل الوحدات الاختيارية: المرجع الوحيد لمعرفة ما هي الوحدات وما اعتمادياتها وأي خطة تتيحها.
 *
 * يتحقق من سلامته عند الإنشاء كي يفشل البناء (والاختبارات) فوراً بدل أن يظهر الخطأ عند المستخدم:
 * معرّف مكرر، وحدة ناقصة أو زائدة، اعتمادية على نفسها أو على وحدة غير موجودة، دورة اعتماديات،
 * جدول أو مسار تملكه وحدتان، جدول وحدة مكرر في النواة، أو قطاع غير معروف.
 *
 * @param coreTables جداول النواة (للتحقق من أن جدولاً لا يتبع النواة ووحدة معاً).
 * @param knownSectors القطاعات المسموح بها في [FeatureModule.sectors].
 * @param requireMetadata true يفرض أن لكل وحدة قسماً في الإعدادات (السجل الفعلي)؛ الاختبارات التي تبني
 *   وحدات مبسطة تتركه false.
 */
@Suppress("TooManyFunctions") // استعلامات السجل (وحدات/أقسام/جداول/مسارات/قطاعات) مترابطة في كلاس واحد
internal class FeatureRegistry(
    modules: List<FeatureModule>,
    coreTables: Set<String> = emptySet(),
    private val knownSectors: Set<String> = FeatureCatalog.knownSectors,
    requireMetadata: Boolean = false,
) {
    private val byId: Map<FeatureId, FeatureModule> = modules.associateBy { it.id }

    /** كل الوحدات بترتيب التعريف. */
    val all: List<FeatureModule> = modules

    init {
        validateIds(modules)
        validateDependencies()
        validateNoCycles()
        validateOwnership(coreTables)
        validateSectors()
        if (requireMetadata) validateMetadata()
    }

    /** وصف الوحدة [id]. */
    operator fun get(id: FeatureId): FeatureModule = byId.getValue(id)

    /** الوحدة المالكة للجدول [table]، أو null إذا كان من النواة أو غير معروف. */
    fun moduleOfTable(table: String): FeatureModule? = all.firstOrNull { table in it.tables }

    /** الوحدة التي تقوم عليها الشاشة ذات المفتاح [routeKey]، أو null إذا كانت الشاشة أساسية. */
    fun moduleOfRoute(routeKey: String): FeatureModule? = all.firstOrNull { routeKey in it.routes }

    /** وحدات القسم [section] بترتيب التعريف. */
    fun inSection(section: FeatureSection): List<FeatureModule> = all.filter { it.section == section }

    /** الوحدات التي يضبطها قالب القطاع عند تطبيقه. */
    val sectorManagedModules: Set<FeatureId> = modules.filter { it.sectorManaged }.map { it.id }.toSet()

    /** الوحدات التي يفعّلها قالب القطاع [sector] (الأسماء بحروف كبيرة؛ القطاع المجهول كالعام). */
    fun enabledForSector(sector: String): Set<FeatureId> {
        val upper = sector.uppercase()
        return all.filter { it.sectorManaged && upper in it.sectors }.map { it.id }.toSet()
    }

    private fun validateIds(modules: List<FeatureModule>) {
        require(byId.size == modules.size) { "Duplicate feature ids in registry" }
        val missing = FeatureId.entries.filter { it !in byId }
        require(missing.isEmpty()) { "Features without a module: $missing" }
    }

    private fun validateDependencies() {
        for (module in all) {
            require(module.id !in module.dependsOn) { "${module.id} depends on itself" }
            val unknown = module.dependsOn.filter { it !in byId }
            require(unknown.isEmpty()) { "${module.id} depends on unknown features: $unknown" }
        }
    }

    private fun validateOwnership(coreTables: Set<String>) {
        val owners = mutableMapOf<String, FeatureId>()
        val routeOwners = mutableMapOf<String, FeatureId>()
        for (module in all) {
            for (table in module.tables) {
                require(table.isNotBlank()) { "${module.id} declares a blank table name" }
                require(table !in coreTables) { "Table '$table' is both core and owned by ${module.id}" }
                val other = owners.put(table, module.id)
                require(other == null) { "Table '$table' is owned by both $other and ${module.id}" }
            }
            for (route in module.routes) {
                require(route.isNotBlank()) { "${module.id} declares a blank route key" }
                val other = routeOwners.put(route, module.id)
                require(other == null) { "Route '$route' is owned by both $other and ${module.id}" }
            }
        }
    }

    private fun validateSectors() {
        for (module in all) {
            val unknown = module.sectors.filter { it !in knownSectors }
            require(unknown.isEmpty()) { "${module.id} lists unknown sectors: $unknown" }
            require(module.sectorManaged || module.sectors.isEmpty()) {
                "${module.id} lists sectors but is not sector-managed, so the template would never apply them"
            }
        }
    }

    private fun validateMetadata() {
        val noSection = all.filter { it.section == null }.map { it.id }
        require(noSection.isEmpty()) { "Features without a settings section: $noSection" }
    }

    private fun validateNoCycles() {
        val done = mutableSetOf<FeatureId>()
        for (module in all) visit(module.id, ArrayDeque(), done)
    }

    private fun visit(
        id: FeatureId,
        path: ArrayDeque<FeatureId>,
        done: MutableSet<FeatureId>,
    ) {
        if (id in done) return
        require(id !in path) { "Dependency cycle: ${(path + id).joinToString(" -> ")}" }
        path.addLast(id)
        for (dependency in get(id).dependsOn) visit(dependency, path, done)
        path.removeLast()
        done += id
    }

    companion object {
        /** السجل الفعلي للتطبيق. */
        val default: FeatureRegistry by lazy {
            FeatureRegistry(FeatureCatalog.modules, FeatureCatalog.coreTables, FeatureCatalog.knownSectors, requireMetadata = true)
        }
    }
}
