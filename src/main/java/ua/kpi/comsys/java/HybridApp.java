package ua.kpi.comsys.java;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductRepositoryExtensionsKt;

public final class HybridApp {
    private HybridApp() {}

    public static void main(String[] args) {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");
        var repository = new JavaProductRepository();
        String badge = ProductRepositoryExtensionsKt.storeHeader(repository);
        System.out.println("Extension Result: " + badge);

        try (var service = new ProductCatalogOptimizer(repository)) {
            CompletableFuture<PricingSummary> future =
                    service.calculateBatchValueAsync(List.of(101L, 102L, 999L));
            System.out.println("Processed result: " + future.join());
        }
    }
}
