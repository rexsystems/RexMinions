package me.rexsystems.rexMinions.economy;

import me.rexsystems.rexMinions.RexMinions;
import me.rexsystems.rexMinions.util.Names;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Map;

/**
 * Pays and charges players. Vault money when economy.mode allows it and an economy is registered,
 * otherwise the currency item from config.yml.
 */
public final class Wallet {

    private final RexMinions plugin;
    private VaultHook vault;

    public Wallet(RexMinions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        vault = null;
        String mode = plugin.config().economyMode();
        if (mode.equals("item")) {
            return;
        }
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            if (mode.equals("vault")) {
                plugin.getLogger().warning("economy.mode is vault but Vault is not installed. Paying with " + plugin.config().currency() + " instead.");
            }
            return;
        }
        try {
            vault = VaultHook.find();
        } catch (Throwable failure) {
            vault = null;
        }
        if (vault == null && mode.equals("vault")) {
            plugin.getLogger().warning("Vault has no economy plugin registered. Paying with " + plugin.config().currency() + " instead.");
        } else if (vault != null) {
            plugin.getLogger().info("Using Vault economy " + vault.name() + ".");
        }
    }

    public boolean usesMoney() {
        return vault != null;
    }

    public String format(double amount) {
        if (vault != null) {
            return vault.format(amount);
        }
        Material currency = plugin.config().currency();
        return String.format(Locale.ROOT, "%.0f", Math.floor(amount)) + " " + Names.enumName(currency.name());
    }

    /**
     * Pays up to {@code amount}. With items only whole items are paid, at most 64 * 36 at once.
     * Returns what was paid.
     */
    public double pay(Player player, double amount) {
        if (amount <= 0) {
            return 0;
        }
        if (vault != null) {
            return vault.deposit(player, amount) ? amount : 0;
        }
        int whole = (int) Math.min(64L * 36, (long) Math.floor(amount));
        if (whole <= 0) {
            return 0;
        }
        Material currency = plugin.config().currency();
        int left = whole;
        while (left > 0) {
            int stack = Math.min(currency.getMaxStackSize(), left);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(currency, stack));
            for (ItemStack extra : leftover.values()) {
                player.getWorld().dropItem(player.getLocation(), extra);
            }
            left -= stack;
        }
        return whole;
    }

    public boolean has(Player player, double amount) {
        if (amount <= 0) {
            return true;
        }
        if (vault != null) {
            return vault.has(player, amount);
        }
        return count(player, plugin.config().currency()) >= Math.ceil(amount);
    }

    public boolean charge(Player player, double amount) {
        if (amount <= 0) {
            return true;
        }
        if (vault != null) {
            return vault.has(player, amount) && vault.withdraw(player, amount);
        }
        Material currency = plugin.config().currency();
        int need = (int) Math.ceil(amount);
        if (count(player, currency) < need) {
            return false;
        }
        player.getInventory().removeItem(new ItemStack(currency, need));
        return true;
    }

    private static int count(Player player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && stack.getType() == material && !stack.hasItemMeta()) {
                total += stack.getAmount();
            }
        }
        return total;
    }
}
