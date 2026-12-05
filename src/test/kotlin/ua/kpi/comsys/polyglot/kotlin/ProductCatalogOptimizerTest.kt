package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

class ProductCatalogOptimizerTest {
    @Test
    @Timeout(5)
    fun `suspend API handles nullable Java prices and category`() = runBlocking {
        val repository = object : JavaProductRepository() {
            override fun findBasePrice(productId: Long): BigDecimal? =
                if (productId == 1L) BigDecimal("12.50") else null
        }
        ProductCatalogOptimizer(repository).use { service ->
            val result = service.calculateBatchValue(
                ProductBatchQuery(listOf(1L, 2L, 1L), "ELECTRONICS"),
                BigDecimal("3.00"),
            )
            assertEquals(3, result.processedCount())
            assertEquals(BigDecimal("28.00"), result.totalCatalogValue())
            assertEquals(listOf("ELECTRONICS"), result.categories())
        }
    }

    @Test
    fun `empty batch and invalid fallback`() {
        ProductCatalogOptimizer(JavaProductRepository()).use { service ->
            val empty = service.calculateBatchValueAsync(emptyList()).join()
            assertEquals(0, empty.processedCount())
            assertEquals(BigDecimal.ZERO, empty.totalCatalogValue())
            assertThrows(IllegalArgumentException::class.java) {
                service.calculateBatchValueAsync(listOf(1L), BigDecimal("-0.01"))
            }
        }
    }
}
