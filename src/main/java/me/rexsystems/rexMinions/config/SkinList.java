package me.rexsystems.rexMinions.config;

import me.rexsystems.rexMinions.RexMinions;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SkinList {

    public static final String DEFAULT = "default";

    public record Skin(String id, String name, Material icon, String permission, double cost, Set<String> types,
                       GearSpec helmet, GearSpec chestplate, GearSpec leggings, GearSpec boots) {

        public boolean fits(String typeId) {
            return types.isEmpty() || types.contains(typeId);
        }
    }

    private final RexMinions plugin;
    private Map<String, Skin> skins = Map.of();

    public SkinList(RexMinions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "skins.yml");
        if (!file.exists()) {
            plugin.saveResource("skins.yml", false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        Map<String, Skin> loaded = new LinkedHashMap<>();
        loaded.put(DEFAULT, new Skin(DEFAULT, "<gray>Default", Material.ARMOR_STAND, "", 0, Set.of(), null, null, null, null));
        ConfigurationSection section = yaml.getConfigurationSection("skins");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection row = section.getConfigurationSection(key);
                if (row == null) {
                    continue;
                }
                String id = key.toLowerCase(Locale.ROOT);
                Material icon = Material.matchMaterial(row.getString("icon", "ARMOR_STAND"));
                List<String> types = row.getStringList("types");
                loaded.put(id, new Skin(
                        id,
                        row.getString("name", key),
                        icon == null || icon.isAir() ? Material.ARMOR_STAND : icon,
                        row.getString("permission", ""),
                        Math.max(0, row.getDouble("cost", 0)),
                        Set.copyOf(types.stream().map(type -> type.toLowerCase(Locale.ROOT)).toList()),
                        GearSpec.parse(row.getString("helmet")),
                        GearSpec.parse(row.getString("chestplate")),
                        GearSpec.parse(row.getString("leggings")),
                        GearSpec.parse(row.getString("boots"))
                ));
            }
        }
        this.skins = Collections.unmodifiableMap(loaded);
    }

    public Skin get(String id) {
        if (id == null || id.isBlank()) {
            return skins.get(DEFAULT);
        }
        return skins.get(id.toLowerCase(Locale.ROOT));
    }

    public List<Skin> all() {
        return List.copyOf(skins.values());
    }
}
