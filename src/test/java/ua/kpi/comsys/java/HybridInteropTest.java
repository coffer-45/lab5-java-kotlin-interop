package ua.kpi.comsys.java;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.ProductBatchQuery;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductRepositoryExtensionsKt;

class HybridInteropTest {
    @Test
    @Timeout(10)
    void javaCanCallExtensionAndInstanceAndStaticFacadesWithoutCompanion() {
        var repository = new JavaProductRepository();
        assertEquals("<< STORE: KPI-COMSYS-MAIN >>",
                ProductRepositoryExtensionsKt.storeHeader(repository));

        try (var service = new ProductCatalogOptimizer(repository)) {
            var summary = service.calculateBatchValueAsync(List.of(101L, 102L, 999L)).join();
            assertEquals(3, summary.processedCount());
            assertEquals(0, new BigDecimal("189.49").compareTo(summary.totalCatalogValue()));
            assertEquals(List.of("ALL"), summary.categories());
            assertThrows(IllegalArgumentException.class,
                    () -> service.calculateBatchValueAsync(List.of(101L), new BigDecimal("-1")));
        }

        var other = ProductCatalogOptimizer.calculateBatchValueAsync(
                repository, List.of(101L, 999L), new BigDecimal("7.00")).join();
        assertEquals(0, new BigDecimal("56.99").compareTo(other.totalCatalogValue()));
        assertEquals(1, ProductCatalogOptimizer.calculateBatchValueAsync(repository, List.of(101L))
                .join().processedCount());
    }

    @Test
    @Timeout(5)
    void virtualThreadsStartLookupsInParallelAndPreserveDuplicates() {
        var started = new CountDownLatch(4);
        var repository = new JavaProductRepository() {
            @Override
            public BigDecimal findBasePrice(long id) {
                started.countDown();
                try {
                    if (!started.await(2, TimeUnit.SECONDS)) throw new IllegalStateException("Not parallel");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
                return BigDecimal.ONE;
            }
        };
        try (var service = new ProductCatalogOptimizer(repository)) {
            var summary = service.calculateBatchValueAsync(List.of(101L, 101L, 102L, 103L)).join();
            assertEquals(4, summary.processedCount());
            assertEquals(0, new BigDecimal("4").compareTo(summary.totalCatalogValue()));
        }
    }

    @Test
    void recordValidationAndImmutability() {
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(null, "ALL"));
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(List.of(1L), null));
        assertThrows(NullPointerException.class,
                () -> new ProductBatchQuery(Arrays.asList(1L, null), "ALL"));
        var ids = new ArrayList<>(List.of(101L));
        var query = new ProductBatchQuery(ids, "ALL");
        ids.add(102L);
        assertEquals(List.of(101L), query.productIds());
        assertThrows(UnsupportedOperationException.class, () -> query.productIds().add(103L));
    }
}
