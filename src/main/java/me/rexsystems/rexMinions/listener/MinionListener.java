package me.rexsystems.rexMinions.listener;

import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.action.Stores;
import me.rexsystems.rexMinions.config.MinionType;
import me.rexsystems.rexMinions.config.SkinList;
import me.rexsystems.rexMinions.config.UpgradeList;
import me.rexsystems.rexMinions.gui.MinionHolder;
import me.rexsystems.rexMinions.gui.MinionMenus;
import me.rexsystems.rexMinions.logic.LevelTable;
import me.rexsystems.rexMinions.util.TextParser;
import me.rexsystems.rexMinions.logic.ClickGate;
import me.rexsystems.rexMinions.minion.ActiveMinion;
import me.rexsystems.rexMinions.minion.MinionService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class MinionListener implements Listener {

    private final RexMinions plugin;

    public MinionListener(RexMinions plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        boolean placing = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        boolean minionItem = placing && plugin.keys().isMinionItem(event.getItem());
        if (!ClickGate.cancels(minionItem, false)) {
            return;
        }
        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        if (!plugin.minions().beginUse(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick())) {
            return;
        }
        place(event.getPlayer(), event.getItem(), event.getHand(), target(event));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntity(PlayerInteractEntityEvent event) {
        boolean target = plugin.keys().isMinionEntity(event.getRightClicked());
        ItemStack hand = event.getPlayer().getInventory().getItem(event.getHand());
        boolean minionItem = plugin.keys().isMinionItem(hand);
        if (!ClickGate.cancels(minionItem, target)) {
            return;
        }
        event.setCancelled(true);
        if (target) {
            openOrPickup(event.getPlayer(), event.getRightClicked(), event.getPlayer().isSneaking());
            return;
        }
        if (!plugin.minions().beginUse(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick())) {
            return;
        }
        place(event.getPlayer(), hand, event.getHand(), inFront(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!ClickGate.cancels(false, plugin.keys().isMinionEntity(event.getEntity()))) {
            return;
        }
        event.setCancelled(true);
        if (event instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Player player) {
            openOrPickup(player, event.getEntity(), true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onManipulate(PlayerArmorStandManipulateEvent event) {
        if (!ClickGate.cancels(false, plugin.keys().isMinionEntity(event.getRightClicked()))) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!ClickGate.cancels(plugin.keys().isMinionItem(event.getItemInHand()), false)) {
            return;
        }
        event.setCancelled(true);
        if (!plugin.minions().beginUse(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick())) {
            return;
        }
        Location location = event.getBlock().getLocation().add(0.5, 0, 0.5);
        location.setYaw(event.getPlayer().getLocation().getYaw() + 180f);
        place(event.getPlayer(), event.getItemInHand(), event.getHand(), location);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        var data = event.getEntity().getPersistentDataContainer();
        Integer looting = data.get(plugin.keys().looting, PersistentDataType.INTEGER);
        if (looting != null) {
            data.remove(plugin.keys().looting);
            if (looting > 0) {
                for (ItemStack drop : event.getDrops()) {
                    if (drop == null || drop.getMaxStackSize() <= 1) {
                        continue;
                    }
                    int bonus = ThreadLocalRandom.current().nextInt(looting + 1);
                    drop.setAmount(Math.min(drop.getMaxStackSize(), drop.getAmount() + bonus));
                }
            }
        }
        String killer = data.get(plugin.keys().killer, PersistentDataType.STRING);
        if (killer == null) {
            return;
        }
        data.remove(plugin.keys().killer);
        ActiveMinion minion;
        try {
            minion = plugin.minions().find(java.util.UUID.fromString(killer));
        } catch (IllegalArgumentException ex) {
            return;
        }
        if (minion == null) {
            return;
        }
        MinionType type = plugin.types().get(minion.typeId());
        if (type != null && !type.keepXp()) {
            event.setDroppedExp(0);
        }
        java.util.Iterator<ItemStack> drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            ItemStack drop = drops.next();
            if (drop == null || drop.getType().isAir()) {
                drops.remove();
                continue;
            }
            ItemStack left = Stores.deposit(plugin, minion, drop);
            if (left == null || left.getAmount() <= 0) {
                drops.remove();
            } else {
                drop.setAmount(left.getAmount());
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MinionHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (holder.kind() == MinionHolder.Kind.LIST) {
            event.setCancelled(true);
            if (event.getClickedInventory() == top) {
                listClick(player, holder.action(event.getSlot()));
            }
            return;
        }
        ActiveMinion minion = plugin.minions().find(holder.minionId());
        if (minion == null) {
            event.setCancelled(true);
            player.closeInventory();
            return;
        }
        if (holder.kind() == MinionHolder.Kind.STORAGE) {
            return;
        }
        if (holder.kind() == MinionHolder.Kind.SKINS) {
            event.setCancelled(true);
            if (event.getClickedInventory() == top) {
                skinClick(player, minion, holder.action(event.getSlot()));
            }
            return;
        }
        if (event.getClick() == ClickType.DOUBLE_CLICK || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        int toolSlot = plugin.menus().slot("tool", 10);
        int fuelSlot = plugin.fuels().enabled() ? plugin.menus().slot("fuel", 12) : -1;
        if (event.getClickedInventory() == null) {
            return;
        }
        if (event.getClickedInventory() != top) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
                shiftIntoSlot(event, top, toolSlot, fuelSlot);
            }
            return;
        }
        if (event.getSlot() == toolSlot || event.getSlot() == fuelSlot) {
            if (event.getAction() == InventoryAction.HOTBAR_SWAP || event.getAction() == InventoryAction.HOTBAR_MOVE_AND_READD) {
                return;
            }
            return;
        }
        event.setCancelled(true);
        mainClick(player, minion, event.getSlot(), event.isRightClick());
    }

    /** Shift click from the player inventory puts fuel into the fuel slot and tools into the tool slot. */
    private void shiftIntoSlot(InventoryClickEvent event, Inventory top, int toolSlot, int fuelSlot) {
        ItemStack moving = event.getCurrentItem();
        if (moving == null || moving.getType().isAir()) {
            return;
        }
        int target;
        if (fuelSlot >= 0 && plugin.fuels().isFuel(moving)) {
            target = fuelSlot;
        } else if (moving.getType().getMaxDurability() > 0) {
            target = toolSlot;
        } else {
            return;
        }
        ItemStack present = top.getItem(target);
        if (present == null || present.getType().isAir()) {
            top.setItem(target, moving.clone());
            event.setCurrentItem(null);
            return;
        }
        if (!present.isSimilar(moving)) {
            return;
        }
        int room = present.getMaxStackSize() - present.getAmount();
        int move = Math.min(room, moving.getAmount());
        if (move <= 0) {
            return;
        }
        present.setAmount(present.getAmount() + move);
        top.setItem(target, present);
        if (moving.getAmount() - move <= 0) {
            event.setCurrentItem(null);
        } else {
            moving.setAmount(moving.getAmount() - move);
            event.setCurrentItem(moving);
        }
    }

    private void mainClick(Player player, ActiveMinion minion, int slot, boolean right) {
        MinionMenus menus = plugin.menus();
        if (slot == menus.slot("link", 19)) {
            if (right) {
                plugin.minions().unlink(minion);
                plugin.message(player, "unlinked", Map.of());
                plugin.sound(player, "link");
                capture(player, minion);
                menus.openMain(player, minion);
                return;
            }
            if (plugin.minions().linkNearest(minion)) {
                Location link = minion.link();
                plugin.message(player, "linked", Map.of(
                        "x", Integer.toString(link.getBlockX()),
                        "y", Integer.toString(link.getBlockY()),
                        "z", Integer.toString(link.getBlockZ())
                ));
                plugin.sound(player, "link");
                capture(player, minion);
                menus.openMain(player, minion);
            } else {
                plugin.message(player, "link-missing", Map.of(
                        "distance", Integer.toString(plugin.config().linkDistance())
                ));
                plugin.sound(player, "error");
            }
            return;
        }
        if (slot == menus.slot("storage", 21)) {
            capture(player, minion);
            menus.openStorage(player, minion);
            return;
        }
        if (slot == menus.slot("skin", 16)) {
            capture(player, minion);
            menus.openSkins(player, minion);
            return;
        }
        if (slot == menus.slot("balance", 23)) {
            double paid = plugin.minions().collectBalance(player, minion);
            if (paid <= 0) {
                plugin.message(player, "balance-empty", Map.of());
                plugin.sound(player, "error");
                return;
            }
            plugin.message(player, "balance-paid", Map.of("amount", plugin.wallet().format(paid)));
            plugin.sound(player, "collect");
            capture(player, minion);
            menus.openMain(player, minion);
            return;
        }
        if (slot == menus.slot("level", 14)) {
            MinionType type = plugin.types().get(minion.typeId());
            LevelTable.Level next = type == null ? null : type.levels().next(minion.level());
            MinionService.BuyResult result = plugin.minions().levelUp(player, minion);
            if (result == MinionService.BuyResult.DONE) {
                plugin.message(player, "upgraded", Map.of("type", typeName(minion), "level", Integer.toString(minion.level())));
                plugin.sound(player, "upgrade");
                capture(player, minion);
                plugin.minions().saveNow(minion);
                menus.openMain(player, minion);
            } else {
                refuseBuy(player, result, next == null ? 0 : next.cost());
            }
            return;
        }
        for (String id : UpgradeList.IDS) {
            UpgradeList.Upgrade upgrade = plugin.upgrades().get(id);
            if (upgrade == null || !upgrade.enabled() || slot != menus.slot(id, MinionMenus.upgradeSlot(id))) {
                continue;
            }
            MinionService.BuyResult result = plugin.minions().buyUpgrade(player, minion, id);
            if (result == MinionService.BuyResult.DONE) {
                plugin.message(player, "upgrade-bought", Map.of("upgrade", TextParser.parsePlain(upgrade.name())));
                plugin.sound(player, "upgrade");
                capture(player, minion);
                plugin.minions().saveNow(minion);
                menus.openMain(player, minion);
            } else if (result != MinionService.BuyResult.ALREADY) {
                refuseBuy(player, result, upgrade.cost());
            }
            return;
        }
        if (slot == menus.slot("pickup", 40)) {
            player.closeInventory();
            finishPickup(player, minion);
        }
    }

    private void capture(Player player, ActiveMinion minion) {
        plugin.menus().capture(player, player.getOpenInventory().getTopInventory(), minion);
    }

    private void refuseBuy(Player player, MinionService.BuyResult result, double cost) {
        plugin.sound(player, "error");
        switch (result) {
            case NO_MONEY -> plugin.message(player, "not-enough-money", Map.of("cost", plugin.wallet().format(cost)));
            case MAX -> plugin.message(player, "max-level", Map.of());
            default -> plugin.message(player, "no-permission", Map.of());
        }
    }

    private void skinClick(Player player, ActiveMinion minion, String action) {
        if (action == null) {
            return;
        }
        if (action.equals("back")) {
            plugin.menus().openMain(player, minion);
            return;
        }
        if (!action.startsWith("skin:")) {
            return;
        }
        SkinList.Skin skin = plugin.skins().get(action.substring("skin:".length()));
        if (skin == null) {
            return;
        }
        MinionService.BuyResult result = plugin.minions().setSkin(player, minion, skin);
        if (result == MinionService.BuyResult.DONE) {
            plugin.message(player, "skin-set", Map.of("skin", TextParser.parsePlain(skin.name())));
            plugin.sound(player, "upgrade");
            plugin.minions().saveNow(minion);
            plugin.menus().openMain(player, minion);
        } else if (result != MinionService.BuyResult.ALREADY) {
            refuseBuy(player, result, skin.cost());
        }
    }

    private void listClick(Player player, String action) {
        if (action == null) {
            return;
        }
        if (action.equals("collect")) {
            double paid = plugin.minions().collectAll(player);
            if (paid <= 0) {
                plugin.message(player, "balance-empty", Map.of());
                plugin.sound(player, "error");
            } else {
                plugin.message(player, "balance-paid", Map.of("amount", plugin.wallet().format(paid)));
                plugin.sound(player, "collect");
            }
            plugin.menus().openList(player, 0);
            return;
        }
        if (action.startsWith("page:")) {
            try {
                plugin.menus().openList(player, Integer.parseInt(action.substring(5)));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MinionHolder holder) || holder.kind() == MinionHolder.Kind.STORAGE) {
            return;
        }
        if (holder.kind() != MinionHolder.Kind.MAIN) {
            for (int slot : event.getRawSlots()) {
                if (slot < top.getSize()) {
                    event.setCancelled(true);
                    return;
                }
            }
            return;
        }
        int toolSlot = plugin.menus().slot("tool", 10);
        int fuelSlot = plugin.fuels().enabled() ? plugin.menus().slot("fuel", 12) : -1;
        for (int slot : event.getRawSlots()) {
            if (slot < top.getSize() && slot != toolSlot && slot != fuelSlot) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof MinionHolder holder) || holder.minionId() == null) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        ActiveMinion minion = plugin.minions().find(holder.minionId());
        if (minion == null) {
            return;
        }
        plugin.menus().capture(player, event.getInventory(), minion);
        if (!plugin.menus().switching(player.getUniqueId())) {
            minion.resume();
        }
        if (holder.kind() == MinionHolder.Kind.MAIN) {
            plugin.minions().refresh(minion);
        }
        plugin.minions().saveNow(minion);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.minions().forgetPlayer(event.getPlayer().getUniqueId());
    }

    private void openOrPickup(Player player, Entity entity, boolean pickup) {
        ActiveMinion minion = plugin.minions().find(entity);
        if (minion == null) {
            return;
        }
        if (!player.hasPermission("rexminions.use") && !player.hasPermission("rexminions.admin")) {
            plugin.message(player, "no-permission", Map.of());
            return;
        }
        if (!plugin.minions().canManage(player, minion)) {
            plugin.message(player, "not-owner", Map.of());
            plugin.sound(player, "error");
            return;
        }
        if (minion.inUseBy(player.getUniqueId())) {
            plugin.message(player, "in-use", Map.of());
            plugin.sound(player, "error");
            return;
        }
        if (pickup) {
            finishPickup(player, minion);
            return;
        }
        plugin.menus().openMain(player, minion);
    }

    private void finishPickup(Player player, ActiveMinion minion) {
        String typeName = typeName(minion);
        MinionService.PickupResult result = plugin.minions().pickup(player, minion);
        if (result == MinionService.PickupResult.FAILED) {
            plugin.message(player, "cannot-place", Map.of());
            plugin.sound(player, "error");
            return;
        }
        plugin.message(player, "picked-up", Map.of("type", typeName));
        if (result == MinionService.PickupResult.DROPPED) {
            plugin.message(player, "dropped", Map.of());
        }
        plugin.sound(player, "pickup");
    }

    private void place(Player player, ItemStack stack, EquipmentSlot hand, Location location) {
        if (!player.hasPermission("rexminions.use")) {
            plugin.message(player, "no-permission", Map.of());
            plugin.sound(player, "error");
            return;
        }
        String typeId = plugin.keys().itemType(stack);
        int level = plugin.keys().itemLevel(stack);
        MinionService.PlaceResult result = plugin.minions().tryPlace(player, typeId, level, location,
                plugin.keys().itemUpgrades(stack), plugin.keys().itemSkin(stack));
        if (result != MinionService.PlaceResult.PLACED) {
            refuse(player, result);
            return;
        }
        consume(player, hand);
        plugin.message(player, "placed", Map.of(
                "type", typeName(typeId),
                "level", Integer.toString(level)
        ));
        plugin.sound(player, "place");
    }

    private void refuse(Player player, MinionService.PlaceResult result) {
        plugin.sound(player, "error");
        switch (result) {
            case LIMIT -> plugin.message(player, "limit", Map.of(
                    "count", Integer.toString(plugin.minions().count(player.getUniqueId())),
                    "limit", Integer.toString(plugin.minions().limitOf(player))
            ));
            case DENIED_REGION -> plugin.message(player, "worldguard", Map.of());
            case CHUNK_LIMIT -> plugin.message(player, "chunk-limit", Map.of(
                    "limit", Integer.toString(plugin.config().chunkLimit())
            ));
            case TYPE_PERMISSION -> plugin.message(player, "type-permission", Map.of("type", typeName(plugin.keys().itemType(player.getInventory().getItemInMainHand()))));
            case DISABLED_WORLD -> plugin.message(player, "disabled-world", Map.of());
            case DISABLED -> plugin.message(player, "disabled", Map.of());
            case UNKNOWN_TYPE -> plugin.message(player, "unknown-type", Map.of("type", ""));
            default -> plugin.message(player, "cannot-place", Map.of());
        }
    }

    private static void consume(Player player, EquipmentSlot hand) {
        ItemStack stack = player.getInventory().getItem(hand);
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        if (stack.getAmount() <= 1) {
            player.getInventory().setItem(hand, null);
            return;
        }
        stack.setAmount(stack.getAmount() - 1);
    }

    private static Location target(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (clicked != null && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block relative = clicked.getRelative(event.getBlockFace());
            Location location = relative.getLocation().add(0.5, 0, 0.5);
            location.setYaw(player.getLocation().getYaw() + 180f);
            return location;
        }
        return inFront(player);
    }

    private static Location inFront(Player player) {
        Location eye = player.getEyeLocation();
        Location spot = eye.add(eye.getDirection().normalize().multiply(1.5));
        Location location = new Location(spot.getWorld(), spot.getBlockX() + 0.5, spot.getBlockY(), spot.getBlockZ() + 0.5);
        location.setYaw(player.getLocation().getYaw() + 180f);
        return location;
    }

    private String typeName(ActiveMinion minion) {
        return typeName(minion.typeId());
    }

    private String typeName(String typeId) {
        if (plugin.types().get(typeId) == null) {
            return typeId == null ? "" : typeId;
        }
        return plugin.types().get(typeId).name();
    }
}
