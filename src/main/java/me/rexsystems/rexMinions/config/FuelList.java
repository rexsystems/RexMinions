package me.rexsystems.rexMinions.config;

import me.rexsystems.rexMinions.RexMinions;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FuelList {

    public record Fuel(Material material, long millis, double speed) {
    }

    private final RexMinions plugin;
    private Map<Material, Fuel> fuels = Map.of();

    public FuelList(RexMinions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        Map<Material, Fuel> loaded = new LinkedHashMap<>();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("fuel.items");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                ConfigurationSection row = section.getConfigurationSection(key);
                if (material == null || material.isAir() || row == null) {
                    continue;
                }
                long seconds = Math.max(1, row.getLong("seconds", 60));
                double speed = Math.max(0.1, row.getDouble("speed", 1.0));
                loaded.put(material, new Fuel(material, seconds * 1000L, speed));
            }
        }
        this.fuels = Collections.unmodifiableMap(loaded);
    }

    public boolean enabled() {
        return plugin.getConfig().getBoolean("fuel.enabled", true);
    }

    public boolean required() {
        return enabled() && plugin.getConfig().getBoolean("fuel.required", false);
    }

    public Fuel of(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        return fuels.get(item.getType());
    }

    public boolean isFuel(ItemStack item) {
        return of(item) != null;
    }
}
