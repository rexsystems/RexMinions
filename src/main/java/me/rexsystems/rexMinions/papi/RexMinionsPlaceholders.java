package me.rexsystems.rexMinions.papi;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexMinions.RexMinions;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class RexMinionsPlaceholders extends PlaceholderExpansion {

    private final RexMinions plugin;

    public RexMinionsPlaceholders(RexMinions plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rexminions";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RexSystems";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("count")) {
            return Integer.toString(plugin.minions().count(player.getUniqueId()));
        }
        if (key.equals("limit")) {
            if (player instanceof Player online) {
                return Integer.toString(plugin.minions().limitOf(online));
            }
            return Integer.toString(plugin.config().defaultLimit());
        }
        if (key.equals("free")) {
            int limit = player instanceof Player online ? plugin.minions().limitOf(online) : plugin.config().defaultLimit();
            return Integer.toString(Math.max(0, limit - plugin.minions().count(player.getUniqueId())));
        }
        if (key.equals("balance")) {
            return plugin.wallet().format(plugin.minions().balanceOf(player.getUniqueId()));
        }
        if (key.equals("balance_raw")) {
            return String.format(Locale.ROOT, "%.2f", plugin.minions().balanceOf(player.getUniqueId()));
        }
        if (key.equals("earned") || key.equals("earned_raw") || key.equals("actions") || key.equals("items")) {
            double earned = 0;
            long actions = 0;
            long items = 0;
            for (var minion : plugin.minions().ownedBy(player.getUniqueId())) {
                earned += minion.statEarned();
                actions += minion.statActions();
                items += minion.statItems();
            }
            return switch (key) {
                case "earned" -> plugin.wallet().format(earned);
                case "earned_raw" -> String.format(Locale.ROOT, "%.2f", earned);
                case "actions" -> Long.toString(actions);
                default -> Long.toString(items);
            };
        }
        if (key.equals("highest_level")) {
            int highest = 0;
            for (var minion : plugin.minions().ownedBy(player.getUniqueId())) {
                highest = Math.max(highest, minion.level());
            }
            return Integer.toString(highest);
        }
        if (key.equals("server_total")) {
            return Integer.toString(plugin.minions().all().size());
        }
        if (key.startsWith("count_")) {
            String type = key.substring("count_".length());
            int count = 0;
            for (var minion : plugin.minions().ownedBy(player.getUniqueId())) {
                if (minion.typeId().equalsIgnoreCase(type)) {
                    count++;
                }
            }
            return Integer.toString(count);
        }
        return null;
    }
}
