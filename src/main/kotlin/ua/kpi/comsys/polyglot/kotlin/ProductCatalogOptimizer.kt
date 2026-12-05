package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.PricingSummary
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

/** Owns its virtual-thread executor; callers must close it after outstanding futures complete. */
class ProductCatalogOptimizer(private val repository: JavaProductRepository) : AutoCloseable {
    private val loomDispatcher = Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + loomDispatcher)

    suspend fun calculateBatchValue(query: ProductBatchQuery, defaultPrice: BigDecimal): PricingSummary =
        coroutineScope {
            require(defaultPrice.signum() >= 0) { "Default price must not be negative" }
            val prices = query.productIds().map { id ->
                async(loomDispatcher) {
                    repository.findBasePrice(id) ?: defaultPrice
                }
            }.awaitAll()
            val sum = prices.fold(BigDecimal.ZERO, BigDecimal::add)
            PricingSummary(prices.size, sum, listOf(query.categoryFilter()))
        }

    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun calculateBatchValueAsync(
        productIds: List<Long>,
        defaultPrice: BigDecimal = BigDecimal.TEN,
    ): CompletableFuture<PricingSummary> {
        // The facade does not accept a category; ALL denotes an unfiltered batch.
        val query = ProductBatchQuery(productIds, "ALL")
        require(defaultPrice.signum() >= 0) { "Default price must not be negative" }
        return scope.future { calculateBatchValue(query, defaultPrice) }
    }

    override fun close() {
        scope.cancel()
        loomDispatcher.close()
    }

    companion object {
        /** Static Java entry point, in addition to the instance overloads. */
        @JvmStatic
        @JvmOverloads
        @Throws(IllegalArgumentException::class)
        fun calculateBatchValueAsync(
            repository: JavaProductRepository,
            productIds: List<Long>,
            defaultPrice: BigDecimal = BigDecimal.TEN,
        ): CompletableFuture<PricingSummary> {
            val processor = ProductCatalogOptimizer(repository)
            return try {
                processor.calculateBatchValueAsync(productIds, defaultPrice)
                    .whenComplete { _, _ -> processor.close() }
            } catch (e: Throwable) {
                processor.close()
                throw e
            }
        }
    }
}
