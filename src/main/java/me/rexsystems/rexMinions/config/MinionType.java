package me.rexsystems.rexMinions.config;

import me.rexsystems.rexMinions.logic.LevelTable;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.List;
import java.util.Set;

public record MinionType(
        String id,
        String kind,
        boolean enabled,
        String name,
        String itemName,
        Material material,
        String itemTexture,
        GearSpec helmet,
        GearSpec chestplate,
        GearSpec leggings,
        GearSpec boots,
        GearSpec hand,
        List<String> lore,
        LevelTable levels,
        Set<Material> generators,
        boolean leaveBottom,
        boolean replantSapling,
        String targets,
        Set<EntityType> targetList,
        boolean skipNamed,
        boolean skipBabies,
        boolean keepXp,
        Set<Material> whitelist,
        List<Catch> loot
) {

    /** One line of the fisher loot table. */
    public record Catch(Material item, int amount, double weight, boolean treasure) {
    }

    public MinionType {
        lore = List.copyOf(lore);
        generators = Set.copyOf(generators);
        targetList = Set.copyOf(targetList);
        whitelist = Set.copyOf(whitelist);
        loot = List.copyOf(loot);
    }

    /** Which built-in behaviour drives this type. A file named farmer2.yml can say kind: farmer. */
    public String behaviour() {
        return kind == null || kind.isBlank() ? id : kind;
    }

    /** Miner, lumber and farmer use a tool when settings.require-tool is true. */
    public boolean usesTool() {
        return switch (behaviour()) {
            case "miner", "lumber", "farmer" -> true;
            default -> false;
        };
    }
}
