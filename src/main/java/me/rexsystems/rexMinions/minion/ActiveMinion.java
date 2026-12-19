package me.rexsystems.rexMinions.minion;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexMinions.logic.MinionStatus;
import me.rexsystems.rexMinions.logic.UpgradeSet;
import me.rexsystems.rexMinions.storage.ItemCodec;
import me.rexsystems.rexMinions.storage.MinionDatabase;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ActiveMinion {

    private final UUID id;
    private final UUID owner;
    private final String type;
    private int level;
    private final String world;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private ItemStack tool;
    private final List<ItemStack> storage = new ArrayList<>();
    private String linkWorld;
    private Integer linkX;
    private Integer linkY;
    private Integer linkZ;
    private double balance;
    private int cursor;
    private String skin;
    private final Set<String> upgrades = new LinkedHashSet<>();
    private ItemStack fuel;
    private long fuelLeft;
    private double fuelSpeed;
    private long statActions;
    private long statItems;
    private double statEarned;
    private final long placedAt;

    private int viewers;
    private boolean removed;
    private ScheduledTask task;
    private Entity entity;
    private MinionStatus status = MinionStatus.IDLE;
    private String shownName;
    private boolean dirty;
    private org.bukkit.block.Block waterSpot;

    public ActiveMinion(MinionDatabase.StoredMinion row) {
        this.id = row.id();
        this.owner = row.owner();
        this.type = row.type();
        this.level = Math.max(1, row.level());
        this.world = row.world();
        this.x = row.x();
        this.y = row.y();
        this.z = row.z();
        this.yaw = row.yaw();
        this.tool = ItemCodec.decodeOne(row.tool());
        this.storage.addAll(ItemCodec.decode(row.storage()));
        this.linkWorld = row.linkWorld();
        this.linkX = row.linkX();
        this.linkY = row.linkY();
        this.linkZ = row.linkZ();
        this.balance = row.balance();
        this.cursor = Math.max(0, row.cursor());
        this.skin = row.skin() == null ? "" : row.skin();
        this.upgrades.addAll(UpgradeSet.parse(row.upgrades()));
        this.fuel = ItemCodec.decodeOne(row.fuel());
        this.fuelLeft = Math.max(0, row.fuelLeft());
        this.fuelSpeed = row.fuelSpeed() <= 0 ? 1.0 : row.fuelSpeed();
        this.statActions = Math.max(0, row.statActions());
        this.statItems = Math.max(0, row.statItems());
        this.statEarned = Math.max(0, row.statEarned());
        this.placedAt = row.placedAt() > 0 ? row.placedAt() : System.currentTimeMillis();
    }

    public synchronized UUID id() {
        return id;
    }

    public synchronized UUID owner() {
        return owner;
    }

    public synchronized String typeId() {
        return type;
    }

    public synchronized int level() {
        return level;
    }

    public synchronized void setLevel(int level) {
        this.level = Math.max(1, level);
        dirty = true;
    }

    public synchronized boolean removed() {
        return removed;
    }

    public synchronized boolean paused() {
        return removed || viewers > 0;
    }

    private UUID viewer;

    public synchronized void pause() {
        viewers = 1;
    }

    public synchronized void pause(UUID who) {
        viewers = 1;
        viewer = who;
    }

    public synchronized void resume() {
        viewers = 0;
        viewer = null;
    }

    /** Another player has this minion's menu open. */
    public synchronized boolean inUseBy(UUID other) {
        return viewer != null && !viewer.equals(other);
    }

    public synchronized void markRemoved() {
        this.removed = true;
        this.entity = null;
        cancelTask();
    }

    public synchronized String worldName() {
        return world;
    }

    public synchronized int blockX() {
        return (int) Math.floor(x);
    }

    public synchronized int blockY() {
        return (int) Math.floor(y);
    }

    public synchronized int blockZ() {
        return (int) Math.floor(z);
    }

    public synchronized Location location() {
        World loaded = Bukkit.getWorld(world);
        if (loaded == null) {
            return null;
        }
        return new Location(loaded, x, y, z, yaw, 0);
    }

    public synchronized boolean chunkLoaded() {
        World loaded = Bukkit.getWorld(world);
        if (loaded == null) {
            return false;
        }
        return loaded.isChunkLoaded(blockX() >> 4, blockZ() >> 4);
    }

    public synchronized ItemStack tool() {
        return tool == null ? null : tool.clone();
    }

    public synchronized void setTool(ItemStack tool) {
        this.tool = tool == null || tool.getType().isAir() ? null : tool.clone();
        dirty = true;
    }

    public synchronized ItemStack fuel() {
        return fuel == null ? null : fuel.clone();
    }

    public synchronized void setFuel(ItemStack fuel) {
        this.fuel = fuel == null || fuel.getType().isAir() || fuel.getAmount() <= 0 ? null : fuel.clone();
        dirty = true;
    }

    public synchronized long fuelLeft() {
        return fuelLeft;
    }

    public synchronized double fuelSpeed() {
        return fuelLeft > 0 ? fuelSpeed : 1.0;
    }

    public synchronized void setBurning(long millis, double speed) {
        this.fuelLeft = Math.max(0, millis);
        this.fuelSpeed = speed <= 0 ? 1.0 : speed;
        dirty = true;
    }

    public synchronized List<ItemStack> storage() {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack item : storage) {
            if (item != null && !item.getType().isAir()) {
                copy.add(item.clone());
            }
        }
        return copy;
    }

    public synchronized void setStorage(List<ItemStack> items) {
        storage.clear();
        dirty = true;
        if (items == null) {
            return;
        }
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                storage.add(item.clone());
            }
        }
    }

    public synchronized int storageSlotsUsed() {
        return storage.size();
    }

    public synchronized boolean storageFull(int slots) {
        if (storage.size() < slots) {
            return false;
        }
        for (ItemStack item : storage) {
            if (item.getAmount() < item.getMaxStackSize()) {
                return false;
            }
        }
        return true;
    }

    public synchronized Location link() {
        if (linkWorld == null || linkX == null || linkY == null || linkZ == null) {
            return null;
        }
        World loaded = Bukkit.getWorld(linkWorld);
        if (loaded == null) {
            return null;
        }
        return new Location(loaded, linkX, linkY, linkZ);
    }

    public synchronized boolean linked() {
        return linkWorld != null && linkX != null;
    }

    public synchronized void setLink(Location location) {
        dirty = true;
        if (location == null || location.getWorld() == null) {
            linkWorld = null;
            linkX = null;
            linkY = null;
            linkZ = null;
            return;
        }
        linkWorld = location.getWorld().getName();
        linkX = location.getBlockX();
        linkY = location.getBlockY();
        linkZ = location.getBlockZ();
    }

    public synchronized double balance() {
        return balance;
    }

    public synchronized void addBalance(double amount) {
        this.balance = Math.max(0, this.balance + amount);
        dirty = true;
    }

    /** Takes up to {@code max} from the balance and returns what was taken. */
    public synchronized double takeBalance(double max) {
        double taken = Math.max(0, Math.min(balance, max));
        balance -= taken;
        dirty = true;
        return taken;
    }

    public synchronized int cursor() {
        return cursor;
    }

    public synchronized void setCursor(int cursor) {
        this.cursor = Math.max(0, cursor);
    }

    public synchronized String skin() {
        return skin;
    }

    public synchronized void setSkin(String skin) {
        this.skin = skin == null ? "" : skin;
        this.shownName = null;
        dirty = true;
    }

    public synchronized boolean hasUpgrade(String upgrade) {
        return upgrades.contains(UpgradeSet.clean(upgrade));
    }

    public synchronized void addUpgrade(String upgrade) {
        String clean = UpgradeSet.clean(upgrade);
        if (!clean.isEmpty()) {
            upgrades.add(clean);
            dirty = true;
        }
    }

    public synchronized Set<String> upgrades() {
        return Set.copyOf(upgrades);
    }

    public synchronized void recordWork(int actions, int items, double earned) {
        statActions += Math.max(0, actions);
        statItems += Math.max(0, items);
        statEarned += Math.max(0, earned);
        if (actions > 0 || items > 0 || earned > 0) {
            dirty = true;
        }
    }

    public synchronized long statActions() {
        return statActions;
    }

    public synchronized long statItems() {
        return statItems;
    }

    public synchronized double statEarned() {
        return statEarned;
    }

    public synchronized long placedAt() {
        return placedAt;
    }

    public synchronized org.bukkit.block.Block waterSpot() {
        return waterSpot;
    }

    public synchronized void setWaterSpot(org.bukkit.block.Block block) {
        this.waterSpot = block;
    }

    public synchronized Entity cachedEntity() {
        return entity != null && entity.isValid() ? entity : null;
    }

    public synchronized void cacheEntity(Entity entity) {
        this.entity = entity;
    }

    public synchronized MinionStatus status() {
        return status;
    }

    public synchronized void setStatus(MinionStatus status) {
        this.status = status == null ? MinionStatus.IDLE : status;
    }

    /** True when the name above the minion has to be redrawn. */
    public synchronized boolean nameChanged(String name) {
        if (name.equals(shownName)) {
            return false;
        }
        shownName = name;
        return true;
    }

    public synchronized void forgetName() {
        shownName = null;
    }

    public synchronized boolean takeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    public synchronized void markDirty() {
        dirty = true;
    }

    public synchronized void bindTask(ScheduledTask task) {
        cancelTask();
        this.task = task;
    }

    public synchronized void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public static MinionDatabase.StoredMinion fresh(UUID id, String type, int level, Location at, UUID owner) {
        return new MinionDatabase.StoredMinion(
                id, type, Math.max(1, level),
                at.getWorld().getName(), at.getX(), at.getY(), at.getZ(), at.getYaw(),
                owner, "", "", null, null, null, null, 0, 0,
                "", "", null, 0, 1.0, 0, 0, 0, System.currentTimeMillis()
        );
    }

    public synchronized MinionDatabase.StoredMinion snapshot() {
        return new MinionDatabase.StoredMinion(
                id, type, level, world, x, y, z, yaw, owner,
                ItemCodec.encode(tool),
                ItemCodec.encode(storage),
                linkWorld, linkX, linkY, linkZ,
                balance, cursor,
                skin,
                UpgradeSet.write(upgrades),
                ItemCodec.encode(fuel),
                fuelLeft, fuelSpeed,
                statActions, statItems, statEarned,
                placedAt
        );
    }
}
