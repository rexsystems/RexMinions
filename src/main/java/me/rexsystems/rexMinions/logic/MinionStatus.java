package me.rexsystems.rexMinions.logic;

/** What a minion shows above its head. The first matching problem wins. */
public enum MinionStatus {
    WORKING,
    IDLE,
    STORAGE_FULL,
    NO_FUEL,
    NEEDS_TOOL,
    NO_PLAYER_NEARBY,
    PAUSED;

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
    }

    public static MinionStatus decide(boolean paused, boolean playerNearby, boolean needsTool, boolean noFuel,
                                      boolean storageFull, boolean didWork) {
        if (paused) {
            return PAUSED;
        }
        if (!playerNearby) {
            return NO_PLAYER_NEARBY;
        }
        if (needsTool) {
            return NEEDS_TOOL;
        }
        if (noFuel) {
            return NO_FUEL;
        }
        if (storageFull) {
            return STORAGE_FULL;
        }
        return didWork ? WORKING : IDLE;
    }
}
