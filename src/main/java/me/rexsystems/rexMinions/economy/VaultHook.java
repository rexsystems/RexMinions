package me.rexsystems.rexMinions.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Only loaded when Vault is installed, so the class never breaks servers without it. */
final class VaultHook {

    private final Economy economy;

    private VaultHook(Economy economy) {
        this.economy = economy;
    }

    static VaultHook find() {
        RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (provider == null || provider.getProvider() == null) {
            return null;
        }
        return new VaultHook(provider.getProvider());
    }

    boolean deposit(OfflinePlayer player, double amount) {
        return economy.depositPlayer(player, amount).transactionSuccess();
    }

    boolean has(OfflinePlayer player, double amount) {
        return economy.has(player, amount);
    }

    boolean withdraw(OfflinePlayer player, double amount) {
        return economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    String format(double amount) {
        try {
            return economy.format(amount);
        } catch (Throwable ignored) {
            return String.format(java.util.Locale.ROOT, "%.2f", amount);
        }
    }

    String name() {
        return economy.getName();
    }
}
