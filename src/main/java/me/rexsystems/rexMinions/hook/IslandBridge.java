package me.rexsystems.rexMinions.hook;

import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

/**
 * Skyblock island checks through reflection, so RexMinions needs neither plugin to build or run.
 * Inside an island only members may place minions, and a minion only works on blocks of
 * islands its owner belongs to. Outside every island the check passes.
 */
public final class IslandBridge {

    private interface Check {
        boolean allows(UUID player, Location location) throws Exception;
    }

    private final Logger logger;
    private final Check check;
    private final String name;
    private final AtomicBoolean failed = new AtomicBoolean();

    private IslandBridge(Logger logger, Check check, String name) {
        this.logger = logger;
        this.check = check;
        this.name = name;
    }

    public static IslandBridge create(Logger logger) {
        try {
            if (Bukkit.getPluginManager().getPlugin("SuperiorSkyblock2") != null) {
                IslandBridge bridge = new IslandBridge(logger, superior(), "SuperiorSkyblock2");
                logger.info("Hooked into SuperiorSkyblock2 islands.");
                return bridge;
            }
            if (Bukkit.getPluginManager().getPlugin("BentoBox") != null) {
                IslandBridge bridge = new IslandBridge(logger, bentoBox(), "BentoBox");
                logger.info("Hooked into BentoBox islands.");
                return bridge;
            }
        } catch (Throwable failure) {
            logger.warning("Island hook failed to load. Minions will work without island checks. " + failure.getMessage());
        }
        return new IslandBridge(logger, null, "none");
    }

    private static Check superior() throws Exception {
        Class<?> api = Class.forName("com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI");
        Method islandAt = api.getMethod("getIslandAt", Location.class);
        Method playerOf = api.getMethod("getPlayer", UUID.class);
        return (player, location) -> {
            Object island = islandAt.invoke(null, location);
            if (island == null) {
                return true;
            }
            Object superiorPlayer = playerOf.invoke(null, player);
            Method isMember = find(island.getClass(), "isMember");
            if (isMember != null && Boolean.TRUE.equals(isMember.invoke(island, superiorPlayer))) {
                return true;
            }
            Method isCoop = find(island.getClass(), "isCoop");
            return isCoop != null && Boolean.TRUE.equals(isCoop.invoke(island, superiorPlayer));
        };
    }

    private static Check bentoBox() throws Exception {
        Class<?> main = Class.forName("world.bentobox.bentobox.BentoBox");
        Object instance = main.getMethod("getInstance").invoke(null);
        Object manager = main.getMethod("getIslands").invoke(instance);
        Method islandAt = manager.getClass().getMethod("getIslandAt", Location.class);
        return (player, location) -> {
            Object result = islandAt.invoke(manager, location);
            if (!(result instanceof Optional<?> optional) || optional.isEmpty()) {
                return true;
            }
            Object island = optional.get();
            Object members = island.getClass().getMethod("getMemberSet").invoke(island);
            return members instanceof Collection<?> set && set.contains(player);
        };
    }

    private static Method find(Class<?> type, String name) {
        for (Method method : type.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == 1) {
                return method;
            }
        }
        return null;
    }

    public boolean active() {
        return check != null;
    }

    public String name() {
        return name;
    }

    public boolean allows(UUID player, Location location) {
        if (check == null || player == null || location == null) {
            return true;
        }
        try {
            return check.allows(player, location);
        } catch (Throwable failure) {
            if (failed.compareAndSet(false, true)) {
                logger.warning(name + " island check failed. Minions keep working without it. " + failure.getMessage());
            }
            return true;
        }
    }
}
