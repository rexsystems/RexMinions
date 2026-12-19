package me.rexsystems.rexMinions.logic;

import java.util.List;
import java.util.function.ToDoubleFunction;

/** Weighted random pick, used by the fisher loot table. */
public final class WeightedPick {

    private WeightedPick() {
    }

    public static <T> T pick(List<T> entries, ToDoubleFunction<T> weight, double roll) {
        if (entries == null || entries.isEmpty()) {
            return null;
        }
        double total = 0;
        for (T entry : entries) {
            total += Math.max(0, weight.applyAsDouble(entry));
        }
        if (total <= 0) {
            return null;
        }
        double target = Math.max(0, Math.min(0.999999999, roll)) * total;
        double running = 0;
        for (T entry : entries) {
            running += Math.max(0, weight.applyAsDouble(entry));
            if (target < running) {
                return entry;
            }
        }
        return entries.getLast();
    }
}
