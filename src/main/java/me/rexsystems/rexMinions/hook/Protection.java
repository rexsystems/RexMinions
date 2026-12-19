package me.rexsystems.rexMinions.hook;

import org.bukkit.Location;

import java.util.UUID;
import java.util.logging.Logger;

/** WorldGuard regions plus skyblock islands. Both have to allow an action. */
public final class Protection {

    private final WorldGuardBridge regions;
    private final IslandBridge islands;

    private Protection(WorldGuardBridge regions, IslandBridge islands) {
        this.regions = regions;
        this.islands = islands;
    }

    public static Protection create(Logger logger) {
        return new Protection(WorldGuardBridge.create(logger), IslandBridge.create(logger));
    }

    public boolean allows(UUID owner, Location location) {
        return regions.allows(owner, location) && islands.allows(owner, location);
    }
}
