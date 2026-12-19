package me.rexsystems.rexMinions.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class LevelTable {

    public static final int RANGE_CAP = 32;

    /**
     * One row of a type's level table.
     *
     * @param storage slots of the minion's own storage at this level. 0 means settings.storage-size.
     * @param cost    price to upgrade a minion to this level from the GUI. 0 means free, below 0 means locked.
     * @param multiplier sell price multiplier, used by the seller. 1 means full price.
     */
    public record Level(int level, int speedTicks, int range, int storage, double cost, double multiplier) {
        public Level {
            if (level < 1) {
                level = 1;
            }
            if (speedTicks < 1) {
                speedTicks = 1;
            }
            range = capRange(range);
            storage = storage <= 0 ? 0 : Math.max(9, Math.min(54, (storage / 9) * 9));
            if (multiplier <= 0 || Double.isNaN(multiplier) || Double.isInfinite(multiplier)) {
                multiplier = 1.0;
            }
        }

        public Level(int level, int speedTicks, int range, int storage, double cost) {
            this(level, speedTicks, range, storage, cost, 1.0);
        }

        public Level(int level, int speedTicks, int range) {
            this(level, speedTicks, range, 0, 0, 1.0);
        }
    }

    private final List<Level> levels;

    private LevelTable(List<Level> levels) {
        this.levels = levels;
    }

    public static LevelTable of(List<Level> levels) {
        List<Level> copy = new ArrayList<>();
        if (levels != null) {
            copy.addAll(levels);
        }
        copy.sort(Comparator.comparingInt(Level::level));
        return new LevelTable(List.copyOf(copy));
    }

    public Level lookup(int level) {
        if (levels.isEmpty()) {
            return new Level(Math.max(1, level), 100, 3);
        }
        Level lowerOrExact = null;
        for (Level candidate : levels) {
            if (candidate.level() <= level) {
                lowerOrExact = candidate;
            }
        }
        if (lowerOrExact != null) {
            return lowerOrExact;
        }
        return levels.getFirst();
    }

    /** The highest level listed in the table, or 1 when the table is empty. */
    public int maxLevel() {
        return levels.isEmpty() ? 1 : levels.getLast().level();
    }

    /** The row a minion at {@code current} upgrades into, or null when it is at the top or the next level is locked. */
    public Level next(int current) {
        for (Level candidate : levels) {
            if (candidate.level() > current) {
                return candidate.cost() < 0 ? null : candidate;
            }
        }
        return null;
    }

    public List<Level> rows() {
        return levels;
    }

    public static int capRange(int range) {
        if (range < 1) {
            return 1;
        }
        return Math.min(range, RANGE_CAP);
    }

    public static int period(int speedTicks, int efficiencyLevel, int ticksPerLevel, int minimum) {
        int reduced = speedTicks - Math.max(0, efficiencyLevel) * Math.max(0, ticksPerLevel);
        int floor = Math.max(1, minimum);
        return Math.max(floor, reduced);
    }

    /** Divides a period by a speed multiplier (fuel, boosts). Never below {@code minimum}. */
    public static int boosted(int period, double multiplier, int minimum) {
        double safe = multiplier <= 0 || Double.isNaN(multiplier) ? 1.0 : multiplier;
        int value = (int) Math.round(period / safe);
        return Math.max(Math.max(1, minimum), value);
    }
}
