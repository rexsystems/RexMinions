package me.rexsystems.rexMinions.action;

import me.rexsystems.rexMinions.logic.Compaction;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Auto smelt and compactor transforms. Smelting follows the server's own furnace recipes. */
public final class Processing {

    private static final Map<Material, Compaction.Recipe<Material>> COMPACT = new EnumMap<>(Material.class);

    static {
        nine(Material.IRON_NUGGET, Material.IRON_INGOT);
        nine(Material.GOLD_NUGGET, Material.GOLD_INGOT);
        nine(Material.IRON_INGOT, Material.IRON_BLOCK);
        nine(Material.GOLD_INGOT, Material.GOLD_BLOCK);
        nine(Material.COPPER_INGOT, Material.COPPER_BLOCK);
        nine(Material.NETHERITE_INGOT, Material.NETHERITE_BLOCK);
        nine(Material.DIAMOND, Material.DIAMOND_BLOCK);
        nine(Material.EMERALD, Material.EMERALD_BLOCK);
        nine(Material.REDSTONE, Material.REDSTONE_BLOCK);
        nine(Material.LAPIS_LAZULI, Material.LAPIS_BLOCK);
        nine(Material.COAL, Material.COAL_BLOCK);
        nine(Material.RAW_IRON, Material.RAW_IRON_BLOCK);
        nine(Material.RAW_GOLD, Material.RAW_GOLD_BLOCK);
        nine(Material.RAW_COPPER, Material.RAW_COPPER_BLOCK);
        nine(Material.WHEAT, Material.HAY_BLOCK);
        nine(Material.MELON_SLICE, Material.MELON);
        nine(Material.DRIED_KELP, Material.DRIED_KELP_BLOCK);
        nine(Material.SLIME_BALL, Material.SLIME_BLOCK);
        nine(Material.BONE_MEAL, Material.BONE_BLOCK);
        four(Material.QUARTZ, Material.QUARTZ_BLOCK);
        four(Material.CLAY_BALL, Material.CLAY);
        four(Material.SNOWBALL, Material.SNOW_BLOCK);
        four(Material.HONEYCOMB, Material.HONEYCOMB_BLOCK);
        four(Material.AMETHYST_SHARD, Material.AMETHYST_BLOCK);
        four(Material.GLOWSTONE_DUST, Material.GLOWSTONE);
    }

    private static void nine(Material input, Material output) {
        COMPACT.put(input, new Compaction.Recipe<>(output, 9));
    }

    private static void four(Material input, Material output) {
        COMPACT.put(input, new Compaction.Recipe<>(output, 4));
    }

    private volatile Map<Material, Material> smelting = Map.of();

    /** Reads furnace recipes. Runs once at startup and on reload. */
    public void loadRecipes() {
        Map<Material, Material> found = new EnumMap<>(Material.class);
        try {
            Iterator<Recipe> recipes = Bukkit.recipeIterator();
            while (recipes.hasNext()) {
                Recipe recipe = recipes.next();
                if (!(recipe instanceof CookingRecipe<?> cooking)) {
                    continue;
                }
                if (!(cooking instanceof org.bukkit.inventory.FurnaceRecipe) && !(cooking instanceof org.bukkit.inventory.BlastingRecipe)) {
                    continue;
                }
                ItemStack result = cooking.getResult();
                if (result == null || result.getType().isAir() || result.hasItemMeta()) {
                    continue;
                }
                RecipeChoice choice = cooking.getInputChoice();
                if (choice instanceof RecipeChoice.MaterialChoice materials) {
                    for (Material input : materials.getChoices()) {
                        found.putIfAbsent(input, result.getType());
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fall through with whatever was found.
        }
        // Lumber with auto smelt would turn logs into charcoal, which is rarely wanted.
        found.keySet().removeIf(material -> org.bukkit.Tag.LOGS.isTagged(material));
        this.smelting = found;
    }

    public ItemStack smelt(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || stack.hasItemMeta()) {
            return stack;
        }
        Material result = smelting.get(stack.getType());
        if (result == null) {
            return stack;
        }
        return new ItemStack(result, stack.getAmount());
    }

    /** Compacts plain items in a storage list. Returns the new list, or the same list when nothing changed. */
    public static List<ItemStack> compact(List<ItemStack> items) {
        boolean changedAny = false;
        List<ItemStack> current = items;
        for (int pass = 0; pass < 3; pass++) {
            Map<Material, Integer> counts = new LinkedHashMap<>();
            for (ItemStack stack : current) {
                if (stack != null && !stack.hasItemMeta() && COMPACT.containsKey(stack.getType())) {
                    counts.merge(stack.getType(), stack.getAmount(), Integer::sum);
                }
            }
            Map<Material, Compaction.Step<Material>> plan = Compaction.plan(counts, COMPACT);
            if (plan.isEmpty()) {
                break;
            }
            changedAny = true;
            Map<Material, Integer> remove = new EnumMap<>(Material.class);
            List<ItemStack> outputs = new ArrayList<>();
            for (Compaction.Step<Material> step : plan.values()) {
                remove.put(step.input(), step.used());
                int made = step.made();
                while (made > 0) {
                    int size = Math.min(step.output().getMaxStackSize(), made);
                    outputs.add(new ItemStack(step.output(), size));
                    made -= size;
                }
            }
            List<ItemStack> next = new ArrayList<>();
            for (ItemStack stack : current) {
                if (stack == null) {
                    continue;
                }
                Integer toRemove = stack.hasItemMeta() ? null : remove.get(stack.getType());
                if (toRemove == null || toRemove <= 0) {
                    next.add(stack);
                    continue;
                }
                int take = Math.min(toRemove, stack.getAmount());
                remove.put(stack.getType(), toRemove - take);
                if (stack.getAmount() > take) {
                    ItemStack rest = stack.clone();
                    rest.setAmount(stack.getAmount() - take);
                    next.add(rest);
                }
            }
            next.addAll(outputs);
            current = merge(next);
        }
        return changedAny ? current : items;
    }

    /** Joins partial stacks of the same item. */
    public static List<ItemStack> merge(List<ItemStack> items) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack stack : items) {
            if (stack == null || stack.getType().isAir() || stack.getAmount() <= 0) {
                continue;
            }
            int amount = stack.getAmount();
            for (ItemStack existing : out) {
                if (amount <= 0) {
                    break;
                }
                if (!existing.isSimilar(stack)) {
                    continue;
                }
                int room = existing.getMaxStackSize() - existing.getAmount();
                int move = Math.min(room, amount);
                if (move > 0) {
                    existing.setAmount(existing.getAmount() + move);
                    amount -= move;
                }
            }
            while (amount > 0) {
                ItemStack created = stack.clone();
                int size = Math.min(created.getMaxStackSize(), amount);
                created.setAmount(size);
                out.add(created);
                amount -= size;
            }
        }
        return out;
    }
}
