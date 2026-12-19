package me.rexsystems.rexMinions.config;

import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.logic.LevelTable;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class TypeRegistry {

    public static final List<String> IDS = List.of(
            "slayer",
            "miner",
            "collector",
            "fisher",
            "farmer",
            "seller",
            "lumber"
    );

    private final RexMinions plugin;
    private Map<String, MinionType> types = Map.of();

    public TypeRegistry(RexMinions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File folder = new File(plugin.getDataFolder(), "types");
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("Could not create " + folder.getAbsolutePath());
        }
        for (String id : IDS) {
            File file = new File(folder, id + ".yml");
            if (file.exists()) {
                continue;
            }
            plugin.saveResource("types/" + id + ".yml", false);
        }
        Map<String, MinionType> loaded = new LinkedHashMap<>();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files != null) {
            java.util.Arrays.sort(files);
            for (File file : files) {
                String id = file.getName().substring(0, file.getName().length() - 4).toLowerCase(Locale.ROOT);
                try {
                    MinionType type = read(id, YamlConfiguration.loadConfiguration(file));
                    loaded.put(id, type);
                    if (type.levels().maxLevel() <= 3 && type.levels().rows().stream().allMatch(row -> row.cost() == 0)) {
                        plugin.getLogger().info("types/" + file.getName() + " has no upgrade costs. Delete it to get the 10-level default, or add cost: values.");
                    }
                } catch (RuntimeException failure) {
                    plugin.getLogger().warning("Skipped type file " + file.getName() + ": " + failure.getMessage());
                }
            }
        }
        this.types = Collections.unmodifiableMap(loaded);
    }

    public MinionType get(String id) {
        if (id == null) {
            return null;
        }
        return types.get(id.toLowerCase(Locale.ROOT));
    }

    public List<String> ids() {
        return List.copyOf(types.keySet());
    }

    private MinionType read(String id, YamlConfiguration yaml) {
        List<LevelTable.Level> levels = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection("levels");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                int level;
                try {
                    level = Integer.parseInt(key.trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                ConfigurationSection row = section.getConfigurationSection(key);
                if (row == null) {
                    continue;
                }
                levels.add(new LevelTable.Level(
                        level,
                        row.getInt("speed-ticks", 100),
                        row.getInt("range", 3),
                        row.getInt("storage", 0),
                        row.getDouble("cost", 0),
                        row.getDouble("multiplier", 1.0)
                ));
            }
        }
        List<MinionType.Catch> loot = new ArrayList<>();
        for (Map<?, ?> entry : yaml.getMapList("loot")) {
            Material item = Material.matchMaterial(String.valueOf(entry.get("item")));
            if (item == null || item.isAir()) {
                continue;
            }
            loot.add(new MinionType.Catch(
                    item,
                    Math.max(1, number(entry.get("amount"), 1).intValue()),
                    Math.max(0, number(entry.get("weight"), 1).doubleValue()),
                    Boolean.parseBoolean(String.valueOf(entry.get("treasure")))
            ));
        }
        Set<EntityType> targetList = new LinkedHashSet<>();
        for (String name : yaml.getStringList("target-list")) {
            try {
                targetList.add(EntityType.valueOf(name.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("types/" + id + ".yml: unknown entity type " + name);
            }
        }
        return new MinionType(
                id,
                yaml.getString("kind", id).toLowerCase(Locale.ROOT),
                yaml.getBoolean("enabled", true),
                yaml.getString("name", id),
                yaml.getString("item-name", yaml.getString("name", id)),
                material(yaml.getString("material"), Material.ARMOR_STAND),
                yaml.getString("item-texture", ""),
                GearSpec.parse(yaml.getString("helmet")),
                GearSpec.parse(yaml.getString("chestplate")),
                GearSpec.parse(yaml.getString("leggings")),
                GearSpec.parse(yaml.getString("boots")),
                GearSpec.parse(yaml.getString("hand")),
                yaml.getStringList("lore"),
                LevelTable.of(levels),
                materials(yaml.getStringList("generators")),
                yaml.getBoolean("leave-bottom", true),
                yaml.getBoolean("replant", false),
                yaml.getString("targets", "hostile").toLowerCase(Locale.ROOT),
                targetList,
                yaml.getBoolean("skip-named", true),
                yaml.getBoolean("skip-babies", true),
                yaml.getBoolean("keep-xp", true),
                materials(yaml.getStringList("whitelist")),
                loot
        );
    }

    private static Set<Material> materials(List<String> names) {
        Set<Material> out = new LinkedHashSet<>();
        for (String name : names) {
            Material material = Material.matchMaterial(name.trim());
            if (material != null) {
                out.add(material);
            }
        }
        return out;
    }

    private static Number number(Object raw, Number fallback) {
        if (raw instanceof Number number) {
            return number;
        }
        if (raw == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(String.valueOf(raw));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material parsed = Material.matchMaterial(name.trim());
        return parsed == null || parsed.isAir() ? fallback : parsed;
    }
}
