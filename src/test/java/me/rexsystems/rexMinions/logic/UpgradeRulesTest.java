package me.rexsystems.rexMinions.logic;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpgradeRulesTest {

    private static LevelTable tenLevels() {
        return LevelTable.of(List.of(
                new LevelTable.Level(3, 48, 3, 18, 5000),
                new LevelTable.Level(1, 60, 2, 9, 0),
                new LevelTable.Level(2, 54, 2, 9, 2500)
        ));
    }

    @Test
    void nextLevelIsTheFollowingRow() {
        LevelTable table = tenLevels();
        assertEquals(2, table.next(1).level());
        assertEquals(2500, table.next(1).cost());
        assertEquals(3, table.next(2).level());
        assertNull(table.next(3));
        assertEquals(3, table.maxLevel());
    }

    @Test
    void lockedLevelCannotBeBought() {
        LevelTable table = LevelTable.of(List.of(
                new LevelTable.Level(1, 60, 2, 9, 0),
                new LevelTable.Level(2, 50, 3, 9, -1)
        ));
        assertNull(table.next(1));
    }

    @Test
    void oldThreeFieldLevelsStillWork() {
        LevelTable.Level old = new LevelTable.Level(1, 80, 4);
        assertEquals(0, old.storage());
        assertEquals(0, old.cost());
        assertEquals(1.0, old.multiplier());
    }

    @Test
    void storageIsRoundedToRows() {
        assertEquals(9, new LevelTable.Level(1, 10, 1, 3, 0).storage());
        assertEquals(18, new LevelTable.Level(1, 10, 1, 20, 0).storage());
        assertEquals(54, new LevelTable.Level(1, 10, 1, 99, 0).storage());
        assertEquals(0, new LevelTable.Level(1, 10, 1, 0, 0).storage());
    }

    @Test
    void boostDividesThePeriod() {
        assertEquals(50, LevelTable.boosted(100, 2.0, 10));
        assertEquals(10, LevelTable.boosted(15, 4.0, 10));
        assertEquals(100, LevelTable.boosted(100, 0, 10));
        assertEquals(100, LevelTable.boosted(100, Double.NaN, 10));
    }

    @Test
    void fuelBurnsDown() {
        FuelMath.Burn burn = FuelMath.burn(5000, 1000);
        assertEquals(4000, burn.remainingMillis());
        assertFalse(burn.needsNext());
        FuelMath.Burn out = FuelMath.burn(500, 1000);
        assertEquals(0, out.remainingMillis());
        assertTrue(out.needsNext());
        assertEquals(3000, FuelMath.ticksToMillis(60));
        assertEquals("5m 0s", FuelMath.format(300_000));
        assertEquals("1h 30m", FuelMath.format(5_400_000));
        assertEquals("9s", FuelMath.format(9_999));
    }

    @Test
    void upgradeIdsRoundTrip() {
        Set<String> parsed = UpgradeSet.parse(" Auto-Smelt, compactor,,bad id!,auto-smelt ");
        assertEquals(List.of("auto-smelt", "compactor", "badid"), List.copyOf(parsed));
        assertEquals("auto-smelt,compactor,badid", UpgradeSet.write(parsed));
        assertTrue(UpgradeSet.parse(null).isEmpty());
        assertEquals("", UpgradeSet.write(List.of()));
    }

    @Test
    void statusPicksTheFirstProblem() {
        assertEquals(MinionStatus.PAUSED, MinionStatus.decide(true, false, true, true, true, true));
        assertEquals(MinionStatus.NO_PLAYER_NEARBY, MinionStatus.decide(false, false, true, true, true, true));
        assertEquals(MinionStatus.NEEDS_TOOL, MinionStatus.decide(false, true, true, true, true, true));
        assertEquals(MinionStatus.NO_FUEL, MinionStatus.decide(false, true, false, true, true, true));
        assertEquals(MinionStatus.STORAGE_FULL, MinionStatus.decide(false, true, false, false, true, true));
        assertEquals(MinionStatus.WORKING, MinionStatus.decide(false, true, false, false, false, true));
        assertEquals(MinionStatus.IDLE, MinionStatus.decide(false, true, false, false, false, false));
        assertEquals("storage-full", MinionStatus.STORAGE_FULL.key());
    }

    @Test
    void compactionUsesWholeSets() {
        Map<String, Compaction.Recipe<String>> recipes = Map.of(
                "ingot", new Compaction.Recipe<>("block", 9),
                "quartz", new Compaction.Recipe<>("quartz_block", 4)
        );
        Map<String, Integer> counts = new HashMap<>();
        counts.put("ingot", 20);
        counts.put("quartz", 3);
        counts.put("dirt", 64);
        Map<String, Compaction.Step<String>> plan = Compaction.plan(counts, recipes);
        assertEquals(1, plan.size());
        Compaction.Step<String> step = plan.get("ingot");
        assertEquals(18, step.used());
        assertEquals(2, step.made());
        assertEquals("block", step.output());
        assertThrows(IllegalArgumentException.class, () -> new Compaction.Recipe<>("x", 1));
    }

    @Test
    void firstPriceSourceWins() {
        PriceBook<String> book = new PriceBook<>(List.of(
                Map.of("cobble", 0.5, "bad", -2.0),
                Map.of("cobble", 9.0, "diamond", 40.0, "bad", 3.0)
        ));
        assertEquals(0.5, book.price("cobble"));
        assertEquals(40.0, book.price("diamond"));
        assertEquals(3.0, book.price("bad"));
        assertEquals(0, book.price("dirt"));
        assertEquals(0, book.price(null));
        assertEquals(20.0, book.multiplied("diamond", 0.5));
        assertEquals(0, book.multiplied("diamond", 0));
    }

    @Test
    void weightedPickFollowsWeights() {
        record Entry(String name, double weight) {
        }
        List<Entry> entries = List.of(new Entry("cod", 60), new Entry("salmon", 30), new Entry("treasure", 10));
        assertEquals("cod", WeightedPick.pick(entries, Entry::weight, 0.0).name());
        assertEquals("cod", WeightedPick.pick(entries, Entry::weight, 0.59).name());
        assertEquals("salmon", WeightedPick.pick(entries, Entry::weight, 0.61).name());
        assertEquals("treasure", WeightedPick.pick(entries, Entry::weight, 0.95).name());
        assertEquals("treasure", WeightedPick.pick(entries, Entry::weight, 1.0).name());
        assertNull(WeightedPick.pick(List.<Entry>of(), Entry::weight, 0.5));
        assertNull(WeightedPick.pick(List.of(new Entry("none", 0)), Entry::weight, 0.5));
        Entry only = new Entry("only", 1);
        assertSame(only, WeightedPick.pick(List.of(new Entry("zero", 0), only), Entry::weight, 0.3));
    }
}
