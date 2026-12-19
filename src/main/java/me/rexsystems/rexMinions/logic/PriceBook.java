package me.rexsystems.rexMinions.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Prices from several sources. The first source with a price above 0 wins. */
public final class PriceBook<K> {

    private final List<Map<K, Double>> sources;

    public PriceBook(List<Map<K, Double>> sources) {
        this.sources = new ArrayList<>();
        if (sources != null) {
            for (Map<K, Double> source : sources) {
                if (source != null) {
                    this.sources.add(Map.copyOf(source));
                }
            }
        }
    }

    public double price(K key) {
        if (key == null) {
            return 0;
        }
        for (Map<K, Double> source : sources) {
            Double value = source.get(key);
            if (value != null && value > 0 && !value.isNaN() && !value.isInfinite()) {
                return value;
            }
        }
        return 0;
    }

    public double multiplied(K key, double multiplier) {
        double base = price(key);
        if (base <= 0 || multiplier <= 0) {
            return 0;
        }
        return base * multiplier;
    }
}
