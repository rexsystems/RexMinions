package me.rexsystems.rexMinions.minion;

import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.config.MinionType;
import me.rexsystems.rexMinions.config.SkinList;
import me.rexsystems.rexMinions.config.UpgradeList;
import me.rexsystems.rexMinions.logic.LevelTable;
import me.rexsystems.rexMinions.logic.UpgradeSet;
import me.rexsystems.rexMinions.util.TextParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MinionItems {

    private final RexMinions plugin;

    public MinionItems(RexMinions plugin) {
        this.plugin = plugin;
    }

    public ItemStack create(String typeId, int level) {
        return create(typeId, level, Set.of(), "");
    }

    public ItemStack create(String typeId, int level, Collection<String> upgrades, String skin) {
        MinionType type = plugin.types().get(typeId);
        int safeLevel = Math.max(1, level);
        if (type == null) {
            return new ItemStack(Material.ARMOR_STAND);
        }
        Map<String, String> tokens = tokens(type, safeLevel, upgrades);
        ItemStack item;
        if (type.itemTexture() != null && !type.itemTexture().isBlank()) {
            me.rexsystems.rexMinions.config.GearSpec spec = me.rexsystems.rexMinions.config.GearSpec.parse("texture:" + type.itemTexture());
            item = spec == null ? new ItemStack(type.material()) : spec.build();
        } else {
            item = new ItemStack(type.material() == null ? Material.ARMOR_STAND : type.material());
        }
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(TextParser.parse(TextParser.apply(type.itemName(), tokens))));
        List<Component> lore = new ArrayList<>();
        String upgradeLine = upgradeLine(upgrades);
        for (String line : type.lore()) {
            if (line.contains("{upgrades}")) {
                if (upgradeLine.isEmpty()) {
                    continue;
                }
                line = line.replace("{upgrades}", upgradeLine);
                lore.add(plain(TextParser.parse(TextParser.apply(line, tokens))));
                continue;
            }
            lore.add(plain(TextParser.parse(TextParser.apply(line, tokens))));
        }
        SkinList.Skin worn = plugin.skins().get(skin);
        if (worn != null && !SkinList.DEFAULT.equals(worn.id()) && skin != null && !skin.isBlank()) {
            lore.add(plain(TextParser.parse("<gray>Skin: " + worn.name())));
        }
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(plugin.keys().type, PersistentDataType.STRING, type.id());
        meta.getPersistentDataContainer().set(plugin.keys().level, PersistentDataType.INTEGER, safeLevel);
        String upgradeIds = UpgradeSet.write(upgrades);
        if (!upgradeIds.isEmpty()) {
            meta.getPersistentDataContainer().set(plugin.keys().upgrades, PersistentDataType.STRING, upgradeIds);
        }
        if (skin != null && !skin.isBlank()) {
            meta.getPersistentDataContainer().set(plugin.keys().skin, PersistentDataType.STRING, skin);
        }
        item.setItemMeta(meta);
        return item;
    }

    private String upgradeLine(Collection<String> upgrades) {
        if (upgrades == null || upgrades.isEmpty()) {
            return "";
        }
        List<String> names = new ArrayList<>();
        for (String id : upgrades) {
            UpgradeList.Upgrade upgrade = plugin.upgrades().get(id);
            names.add(upgrade == null ? id : TextParser.parsePlain(upgrade.name()));
        }
        return "<gray>Upgrades: <white>" + TextParser.escapeValue(String.join(", ", names));
    }

    public Map<String, String> tokens(MinionType type, int level, Collection<String> upgrades) {
        LevelTable.Level stats = type.levels().lookup(level);
        int slots = stats.storage() > 0 ? stats.storage() : plugin.config().storageSize();
        if (upgrades != null && upgrades.contains(UpgradeList.SUPER_STORAGE) && plugin.upgrades().get(UpgradeList.SUPER_STORAGE) != null) {
            slots = Math.min(54, slots + plugin.upgrades().get(UpgradeList.SUPER_STORAGE).extraSlots());
        }
        Map<String, String> tokens = new HashMap<>();
        tokens.put("level", Integer.toString(level));
        tokens.put("max-level", Integer.toString(type.levels().maxLevel()));
        tokens.put("range", Integer.toString(stats.range()));
        tokens.put("speed", Integer.toString(stats.speedTicks()));
        tokens.put("seconds", seconds(stats.speedTicks()));
        tokens.put("slots", Integer.toString(slots));
        tokens.put("actions", Integer.toString(plugin.config().actionsPerTick()));
        tokens.put("multiplier", String.format(Locale.ROOT, "%.2f", stats.multiplier()));
        tokens.put("type", type.name());
        return tokens;
    }

    public static String seconds(long ticks) {
        double value = ticks / 20.0;
        if (value == Math.floor(value)) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static Component plain(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
