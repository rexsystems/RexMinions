package me.rexsystems.rexMinions.minion;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.action.MinionActions;
import me.rexsystems.rexMinions.action.Processing;
import me.rexsystems.rexMinions.action.Stores;
import me.rexsystems.rexMinions.action.ToolWear;
import me.rexsystems.rexMinions.config.FuelList;
import me.rexsystems.rexMinions.config.GearSpec;
import me.rexsystems.rexMinions.config.MinionType;
import me.rexsystems.rexMinions.config.SkinList;
import me.rexsystems.rexMinions.config.UpgradeList;
import me.rexsystems.rexMinions.logic.ActionBudget;
import me.rexsystems.rexMinions.logic.FuelMath;
import me.rexsystems.rexMinions.logic.LevelTable;
import me.rexsystems.rexMinions.logic.LimitPermissions;
import me.rexsystems.rexMinions.logic.MinionStatus;
import me.rexsystems.rexMinions.logic.PickupOrder;
import me.rexsystems.rexMinions.storage.MinionDatabase;
import me.rexsystems.rexMinions.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.EulerAngle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class MinionService {

    public enum PlaceResult {
        PLACED,
        LIMIT,
        CHUNK_LIMIT,
        TYPE_PERMISSION,
        DISABLED_WORLD,
        DENIED_REGION,
        NO_SPACE,
        DISABLED,
        UNKNOWN_TYPE,
        NOT_LOADED
    }

    public enum PickupResult {
        GIVEN,
        DROPPED,
        FAILED
    }

    public enum BuyResult {
        DONE,
        NO_MONEY,
        MAX,
        NO_PERMISSION,
        ALREADY,
        DISABLED
    }

    private static final EulerAngle ARM_REST = new EulerAngle(Math.toRadians(-10), 0, Math.toRadians(10));
    private static final EulerAngle ARM_SWING = new EulerAngle(Math.toRadians(-95), 0, Math.toRadians(10));

    private final RexMinions plugin;
    private final MinionActions actions;
    private final Map<UUID, ActiveMinion> minions = new ConcurrentHashMap<>();
    private final Map<UUID, Long> useTick = new HashMap<>();
    private final Object placeLock = new Object();
    private final AtomicInteger ticking = new AtomicInteger();
    private volatile boolean running = true;
    private ScheduledTask saver;

    public MinionService(RexMinions plugin) {
        this.plugin = plugin;
        this.actions = new MinionActions(plugin);
    }

    public void load() {
        for (MinionDatabase.StoredMinion row : plugin.database().loadAll()) {
            if (row.id() == null || minions.containsKey(row.id())) {
                continue;
            }
            ActiveMinion minion = new ActiveMinion(row);
            minions.put(minion.id(), minion);
            arm(minion);
        }
        long interval = plugin.config().saveIntervalSeconds() * 20L;
        saver = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, task -> saveDirty(), interval, interval);
        plugin.getLogger().info("Loaded " + minions.size() + " minion(s).");
    }

    public void shutdown() {
        running = false;
        if (saver != null) {
            saver.cancel();
        }
        for (ActiveMinion minion : minions.values()) {
            minion.cancelTask();
            plugin.database().save(minion.snapshot());
        }
    }

    /** Hands changed minions to the database writer. Runs on the global scheduler every save interval. */
    public void saveDirty() {
        for (ActiveMinion minion : minions.values()) {
            if (!minion.removed() && minion.takeDirty()) {
                plugin.database().save(minion.snapshot());
            }
        }
    }

    /** Saves one minion right away, for changes a player made (GUI, upgrades). */
    public void saveNow(ActiveMinion minion) {
        if (minion == null || minion.removed()) {
            return;
        }
        minion.takeDirty();
        plugin.database().save(minion.snapshot());
        plugin.database().requestFlush();
    }

    public Collection<ActiveMinion> all() {
        return List.copyOf(minions.values());
    }

    public int tickingNow() {
        return ticking.get();
    }

    public ActiveMinion find(UUID id) {
        if (id == null) {
            return null;
        }
        ActiveMinion minion = minions.get(id);
        if (minion == null || minion.removed()) {
            return null;
        }
        return minion;
    }

    public ActiveMinion find(Entity entity) {
        String raw = plugin.keys().entityId(entity);
        if (raw == null) {
            return null;
        }
        try {
            return find(UUID.fromString(raw));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public int count(UUID owner) {
        int count = 0;
        for (ActiveMinion minion : minions.values()) {
            if (!minion.removed() && owner.equals(minion.owner())) {
                count++;
            }
        }
        return count;
    }

    public int countInChunk(String world, int chunkX, int chunkZ) {
        int count = 0;
        for (ActiveMinion minion : minions.values()) {
            if (!minion.removed() && minion.worldName().equals(world)
                    && (minion.blockX() >> 4) == chunkX && (minion.blockZ() >> 4) == chunkZ) {
                count++;
            }
        }
        return count;
    }

    public int limitOf(Player player) {
        List<String> nodes = new ArrayList<>();
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (info.getValue()) {
                nodes.add(info.getPermission());
            }
        }
        return LimitPermissions.highest(nodes, plugin.config().defaultLimit());
    }

    public boolean canManage(Player player, ActiveMinion minion) {
        return player.getUniqueId().equals(minion.owner()) || player.hasPermission("rexminions.admin");
    }

    public synchronized boolean beginUse(UUID playerId, long tick) {
        Long previous = useTick.get(playerId);
        if (previous != null && previous == tick) {
            return false;
        }
        useTick.put(playerId, tick);
        return true;
    }

    public synchronized void forgetPlayer(UUID playerId) {
        useTick.remove(playerId);
    }

    public int storageSize(ActiveMinion minion) {
        MinionType type = plugin.types().get(minion.typeId());
        int base = plugin.config().storageSize();
        if (type != null) {
            int level = type.levels().lookup(minion.level()).storage();
            if (level > 0) {
                base = level;
            }
        }
        if (minion.hasUpgrade(UpgradeList.SUPER_STORAGE) && plugin.upgrades().active(UpgradeList.SUPER_STORAGE)) {
            base += plugin.upgrades().get(UpgradeList.SUPER_STORAGE).extraSlots();
        }
        return Math.max(9, Math.min(54, (base / 9) * 9));
    }

    public PlaceResult tryPlace(Player player, String typeId, int level, Location location, String upgrades, String skin) {
        if (!running || !plugin.config().enabled()) {
            return PlaceResult.DISABLED;
        }
        MinionType type = plugin.types().get(typeId);
        if (type == null || !type.enabled()) {
            return PlaceResult.UNKNOWN_TYPE;
        }
        if (location == null || location.getWorld() == null || !chunkLoaded(location)) {
            return PlaceResult.NOT_LOADED;
        }
        if (plugin.config().worldDisabled(location.getWorld().getName())) {
            return PlaceResult.DISABLED_WORLD;
        }
        if (plugin.config().typePermissions() && !player.hasPermission("rexminions.type." + type.id())) {
            return PlaceResult.TYPE_PERMISSION;
        }
        Block block = location.getBlock();
        if (!free(block)) {
            return PlaceResult.NO_SPACE;
        }
        if (!plugin.protection().allows(player.getUniqueId(), location)) {
            return PlaceResult.DENIED_REGION;
        }
        int safeLevel = Math.max(1, Math.min(level, Math.max(1, type.levels().maxLevel())));
        synchronized (placeLock) {
            if (count(player.getUniqueId()) >= limitOf(player)) {
                return PlaceResult.LIMIT;
            }
            int chunkLimit = plugin.config().chunkLimit();
            if (chunkLimit > 0 && countInChunk(location.getWorld().getName(), location.getBlockX() >> 4, location.getBlockZ() >> 4) >= chunkLimit) {
                return PlaceResult.CHUNK_LIMIT;
            }
            UUID id = UUID.randomUUID();
            ActiveMinion minion = new ActiveMinion(ActiveMinion.fresh(id, type.id(), safeLevel, location, player.getUniqueId()));
            for (String upgrade : me.rexsystems.rexMinions.logic.UpgradeSet.parse(upgrades)) {
                minion.addUpgrade(upgrade);
            }
            if (skin != null && !skin.isBlank() && plugin.skins().get(skin) != null) {
                minion.setSkin(skin);
            }
            minions.put(id, minion);
            plugin.database().save(minion.snapshot());
            minion.takeDirty();
            arm(minion);
            return PlaceResult.PLACED;
        }
    }

    public PickupResult pickup(Player player, ActiveMinion minion) {
        if (minion == null || minion.removed()) {
            return PickupResult.FAILED;
        }
        ItemStack item = plugin.items().create(minion.typeId(), minion.level(), minion.upgrades(), minion.skin());
        Location dropAt = minion.location();
        boolean room = hasRoom(player, item);
        boolean[] dropped = {false};
        boolean removed = PickupOrder.execute(
                () -> removeEntity(minion),
                () -> {
                    if ("give".equals(PickupOrder.handoff(room))) {
                        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
                        for (ItemStack extra : leftover.values()) {
                            drop(dropAt, extra);
                            dropped[0] = true;
                        }
                    } else {
                        drop(dropAt, item);
                        dropped[0] = true;
                    }
                    giveOrDrop(player, dropAt, minion.tool());
                    giveOrDrop(player, dropAt, minion.fuel());
                    for (ItemStack stored : minion.storage()) {
                        giveOrDrop(player, dropAt, stored);
                    }
                    double balance = minion.takeBalance(Double.MAX_VALUE);
                    if (balance > 0) {
                        double paid = plugin.wallet().pay(player, balance);
                        if (paid < balance) {
                            // Item currency pays whole items only. The rest is lost on pickup, as the GUI says.
                            plugin.getLogger().fine("Pickup paid " + paid + " of " + balance);
                        }
                    }
                    return true;
                }
        );
        if (!removed) {
            return PickupResult.FAILED;
        }
        return dropped[0] ? PickupResult.DROPPED : PickupResult.GIVEN;
    }

    public boolean linkNearest(ActiveMinion minion) {
        Location origin = minion.location();
        if (origin == null || origin.getWorld() == null || !minion.chunkLoaded()) {
            return false;
        }
        int distance = plugin.config().linkDistance();
        World world = origin.getWorld();
        Block best = null;
        int bestScore = Integer.MAX_VALUE;
        int ox = origin.getBlockX();
        int oy = origin.getBlockY();
        int oz = origin.getBlockZ();
        for (int dx = -distance; dx <= distance; dx++) {
            for (int dy = -distance; dy <= distance; dy++) {
                for (int dz = -distance; dz <= distance; dz++) {
                    int score = dx * dx + dy * dy + dz * dz;
                    if (score == 0 || score > distance * distance || score >= bestScore) {
                        continue;
                    }
                    int x = ox + dx;
                    int y = oy + dy;
                    int z = oz + dz;
                    if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                        continue;
                    }
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                        continue;
                    }
                    Block block;
                    try {
                        block = world.getBlockAt(x, y, z);
                    } catch (Throwable ignored) {
                        continue;
                    }
                    if (!Stores.linkable(block.getType())) {
                        continue;
                    }
                    if (!plugin.protection().allows(minion.owner(), block.getLocation())) {
                        continue;
                    }
                    best = block;
                    bestScore = score;
                }
            }
        }
        if (best == null) {
            return false;
        }
        minion.setLink(best.getLocation());
        return true;
    }

    public void unlink(ActiveMinion minion) {
        minion.setLink(null);
    }

    /** Pays a minion's balance. Returns what was paid. */
    public double collectBalance(Player player, ActiveMinion minion) {
        double balance = minion.balance();
        if (balance <= 0) {
            return 0;
        }
        double paid = plugin.wallet().pay(player, balance);
        if (paid > 0) {
            minion.takeBalance(paid);
        }
        return paid;
    }

    public double collectAll(Player player) {
        double total = 0;
        for (ActiveMinion minion : ownedBy(player.getUniqueId())) {
            total += collectBalance(player, minion);
        }
        return total;
    }

    public double balanceOf(UUID owner) {
        double total = 0;
        for (ActiveMinion minion : ownedBy(owner)) {
            total += minion.balance();
        }
        return total;
    }

    public BuyResult levelUp(Player player, ActiveMinion minion) {
        MinionType type = plugin.types().get(minion.typeId());
        if (type == null) {
            return BuyResult.DISABLED;
        }
        LevelTable.Level next = type.levels().next(minion.level());
        if (next == null) {
            return BuyResult.MAX;
        }
        if (!player.hasPermission("rexminions.upgrade")) {
            return BuyResult.NO_PERMISSION;
        }
        if (!plugin.wallet().charge(player, next.cost())) {
            return BuyResult.NO_MONEY;
        }
        minion.setLevel(next.level());
        refresh(minion);
        return BuyResult.DONE;
    }

    public BuyResult buyUpgrade(Player player, ActiveMinion minion, String id) {
        UpgradeList.Upgrade upgrade = plugin.upgrades().get(id);
        if (upgrade == null || !upgrade.enabled()) {
            return BuyResult.DISABLED;
        }
        if (minion.hasUpgrade(id)) {
            return BuyResult.ALREADY;
        }
        if (!upgrade.permission().isBlank() && !player.hasPermission(upgrade.permission())) {
            return BuyResult.NO_PERMISSION;
        }
        if (!plugin.wallet().charge(player, upgrade.cost())) {
            return BuyResult.NO_MONEY;
        }
        minion.addUpgrade(id);
        return BuyResult.DONE;
    }

    public boolean mayUseSkin(Player player, SkinList.Skin skin, ActiveMinion minion) {
        if (!skin.fits(minion.typeId())) {
            return false;
        }
        return skin.permission().isBlank() || player.hasPermission(skin.permission()) || player.hasPermission("rexminions.skin.*");
    }

    public BuyResult setSkin(Player player, ActiveMinion minion, SkinList.Skin skin) {
        if (skin.id().equalsIgnoreCase(minion.skin()) || (skin.id().equals(SkinList.DEFAULT) && minion.skin().isBlank())) {
            return BuyResult.ALREADY;
        }
        if (!mayUseSkin(player, skin, minion)) {
            return BuyResult.NO_PERMISSION;
        }
        if (!plugin.wallet().charge(player, skin.cost())) {
            return BuyResult.NO_MONEY;
        }
        minion.setSkin(skin.id().equals(SkinList.DEFAULT) ? "" : skin.id());
        refresh(minion);
        return BuyResult.DONE;
    }

    public List<ActiveMinion> ownedBy(UUID owner) {
        List<ActiveMinion> list = new ArrayList<>();
        for (ActiveMinion minion : minions.values()) {
            if (!minion.removed() && owner.equals(minion.owner())) {
                list.add(minion);
            }
        }
        list.sort(Comparator.comparing(ActiveMinion::typeId).thenComparing(Comparator.comparingInt(ActiveMinion::level).reversed()));
        return list;
    }

    public Set<UUID> owners() {
        Set<UUID> owners = new HashSet<>();
        for (ActiveMinion minion : minions.values()) {
            if (!minion.removed()) {
                owners.add(minion.owner());
            }
        }
        return owners;
    }

    /** Admin removal. Entities go on their own region thread; rows are deleted now. Items are not returned. */
    public int removeAll(UUID owner) {
        int removed = 0;
        for (ActiveMinion minion : ownedBy(owner)) {
            minion.markRemoved();
            minions.remove(minion.id());
            plugin.database().delete(minion.id());
            Location location = minion.location();
            if (location != null) {
                Bukkit.getRegionScheduler().run(plugin, location, task -> {
                    Entity entity = findExisting(location, minion.id());
                    if (entity != null) {
                        entity.remove();
                    }
                });
            }
            removed++;
        }
        return removed;
    }

    private void arm(ActiveMinion minion) {
        Location location = minion.location();
        if (location == null) {
            plugin.getLogger().warning("Minion " + minion.id() + " is in a missing world and was not scheduled.");
            return;
        }
        Bukkit.getRegionScheduler().runDelayed(plugin, location, task -> ensureEntity(minion), 1L);
        schedule(minion, 20L + Math.floorMod(minion.id().hashCode(), 40));
    }

    private void schedule(ActiveMinion minion, long delay) {
        if (!running || minion.removed() || !plugin.isEnabled()) {
            return;
        }
        Location location = minion.location();
        if (location == null) {
            return;
        }
        ScheduledTask task = Bukkit.getRegionScheduler().runDelayed(plugin, location, scheduled -> tick(minion), Math.max(1L, delay));
        minion.bindTask(task);
    }

    private void tick(ActiveMinion minion) {
        if (!running || minion.removed() || !plugin.isEnabled()) {
            return;
        }
        long basePeriod = period(minion);
        if (!plugin.config().enabled() || !minion.chunkLoaded() || plugin.config().worldDisabled(minion.worldName())) {
            // Sleeping minions check back rarely.
            schedule(minion, Math.max(basePeriod, 100L));
            return;
        }
        ticking.incrementAndGet();
        try {
            work(minion, basePeriod);
        } finally {
            ticking.decrementAndGet();
        }
    }

    private void work(ActiveMinion minion, long basePeriod) {
        Entity entity = ensureEntity(minion);
        MinionType type = plugin.types().get(minion.typeId());
        if (type == null || !type.enabled()) {
            schedule(minion, basePeriod);
            return;
        }
        Location origin = minion.location();
        boolean paused = minion.paused();
        boolean nearby = playerNearby(origin);
        boolean needsTool = plugin.config().requireTool() && type.usesTool() && minion.tool() == null;
        boolean storageFull = !"seller".equals(type.behaviour()) && full(minion);
        if (storageFull && minion.hasUpgrade(UpgradeList.AUTO_SELL) && plugin.upgrades().active(UpgradeList.AUTO_SELL)) {
            postProcess(minion, true);
            storageFull = full(minion);
        }
        // Fuel only burns while the minion would really work.
        boolean noFuel = false;
        if (!paused && nearby && !needsTool && !storageFull) {
            noFuel = !burnFuel(minion, basePeriod);
        }
        boolean blocked = paused || !nearby || needsTool || (noFuel && plugin.fuels().required()) || storageFull;
        int used = 0;
        Location focus = null;
        if (!blocked) {
            ActionBudget budget = new ActionBudget(plugin.config().actionsPerTick());
            try {
                focus = actions.run(minion, type, budget);
            } catch (Throwable failure) {
                plugin.getLogger().warning("Minion " + minion.id() + " skipped a tick: " + failure);
            }
            used = budget.used();
            if (used > 0) {
                minion.recordWork(used, 0, 0);
                if (type.usesTool() || "slayer".equals(type.behaviour()) || "fisher".equals(type.behaviour())) {
                    ItemStack tool = minion.tool();
                    if (tool != null) {
                        minion.setTool(ToolWear.apply(tool, plugin.config().useDurability()));
                    }
                }
                postProcess(minion, false);
            }
        }
        MinionStatus status = MinionStatus.decide(paused, nearby, needsTool,
                noFuel && plugin.fuels().required(), storageFull, used > 0);
        minion.setStatus(status);
        if (entity != null) {
            name(minion, entity, type);
            if (used > 0) {
                animate(entity, focus);
            }
        }
        long next = LevelTable.boosted((int) basePeriod, minion.fuelSpeed(), plugin.config().minimumTicks());
        if (!nearby) {
            next = Math.max(next, 100L);
        }
        schedule(minion, next);
    }

    /** Compactor, then auto sell when storage is full (or always when {@code forceSell}). */
    private void postProcess(ActiveMinion minion, boolean forceSell) {
        if (minion.hasUpgrade(UpgradeList.COMPACTOR) && plugin.upgrades().active(UpgradeList.COMPACTOR)) {
            List<ItemStack> items = minion.storage();
            List<ItemStack> compacted = Processing.compact(items);
            if (compacted != items) {
                minion.setStorage(compacted);
            }
        }
        if (!minion.hasUpgrade(UpgradeList.AUTO_SELL) || !plugin.upgrades().active(UpgradeList.AUTO_SELL)) {
            return;
        }
        if (!forceSell && minion.storageSlotsUsed() < storageSize(minion)) {
            return;
        }
        MinionType type = plugin.types().get(minion.typeId());
        double multiplier = type == null ? 1.0 : type.levels().lookup(minion.level()).multiplier();
        if (type != null && !"seller".equals(type.behaviour())) {
            multiplier = 1.0;
        }
        List<ItemStack> keep = new ArrayList<>();
        double earned = 0;
        for (ItemStack stack : minion.storage()) {
            double price = stack.hasItemMeta() ? 0 : plugin.prices().price(stack.getType());
            if (price <= 0) {
                keep.add(stack);
                continue;
            }
            earned += price * multiplier * stack.getAmount();
        }
        if (earned > 0) {
            minion.setStorage(keep);
            minion.addBalance(earned);
            minion.recordWork(0, 0, earned);
        }
    }

    private boolean full(ActiveMinion minion) {
        if (!minion.storageFull(storageSize(minion))) {
            return false;
        }
        if (!minion.linked()) {
            return true;
        }
        try {
            Inventory linked = Stores.linkedInventory(minion);
            return linked == null || linked.firstEmpty() < 0;
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** Burns fuel for one period. Returns false when the minion has no fuel burning. */
    private boolean burnFuel(ActiveMinion minion, long periodTicks) {
        if (!plugin.fuels().enabled()) {
            return true;
        }
        long left = minion.fuelLeft();
        if (left <= 0) {
            ItemStack stack = minion.fuel();
            FuelList.Fuel fuel = plugin.fuels().of(stack);
            if (fuel == null) {
                return false;
            }
            stack.setAmount(stack.getAmount() - 1);
            minion.setFuel(stack.getAmount() > 0 ? stack : null);
            minion.setBurning(fuel.millis(), fuel.speed());
            return true;
        }
        long actual = LevelTable.boosted((int) periodTicks, minion.fuelSpeed(), plugin.config().minimumTicks());
        FuelMath.Burn burn = FuelMath.burn(left, FuelMath.ticksToMillis(actual));
        minion.setBurning(burn.remainingMillis(), minion.fuelSpeed());
        return true;
    }

    private boolean playerNearby(Location origin) {
        int radius = plugin.config().requirePlayerWithin();
        if (radius <= 0 || origin == null) {
            return true;
        }
        return !origin.getNearbyPlayers(radius).isEmpty();
    }

    public long period(ActiveMinion minion) {
        MinionType type = plugin.types().get(minion.typeId());
        int speed = 100;
        if (type != null) {
            speed = type.levels().lookup(minion.level()).speedTicks();
        }
        ItemStack tool = minion.tool();
        int efficiency = tool == null ? 0 : tool.getEnchantmentLevel(Enchantment.EFFICIENCY);
        return LevelTable.period(speed, efficiency, plugin.config().efficiencyTicks(), plugin.config().minimumTicks());
    }

    /** Redraws the minion's gear and name. Safe to call from any thread. */
    public void refresh(ActiveMinion minion) {
        minion.forgetName();
        Location location = minion.location();
        if (location == null) {
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, location, task -> {
            Entity entity = ensureEntity(minion);
            MinionType type = plugin.types().get(minion.typeId());
            if (entity == null || type == null) {
                return;
            }
            if (entity instanceof ArmorStand stand) {
                dress(stand, minion, type);
            }
            name(minion, entity, type);
        });
    }

    public void refreshAll() {
        for (ActiveMinion minion : minions.values()) {
            refresh(minion);
        }
    }

    private Entity ensureEntity(ActiveMinion minion) {
        if (!running || minion.removed() || !minion.chunkLoaded()) {
            return null;
        }
        Entity cached = minion.cachedEntity();
        if (cached != null) {
            return cached;
        }
        Location location = minion.location();
        if (location == null) {
            return null;
        }
        Entity existing = findExisting(location, minion.id());
        if (existing == null) {
            existing = spawn(minion, location);
        }
        minion.cacheEntity(existing);
        return existing;
    }

    private Entity findExisting(Location location, UUID id) {
        if (location == null || location.getWorld() == null || !chunkLoaded(location)) {
            return null;
        }
        World world = location.getWorld();
        int chunkX = location.getBlockX() >> 4;
        int chunkZ = location.getBlockZ() >> 4;
        String wanted = id.toString();
        Entity found = null;
        for (Entity entity : world.getChunkAt(chunkX, chunkZ).getEntities()) {
            String raw = plugin.keys().entityId(entity);
            if (!wanted.equals(raw)) {
                continue;
            }
            if (found == null) {
                found = entity;
            } else {
                // A duplicate from a crash or a chunk copy. Keep one.
                entity.remove();
            }
        }
        return found;
    }

    private Entity spawn(ActiveMinion minion, Location location) {
        MinionType type = plugin.types().get(minion.typeId());
        if (type == null || location.getWorld() == null) {
            return null;
        }
        World world = location.getWorld();
        if ("marker".equals(plugin.config().entityMode())) {
            return world.spawn(location, Marker.class, marker -> {
                marker.setPersistent(true);
                marker.setCustomNameVisible(plugin.config().showName());
                tag(marker, minion);
            });
        }
        return world.spawn(location, ArmorStand.class, stand -> {
            stand.setGravity(false);
            stand.setVisible(true);
            stand.setArms(true);
            stand.setBasePlate(false);
            stand.setSmall(plugin.config().smallArmorStand());
            stand.setMarker(false);
            stand.setPersistent(true);
            stand.setRemoveWhenFarAway(false);
            stand.setCollidable(false);
            stand.setCanPickupItems(false);
            stand.setCustomNameVisible(plugin.config().showName());
            stand.setRightArmPose(ARM_REST);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                try {
                    stand.addEquipmentLock(slot, ArmorStand.LockType.REMOVING_OR_CHANGING);
                    stand.addEquipmentLock(slot, ArmorStand.LockType.ADDING_OR_CHANGING);
                } catch (RuntimeException ignored) {
                    // Body and saddle slots on newer versions are not armor stand slots.
                }
            }
            dress(stand, minion, type);
            tag(stand, minion);
        });
    }

    private void dress(ArmorStand stand, ActiveMinion minion, MinionType type) {
        EntityEquipment equipment = stand.getEquipment();
        if (equipment == null) {
            return;
        }
        SkinList.Skin skin = plugin.skins().get(minion.skin());
        boolean custom = skin != null && !SkinList.DEFAULT.equals(skin.id());
        equipment.setHelmet(build(custom && skin.helmet() != null ? skin.helmet() : type.helmet()));
        equipment.setChestplate(build(custom && skin.chestplate() != null ? skin.chestplate() : type.chestplate()));
        equipment.setLeggings(build(custom && skin.leggings() != null ? skin.leggings() : type.leggings()));
        equipment.setBoots(build(custom && skin.boots() != null ? skin.boots() : type.boots()));
        ItemStack tool = minion.tool();
        equipment.setItemInMainHand(tool != null ? tool : build(type.hand()));
    }

    private static ItemStack build(GearSpec spec) {
        return spec == null ? null : spec.build();
    }

    private void name(ActiveMinion minion, Entity entity, MinionType type) {
        if (!plugin.config().showName()) {
            return;
        }
        String status = plugin.config().statusText(minion.status().key());
        String format = plugin.config().nametagFormat();
        String owner = "";
        if (format.contains("{owner}")) {
            String name = Bukkit.getOfflinePlayer(minion.owner()).getName();
            owner = name == null ? "" : name;
        }
        String raw = format
                .replace("{name}", TextParser.escapeValue(type.name()))
                .replace("{level}", Integer.toString(minion.level()))
                .replace("{owner}", TextParser.escapeValue(owner))
                .replace("{status}", status == null ? "" : status);
        if (!minion.nameChanged(raw)) {
            return;
        }
        Component name = TextParser.parse(raw);
        entity.customName(name);
        entity.setCustomNameVisible(true);
    }

    private void animate(Entity entity, Location focus) {
        if (!plugin.config().animation() || !(entity instanceof ArmorStand stand)) {
            return;
        }
        if (focus != null) {
            Location from = stand.getLocation();
            double dx = focus.getX() + 0.5 - from.getX();
            double dz = focus.getZ() + 0.5 - from.getZ();
            if (dx * dx + dz * dz > 0.01) {
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                stand.setRotation(yaw, 0f);
            }
        }
        stand.setRightArmPose(ARM_SWING);
        stand.getScheduler().runDelayed(plugin, task -> stand.setRightArmPose(ARM_REST), null, 4L);
    }

    private void tag(Entity entity, ActiveMinion minion) {
        entity.getPersistentDataContainer().set(plugin.keys().minion, PersistentDataType.BYTE, (byte) 1);
        entity.getPersistentDataContainer().set(plugin.keys().id, PersistentDataType.STRING, minion.id().toString());
        entity.getPersistentDataContainer().set(plugin.keys().type, PersistentDataType.STRING, minion.typeId());
    }

    private boolean removeEntity(ActiveMinion minion) {
        Location location = minion.location();
        Entity entity = findExisting(location, minion.id());
        if (entity == null) {
            return false;
        }
        if (entity instanceof ArmorStand stand && stand.getEquipment() != null) {
            stand.getEquipment().clear();
        }
        entity.remove();
        if (entity.isValid()) {
            return false;
        }
        minion.markRemoved();
        minions.remove(minion.id());
        plugin.database().delete(minion.id());
        return true;
    }

    private static boolean hasRoom(Player player, ItemStack stack) {
        int need = stack.getAmount();
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (ItemStack content : contents) {
            if (content == null || content.getType().isAir()) {
                return true;
            }
            if (!content.isSimilar(stack)) {
                continue;
            }
            need -= content.getMaxStackSize() - content.getAmount();
            if (need <= 0) {
                return true;
            }
        }
        return false;
    }

    private static void giveOrDrop(Player player, Location dropAt, ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack.clone());
        for (ItemStack extra : leftover.values()) {
            drop(dropAt, extra);
        }
    }

    private static void drop(Location location, ItemStack stack) {
        if (location == null || location.getWorld() == null || stack == null || stack.getType().isAir()) {
            return;
        }
        location.getWorld().dropItem(location, stack.clone());
    }

    private static boolean chunkLoaded(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        return location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    private static boolean free(Block block) {
        Material type = block.getType();
        if (type == Material.LAVA || type == Material.FIRE || type == Material.SOUL_FIRE) {
            return false;
        }
        return type.isAir() || block.isReplaceable();
    }
}
