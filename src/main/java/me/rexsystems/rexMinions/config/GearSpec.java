package me.rexsystems.rexMinions.config;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * One piece of minion gear from a config line: {@code MATERIAL}, {@code LEATHER_CHESTPLATE:#3A7BD5}
 * or {@code texture:<base64>} for a player head with a custom skin.
 */
public record GearSpec(Material material, Color color, String texture) {

    public static GearSpec parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if (value.toLowerCase(Locale.ROOT).startsWith("texture:")) {
            String texture = value.substring("texture:".length()).trim();
            return texture.isEmpty() ? null : new GearSpec(Material.PLAYER_HEAD, null, texture);
        }
        String name = value;
        Color color = null;
        int colon = value.indexOf(':');
        if (colon > 0) {
            name = value.substring(0, colon);
            color = parseColor(value.substring(colon + 1));
        }
        Material material = Material.matchMaterial(name.trim());
        if (material == null || material.isAir()) {
            return null;
        }
        return new GearSpec(material, color, null);
    }

    static Color parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String hex = raw.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6) {
            return null;
        }
        try {
            return Color.fromRGB(Integer.parseInt(hex, 16));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public ItemStack build() {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (color != null && meta instanceof LeatherArmorMeta leather) {
            leather.setColor(color);
        }
        if (texture != null && meta instanceof SkullMeta skull) {
            try {
                UUID id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
                PlayerProfile profile = Bukkit.createProfile(id, null);
                profile.setProperty(new ProfileProperty("textures", texture));
                skull.setPlayerProfile(profile);
            } catch (Throwable ignored) {
                // A broken texture still gives a plain head.
            }
        }
        item.setItemMeta(meta);
        return item;
    }
}
