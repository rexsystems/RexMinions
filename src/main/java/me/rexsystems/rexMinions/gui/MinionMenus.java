package me.rexsystems.rexMinions.gui;

import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.config.MinionType;
import me.rexsystems.rexMinions.config.SkinList;
import me.rexsystems.rexMinions.config.UpgradeList;
import me.rexsystems.rexMinions.logic.FuelMath;
import me.rexsystems.rexMinions.logic.LevelTable;
import me.rexsystems.rexMinions.minion.ActiveMinion;
import me.rexsystems.rexMinions.minion.MinionItems;
import me.rexsystems.rexMinions.util.Names;
import me.rexsystems.rexMinions.util.TextParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MinionMenus {

    private final RexMinions plugin;
    private final Set<UUID> switching = ConcurrentHashMap.newKeySet();

    public MinionMenus(RexMinions plugin) {
        this.plugin = plugin;
    }

    public boolean switching(UUID playerId) {
        return switching.contains(playerId);
    }

    public int slot(String name, int fallback) {
        return plugin.config().slot(name, fallback);
    }

    public void openMain(Player player, ActiveMinion minion) {
        MinionType type = plugin.types().get(minion.typeId());
        Map<String, String> tokens = tokens(minion, type);
        MinionHolder holder = new MinionHolder(minion.id(), MinionHolder.Kind.MAIN);
        int size = plugin.config().guiRows() * 9;
        Inventory inventory = Bukkit.createInventory(holder, size, TextParser.parse(TextParser.apply(plugin.config().guiTitle(), tokens)));
        holder.attach(inventory);
        ItemStack filler = named(plugin.config().filler(), Component.empty(), List.of());
        for (int slot = 0; slot < size; slot++) {
            inventory.setItem(slot, filler);
        }
        inventory.setItem(slot("info", 4), button(type == null ? Material.ARMOR_STAND : type.material(), "info-name", "info-lore", tokens));
        inventory.setItem(slot("tool", 10), minion.tool());
        if (plugin.fuels().enabled()) {
            inventory.setItem(slot("fuel", 12), minion.fuel());
        }
        boolean max = type == null || type.levels().next(minion.level()) == null;
        inventory.setItem(slot("level", 14), max
                ? button(Material.NETHER_STAR, "level-max-name", "level-max-lore", tokens)
                : button(Material.EXPERIENCE_BOTTLE, "level-name", "level-lore", tokens));
        inventory.setItem(slot("skin", 16), button(Material.LEATHER_CHESTPLATE, "skin-name", "skin-lore", tokens));
        inventory.setItem(slot("link", 19), button(minion.linked() ? Material.CHEST_MINECART : Material.CHEST, "link-name", "link-lore", tokens));
        inventory.setItem(slot("storage", 21), button(Material.BARREL, "storage-name", "storage-lore", tokens));
        inventory.setItem(slot("balance", 23), button(plugin.wallet().usesMoney() ? Material.GOLD_INGOT : plugin.config().currency(), "balance-name", "balance-lore", tokens));
        inventory.setItem(slot("stats", 25), button(Material.BOOK, "stats-name", "stats-lore", tokens));
        for (String id : UpgradeList.IDS) {
            UpgradeList.Upgrade upgrade = plugin.upgrades().get(id);
            if (upgrade == null || !upgrade.enabled()) {
                continue;
            }
            inventory.setItem(slot(id, upgradeSlot(id)), upgradeButton(player, minion, upgrade));
        }
        inventory.setItem(slot("pickup", 40), button(Material.BARRIER, "pickup-name", "pickup-lore", tokens));
        minion.pause(player.getUniqueId());
        open(player, inventory);
    }

    public static int upgradeSlot(String id) {
        return switch (id) {
            case UpgradeList.AUTO_SMELT -> 28;
            case UpgradeList.COMPACTOR -> 30;
            case UpgradeList.AUTO_SELL -> 32;
            default -> 34;
        };
    }

    private ItemStack upgradeButton(Player player, ActiveMinion minion, UpgradeList.Upgrade upgrade) {
        Map<String, String> tokens = new HashMap<>();
        tokens.put("cost", plugin.wallet().format(upgrade.cost()));
        tokens.put("slots", Integer.toString(upgrade.extraSlots()));
        List<Component> lore = new ArrayList<>();
        for (String line : upgrade.lore()) {
            lore.add(plain(TextParser.parse(TextParser.apply(line, tokens))));
        }
        lore.add(Component.empty());
        String state;
        if (minion.hasUpgrade(upgrade.id())) {
            state = plugin.config().guiString("upgrade-owned", "<green>Owned");
        } else if (!upgrade.permission().isBlank() && !player.hasPermission(upgrade.permission())) {
            state = plugin.config().guiString("upgrade-locked", "<red>Locked");
        } else {
            state = plugin.config().guiString("upgrade-cost", "<gray>Cost: {cost}");
        }
        lore.add(plain(TextParser.parse(TextParser.apply(state, tokens))));
        ItemStack item = named(upgrade.icon(), plain(TextParser.parse(upgrade.name())), lore);
        if (minion.hasUpgrade(upgrade.id())) {
            ItemMeta meta = item.getItemMeta();
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    public void openStorage(Player player, ActiveMinion minion) {
        MinionType type = plugin.types().get(minion.typeId());
        Map<String, String> tokens = tokens(minion, type);
        MinionHolder holder = new MinionHolder(minion.id(), MinionHolder.Kind.STORAGE);
        int size = plugin.minions().storageSize(minion);
        Inventory inventory = Bukkit.createInventory(holder, size, TextParser.parse(TextParser.apply(plugin.config().storageTitle(), tokens)));
        holder.attach(inventory);
        List<ItemStack> items = minion.storage();
        List<ItemStack> overflow = new ArrayList<>();
        for (int index = 0; index < items.size(); index++) {
            if (index < size) {
                inventory.setItem(index, items.get(index));
            } else {
                overflow.add(items.get(index));
            }
        }
        minion.setStorage(List.of());
        for (ItemStack extra : overflow) {
            for (ItemStack left : player.getInventory().addItem(extra).values()) {
                player.getWorld().dropItem(player.getLocation(), left);
            }
        }
        minion.pause(player.getUniqueId());
        open(player, inventory);
    }

    public void openSkins(Player player, ActiveMinion minion) {
        List<SkinList.Skin> skins = new ArrayList<>();
        for (SkinList.Skin skin : plugin.skins().all()) {
            if (skin.fits(minion.typeId())) {
                skins.add(skin);
            }
        }
        int rows = Math.max(1, Math.min(6, (skins.size() + 8) / 9 + 1));
        MinionHolder holder = new MinionHolder(minion.id(), MinionHolder.Kind.SKINS);
        Inventory inventory = Bukkit.createInventory(holder, rows * 9, TextParser.parse(plugin.config().guiString("skins-title", "<dark_gray>Skins")));
        holder.attach(inventory);
        int slot = 0;
        String current = minion.skin().isBlank() ? SkinList.DEFAULT : minion.skin();
        for (SkinList.Skin skin : skins) {
            if (slot >= rows * 9 - 9) {
                break;
            }
            String state;
            if (skin.id().equalsIgnoreCase(current)) {
                state = plugin.config().guiString("skin-state-current", "<green>Selected");
            } else if (plugin.minions().mayUseSkin(player, skin, minion)) {
                state = plugin.config().guiString("skin-state-owned", "<yellow>Click to select");
            } else {
                state = plugin.config().guiString("skin-state-locked", "<red>Locked");
            }
            Map<String, String> tokens = Map.of("cost", skin.cost() <= 0 ? "free" : plugin.wallet().format(skin.cost()));
            List<Component> lore = new ArrayList<>();
            for (String line : plugin.config().guiLore("skin-entry-lore")) {
                lore.add(plain(TextParser.parse(TextParser.apply(line, tokens).replace("{state}", state))));
            }
            inventory.setItem(slot, named(skin.icon(), plain(TextParser.parse(skin.name())), lore));
            holder.action(slot, "skin:" + skin.id());
            slot++;
        }
        int back = rows * 9 - 5;
        inventory.setItem(back, named(Material.ARROW, plain(TextParser.parse("<yellow>Back")), List.of()));
        holder.action(back, "back");
        minion.pause(player.getUniqueId());
        open(player, inventory);
    }

    public void openList(Player player, int page) {
        List<ActiveMinion> owned = plugin.minions().ownedBy(player.getUniqueId());
        int perPage = 45;
        int pages = Math.max(1, (owned.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));
        Map<String, String> header = Map.of(
                "count", Integer.toString(owned.size()),
                "limit", Integer.toString(plugin.minions().limitOf(player))
        );
        MinionHolder holder = new MinionHolder(null, MinionHolder.Kind.LIST, safePage);
        Inventory inventory = Bukkit.createInventory(holder, 54, TextParser.parse(TextParser.apply(plugin.config().guiString("list-title", "<dark_gray>Your minions"), header)));
        holder.attach(inventory);
        int slot = 0;
        for (int index = safePage * perPage; index < owned.size() && slot < perPage; index++) {
            ActiveMinion minion = owned.get(index);
            MinionType type = plugin.types().get(minion.typeId());
            Map<String, String> tokens = tokens(minion, type);
            ItemStack icon = button(type == null ? Material.ARMOR_STAND : type.material(), "list-entry-name", "list-entry-lore", tokens);
            inventory.setItem(slot, icon);
            slot++;
        }
        ItemStack filler = named(plugin.config().filler(), Component.empty(), List.of());
        for (int bottom = 45; bottom < 54; bottom++) {
            inventory.setItem(bottom, filler);
        }
        if (safePage > 0) {
            inventory.setItem(45, named(Material.ARROW, plain(TextParser.parse(plugin.config().guiString("list-previous", "<yellow>Previous"))), List.of()));
            holder.action(45, "page:" + (safePage - 1));
        }
        Map<String, String> collect = Map.of("total", plugin.wallet().format(plugin.minions().balanceOf(player.getUniqueId())));
        inventory.setItem(49, button(Material.GOLD_INGOT, "list-collect-name", "list-collect-lore", collect));
        holder.action(49, "collect");
        if (safePage < pages - 1) {
            inventory.setItem(53, named(Material.ARROW, plain(TextParser.parse(plugin.config().guiString("list-next", "<yellow>Next"))), List.of()));
            holder.action(53, "page:" + (safePage + 1));
        }
        open(player, inventory);
    }

    /** Takes items the player left in input slots back onto the minion. */
    public void capture(Player player, Inventory inventory, ActiveMinion minion) {
        if (!(inventory.getHolder() instanceof MinionHolder holder)) {
            return;
        }
        if (holder.kind() != MinionHolder.Kind.MAIN && holder.kind() != MinionHolder.Kind.STORAGE) {
            return;
        }
        if (!holder.claimCapture()) {
            return;
        }
        if (holder.kind() == MinionHolder.Kind.MAIN) {
            ItemStack tool = inventory.getItem(slot("tool", 10));
            minion.setTool(tool);
            inventory.setItem(slot("tool", 10), null);
            if (plugin.fuels().enabled()) {
                ItemStack fuel = inventory.getItem(slot("fuel", 12));
                inventory.setItem(slot("fuel", 12), null);
                if (fuel == null || fuel.getType().isAir() || plugin.fuels().isFuel(fuel)) {
                    minion.setFuel(fuel);
                } else if (player != null) {
                    for (ItemStack left : player.getInventory().addItem(fuel).values()) {
                        player.getWorld().dropItem(player.getLocation(), left);
                    }
                    plugin.message(player, "not-fuel", Map.of());
                } else {
                    minion.setFuel(null);
                    Location at = minion.location();
                    if (at != null && at.getWorld() != null) {
                        at.getWorld().dropItem(at, fuel);
                    }
                }
            }
            return;
        }
        if (holder.kind() != MinionHolder.Kind.STORAGE) {
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : inventory.getContents()) {
            if (stack != null && !stack.getType().isAir()) {
                items.add(stack.clone());
            }
        }
        minion.setStorage(items);
        inventory.clear();
    }

    public void captureOpen() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                Inventory inventory = player.getOpenInventory().getTopInventory();
                if (!(inventory.getHolder() instanceof MinionHolder holder) || holder.minionId() == null) {
                    continue;
                }
                ActiveMinion minion = plugin.minions().find(holder.minionId());
                if (minion == null) {
                    continue;
                }
                capture(player, inventory, minion);
                minion.resume();
            } catch (Throwable ignored) {
            }
        }
    }

    private void open(Player player, Inventory inventory) {
        switching.add(player.getUniqueId());
        try {
            player.openInventory(inventory);
        } finally {
            switching.remove(player.getUniqueId());
        }
    }

    public Map<String, String> tokens(ActiveMinion minion, MinionType type) {
        Map<String, String> tokens = new HashMap<>();
        if (type != null) {
            tokens.putAll(plugin.items().tokens(type, minion.level(), minion.upgrades()));
        } else {
            tokens.put("type", minion.typeId());
            tokens.put("level", Integer.toString(minion.level()));
        }
        int slots = plugin.minions().storageSize(minion);
        tokens.put("slots", Integer.toString(slots));
        tokens.put("used", Integer.toString(minion.storageSlotsUsed()));
        tokens.put("seconds", MinionItems.seconds(plugin.minions().period(minion)));
        tokens.put("status", Names.enumName(minion.status().name()));
        tokens.put("fuel-left", minion.fuelLeft() > 0 ? FuelMath.format(minion.fuelLeft()) : "-");
        tokens.put("fuel-speed", String.format(Locale.ROOT, "%.2f", minion.fuelSpeed()));
        if (type != null) {
            LevelTable.Level next = type.levels().next(minion.level());
            if (next != null) {
                int nextSlots = next.storage() > 0 ? next.storage() : plugin.config().storageSize();
                if (minion.hasUpgrade(UpgradeList.SUPER_STORAGE) && plugin.upgrades().get(UpgradeList.SUPER_STORAGE) != null) {
                    nextSlots = Math.min(54, nextSlots + plugin.upgrades().get(UpgradeList.SUPER_STORAGE).extraSlots());
                }
                tokens.put("next", Integer.toString(next.level()));
                tokens.put("next-range", Integer.toString(next.range()));
                tokens.put("next-seconds", MinionItems.seconds(next.speedTicks()));
                tokens.put("next-slots", Integer.toString(nextSlots));
                tokens.put("cost", next.cost() <= 0 ? "free" : plugin.wallet().format(next.cost()));
            }
        }
        SkinList.Skin skin = plugin.skins().get(minion.skin());
        tokens.put("skin", skin == null ? "Default" : TextParser.parsePlain(skin.name()));
        tokens.put("distance", Integer.toString(plugin.config().linkDistance()));
        Location link = minion.link();
        tokens.put("linked", link == null ? "no" : link.getBlockX() + " " + link.getBlockY() + " " + link.getBlockZ());
        tokens.put("balance", plugin.wallet().format(minion.balance()));
        tokens.put("actions", String.format(Locale.ROOT, "%,d", minion.statActions()));
        tokens.put("items", String.format(Locale.ROOT, "%,d", minion.statItems()));
        tokens.put("earned", plugin.wallet().format(minion.statEarned()));
        tokens.put("age", age(System.currentTimeMillis() - minion.placedAt()));
        tokens.put("world", minion.worldName());
        tokens.put("x", Integer.toString(minion.blockX()));
        tokens.put("y", Integer.toString(minion.blockY()));
        tokens.put("z", Integer.toString(minion.blockZ()));
        return tokens;
    }

    private static String age(long millis) {
        long minutes = Math.max(0, millis) / 60000;
        if (minutes < 60) {
            return minutes + "m";
        }
        long hours = minutes / 60;
        if (hours < 48) {
            return hours + "h";
        }
        return (hours / 24) + "d";
    }

    private ItemStack button(Material material, String namePath, String lorePath, Map<String, String> tokens) {
        Material used = material == null || material.isAir() ? Material.PAPER : material;
        List<Component> lore = new ArrayList<>();
        for (String line : plugin.config().guiLore(lorePath)) {
            lore.add(plain(TextParser.parse(TextParser.apply(line, tokens))));
        }
        return named(used, plain(TextParser.parse(TextParser.apply(plugin.config().guiString(namePath, namePath), tokens))), lore);
    }

    private static Component plain(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static ItemStack named(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(name);
        if (!lore.isEmpty()) {
            meta.lore(lore);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }
}
