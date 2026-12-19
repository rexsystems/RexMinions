package me.rexsystems.rexMinions.config;

import me.rexsystems.rexMinions.RexMinions;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UpgradeList {

    public static final String AUTO_SMELT = "auto-smelt";
    public static final String COMPACTOR = "compactor";
    public static final String AUTO_SELL = "auto-sell";
    public static final String SUPER_STORAGE = "super-storage";
    public static final List<String> IDS = List.of(AUTO_SMELT, COMPACTOR, AUTO_SELL, SUPER_STORAGE);

    public record Upgrade(String id, boolean enabled, double cost, String permission, Material icon,
                          String name, List<String> lore, int extraSlots) {
    }

    private final RexMinions plugin;
    private Map<String, Upgrade> upgrades = Map.of();

    public UpgradeList(RexMinions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        Map<String, Upgrade> loaded = new LinkedHashMap<>();
        for (String id : IDS) {
            ConfigurationSection row = plugin.getConfig().getConfigurationSection("upgrades." + id);
            if (row == null) {
                continue;
            }
            Material icon = Material.matchMaterial(row.getString("icon", "PAPER"));
            loaded.put(id, new Upgrade(
                    id,
                    row.getBoolean("enabled", true),
                    Math.max(0, row.getDouble("cost", 0)),
                    row.getString("permission", ""),
                    icon == null || icon.isAir() ? Material.PAPER : icon,
                    row.getString("name", id),
                    row.getStringList("lore"),
                    Math.max(0, row.getInt("extra-slots", 0))
            ));
        }
        this.upgrades = Collections.unmodifiableMap(loaded);
    }

    public Upgrade get(String id) {
        return id == null ? null : upgrades.get(id);
    }

    public boolean active(String id) {
        Upgrade upgrade = get(id);
        return upgrade != null && upgrade.enabled();
    }
}
