package com.moamen.pos.domain.feature

/**
 * سجل الوحدات الاختيارية: المرجع الوحيد لمعرفة ما هي الوحدات وما اعتمادياتها وأي خطة تتيحها.
 *
 * يتحقق من سلامته عند الإنشاء كي يفشل البناء (والاختبارات) فوراً بدل أن يظهر الخطأ عند المستخدم:
 * معرّف مكرر، وحدة ناقصة أو زائدة، اعتمادية على نفسها أو على وحدة غير موجودة، أو دورة اعتماديات.
 */
internal class FeatureRegistry(
    modules: List<FeatureModule>,
) {
    private val byId: Map<FeatureId, FeatureModule> = modules.associateBy { it.id }

    /** كل الوحدات بترتيب التعريف. */
    val all: List<FeatureModule> = modules

    init {
        validateIds(modules)
        validateDependencies()
        validateNoCycles()
    }

    /** وصف الوحدة [id]. */
    operator fun get(id: FeatureId): FeatureModule = byId.getValue(id)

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
        val default: FeatureRegistry by lazy { FeatureRegistry(FeatureCatalog.modules) }
    }
}
