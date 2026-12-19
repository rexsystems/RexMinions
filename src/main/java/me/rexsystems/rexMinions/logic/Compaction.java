package me.rexsystems.rexMinions.logic;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure planning for the compactor upgrade: how many of each input are turned into how many outputs.
 */
public final class Compaction {

    private Compaction() {
    }

    public record Recipe<K>(K output, int ratio) {
        public Recipe {
            if (ratio < 2) {
                throw new IllegalArgumentException("ratio has to be at least 2");
            }
        }
    }

    public record Step<K>(K input, int used, K output, int made) {
    }

    public static <K> Map<K, Step<K>> plan(Map<K, Integer> counts, Map<K, Recipe<K>> recipes) {
        Map<K, Step<K>> steps = new LinkedHashMap<>();
        if (counts == null || recipes == null) {
            return steps;
        }
        for (Map.Entry<K, Integer> entry : counts.entrySet()) {
            Recipe<K> recipe = recipes.get(entry.getKey());
            int have = entry.getValue() == null ? 0 : entry.getValue();
            if (recipe == null || have < recipe.ratio()) {
                continue;
            }
            int made = have / recipe.ratio();
            steps.put(entry.getKey(), new Step<>(entry.getKey(), made * recipe.ratio(), recipe.output(), made));
        }
        return steps;
    }
}
