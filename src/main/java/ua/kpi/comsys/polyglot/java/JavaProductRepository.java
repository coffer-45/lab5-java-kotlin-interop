package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

public class JavaProductRepository {
    private final Map<Long, BigDecimal> prices = Map.of(
            101L, new BigDecimal("49.99"),
            102L, new BigDecimal("129.50"),
            103L, new BigDecimal("249.00"),
            104L, new BigDecimal("15.75"));

    /** Simulates a blocking database lookup; unknown product IDs return null. */
    public @Nullable BigDecimal findBasePrice(long productId) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(150, 251));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Product lookup interrupted", e);
        }
        return prices.get(productId);
    }

    public String getStoreLocation() {
        return "KPI-COMSYS-MAIN";
    }
}
