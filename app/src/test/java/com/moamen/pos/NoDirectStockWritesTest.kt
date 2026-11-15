package com.moamen.pos

import org.junit.Assert.assertTrue
import org.junit.Test

class NoDirectStockWritesTest {
    @Test
    fun noStockWritesOutsideGateway() {
        val bad =
            Regex(
                """UPDATE\s+stock_items\s+SET\s+stockQuantity|restockProduct|deductProductStock|deductIngredientStock""",
            )
        val hits =
            java.io
                .File("src/main/java")
                .walkTopDown()
                .filter { it.extension == "kt" }
                .flatMap { f ->
                    f.readLines().mapIndexedNotNull { i, line ->
                        if (bad.containsMatchIn(line)) "${f.name}:${i + 1}" else null
                    }
                }.toList()
        assertTrue("Direct stock writes found: $hits", hits.isEmpty())
    }
}
