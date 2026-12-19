package me.rexsystems.rexMinions.config;

import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.logic.PriceBook;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PriceList {

    private final RexMinions plugin;
    private PriceBook<Material> book = new PriceBook<>(List.of());
    private double multiplier = 1.0;

    public PriceList(RexMinions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "prices.yml");
        if (!file.exists()) {
            plugin.saveResource("prices.yml", false);
        }
        List<Map<Material, Double>> sources = new ArrayList<>();
        List<String> order = plugin.getConfig().getStringList("economy.price-sources");
        if (order.isEmpty()) {
            order = List.of("file");
        }
        for (String source : order) {
            switch (source.toLowerCase(Locale.ROOT).trim()) {
                case "file" -> sources.add(readFile(file));
                case "rexshop" -> {
                    Map<Material, Double> shop = readRexShop();
                    if (!shop.isEmpty()) {
                        plugin.getLogger().info("Using " + shop.size() + " sell prices from RexShop.");
                    }
                    sources.add(shop);
                }
                default -> plugin.getLogger().warning("Unknown price source " + source + " in economy.price-sources.");
            }
        }
        this.book = new PriceBook<>(sources);
        this.multiplier = Math.max(0, plugin.getConfig().getDouble("economy.sell-multiplier", 1.0));
    }

    private Map<Material, Double> readFile(File file) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("prices");
        Map<Material, Double> loaded = new HashMap<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                double price = section.getDouble(key, 0);
                if (material != null && price > 0) {
                    loaded.put(material, price);
                }
            }
        }
        return loaded;
    }

    /** Reads sell prices from RexShop's shop.yml. The first item that sells a material wins, like /sell does. */
    private Map<Material, Double> readRexShop() {
        File file = new File(plugin.getDataFolder().getParentFile(), "RexShop/shop.yml");
        Map<Material, Double> loaded = new HashMap<>();
        if (!file.isFile()) {
            return loaded;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection categories = yaml.getConfigurationSection("categories");
        if (categories == null) {
            return loaded;
        }
        for (String category : categories.getKeys(false)) {
            ConfigurationSection items = categories.getConfigurationSection(category + ".items");
            if (items == null) {
                continue;
            }
            for (String itemId : items.getKeys(false)) {
                ConfigurationSection item = items.getConfigurationSection(itemId);
                if (item == null) {
                    continue;
                }
                Material material = Material.matchMaterial(item.getString("material", itemId));
                double sell = item.getDouble("sell", 0);
                if (material != null && sell > 0) {
                    loaded.putIfAbsent(material, sell);
                }
            }
        }
        return loaded;
    }

    /** Price of one item including economy.sell-multiplier. 0 means it can't be sold. */
    public double price(Material material) {
        return book.multiplied(material, multiplier);
    }
}
