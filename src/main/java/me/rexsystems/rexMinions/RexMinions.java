package me.rexsystems.rexMinions;

import me.rexsystems.rexMinions.action.Processing;
import me.rexsystems.rexMinions.command.MinionsCommand;
import me.rexsystems.rexMinions.config.ConfigManager;
import me.rexsystems.rexMinions.config.FuelList;
import me.rexsystems.rexMinions.config.PriceList;
import me.rexsystems.rexMinions.config.SkinList;
import me.rexsystems.rexMinions.config.TypeRegistry;
import me.rexsystems.rexMinions.config.UpgradeList;
import me.rexsystems.rexMinions.economy.Wallet;
import me.rexsystems.rexMinions.gui.MinionMenus;
import me.rexsystems.rexMinions.hook.Protection;
import me.rexsystems.rexMinions.listener.MinionListener;
import me.rexsystems.rexMinions.minion.Keys;
import me.rexsystems.rexMinions.minion.MinionItems;
import me.rexsystems.rexMinions.minion.MinionService;
import me.rexsystems.rexMinions.papi.RexMinionsPlaceholders;
import me.rexsystems.rexMinions.storage.MinionDatabase;
import me.rexsystems.rexMinions.util.MessageService;
import me.rexsystems.rexMinions.util.Placeholders;
import me.rexsystems.rexMinions.util.Sounds;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;

public final class RexMinions extends JavaPlugin {

    private static final int BSTATS_PLUGIN_ID = 35275;

    private ConfigManager configManager;
    private TypeRegistry types;
    private PriceList prices;
    private FuelList fuels;
    private SkinList skins;
    private UpgradeList upgrades;
    private Processing processing;
    private Wallet wallet;
    private Keys keys;
    private MinionDatabase database;
    private MinionItems items;
    private MinionService minions;
    private MinionMenus menus;
    private Protection protection;
    private RexMinionsPlaceholders placeholders;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.configManager.load();
        this.types = new TypeRegistry(this);
        this.prices = new PriceList(this);
        this.fuels = new FuelList(this);
        this.skins = new SkinList(this);
        this.upgrades = new UpgradeList(this);
        this.processing = new Processing();
        this.wallet = new Wallet(this);
        loadFiles();
        this.keys = new Keys(this);
        this.items = new MinionItems(this);
        this.database = new MinionDatabase(this);
        try {
            this.database.open();
        } catch (Exception failure) {
            getLogger().severe("Could not open minions.db: " + failure.getMessage());
        }
        this.protection = Protection.create(getLogger());
        this.minions = new MinionService(this);
        this.minions.load();
        this.menus = new MinionMenus(this);

        getServer().getPluginManager().registerEvents(new MinionListener(this), this);

        MinionsCommand command = new MinionsCommand(this);
        PluginCommand pluginCommand = getCommand("rexminions");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            this.placeholders = new RexMinionsPlaceholders(this);
            this.placeholders.register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        // Economy plugins and recipes from other plugins are ready once the server has started.
        Bukkit.getGlobalRegionScheduler().run(this, task -> {
            wallet.load();
            processing.loadRecipes();
        });

        Metrics metrics = new Metrics(this, BSTATS_PLUGIN_ID);
        metrics.addCustomChart(new SingleLineChart("placed_minions", () -> minions.all().size()));
        metrics.addCustomChart(new SimplePie("economy_mode", () -> wallet.usesMoney() ? "vault" : "item"));
        getLogger().info("RexMinions enabled.");
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.captureOpen();
        }
        if (minions != null) {
            minions.shutdown();
        }
        if (database != null) {
            database.close();
        }
        if (placeholders != null) {
            placeholders.unregister();
        }
        getLogger().info("RexMinions disabled.");
    }

    private void loadFiles() {
        types.load();
        prices.load();
        fuels.load();
        skins.load();
        upgrades.load();
    }

    public void reloadFiles() {
        configManager.load();
        loadFiles();
        wallet.load();
        processing.loadRecipes();
        if (minions != null) {
            minions.refreshAll();
        }
    }

    public ConfigManager config() {
        return configManager;
    }

    public TypeRegistry types() {
        return types;
    }

    public PriceList prices() {
        return prices;
    }

    public FuelList fuels() {
        return fuels;
    }

    public SkinList skins() {
        return skins;
    }

    public UpgradeList upgrades() {
        return upgrades;
    }

    public Processing processing() {
        return processing;
    }

    public Wallet wallet() {
        return wallet;
    }

    public Keys keys() {
        return keys;
    }

    public MinionDatabase database() {
        return database;
    }

    public MinionItems items() {
        return items;
    }

    public MinionService minions() {
        return minions;
    }

    public MinionMenus menus() {
        return menus;
    }

    public Protection protection() {
        return protection;
    }

    public void message(CommandSender sender, String path, Map<String, String> tokens) {
        String text = configManager.prefixed(path);
        if (text.isBlank()) {
            return;
        }
        if (sender instanceof Player player) {
            text = Placeholders.apply(player, text);
        }
        MessageService.send(sender, text, tokens == null ? Map.of() : tokens);
    }

    public void sound(Player player, String path) {
        if (player == null) {
            return;
        }
        Sounds.play(player.getLocation(), configManager.sound(path), Map.of(), configManager.soundVolume(), configManager.soundPitch());
    }
}
