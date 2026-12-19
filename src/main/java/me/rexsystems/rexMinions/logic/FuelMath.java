package me.rexsystems.rexMinions.logic;

/**
 * Fuel bookkeeping. A minion burns one fuel item at a time. Each item lasts a number of
 * seconds of work and gives a speed multiplier while it burns.
 */
public final class FuelMath {

    private FuelMath() {
    }

    /** Burn state after {@code elapsedMillis} of work. */
    public record Burn(long remainingMillis, boolean needsNext) {
    }

    public static Burn burn(long remainingMillis, long elapsedMillis) {
        long left = Math.max(0, remainingMillis) - Math.max(0, elapsedMillis);
        if (left <= 0) {
            return new Burn(0, true);
        }
        return new Burn(left, false);
    }

    /** Ticks are 50 ms. */
    public static long ticksToMillis(long ticks) {
        return Math.max(0, ticks) * 50L;
    }

    public static String format(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m " + secs + "s";
        }
        return secs + "s";
    }
}
