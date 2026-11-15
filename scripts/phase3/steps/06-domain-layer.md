# Step 06 - move business logic into a pure `domain` layer (plan 3.3)

Goal: calculation and decision logic that does not need Android or Room lives in `com.moamen.pos.domain.*` (plain Kotlin,
JVM-testable). Already there: pricing percentages and shift cash closing (see `domain/`).

Do:
1. Find logic in `util/`, `data/` (non-DAO), `ui/viewmodel/*Operations` and the ViewModels that is pure: tax, discount, loyalty
   points, order totals, return/refund settlement, payment split, purchase totals, supplier statement, stock-ledger rules,
   numbering formats. Move it to `domain/<area>/` with no `android.*`, `androidx.room.*` or `Context` imports.
2. Keep entry points stable: leave a thin delegating function where many call sites exist, or update callers.
3. Add fast JVM unit tests (`app/src/test`, no Robolectric) for every moved unit, including edge cases (rounding in `Money`/`Qty`,
   zero, negative, maximum discount). Moving code without tests is not allowed.
4. Add an architecture check to `scripts/check_architecture.py` (and its tests in `scripts/tests`) that fails when a file under
   `domain/` imports `android.`, `androidx.` or `com.moamen.pos.data.dao`.
