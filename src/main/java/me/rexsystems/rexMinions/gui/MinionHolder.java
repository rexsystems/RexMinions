package me.rexsystems.rexMinions.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MinionHolder implements InventoryHolder {

    public enum Kind {
        MAIN,
        STORAGE,
        SKINS,
        LIST
    }

    private final UUID minionId;
    private final Kind kind;
    private final int page;
    private final Map<Integer, String> actions = new HashMap<>();
    private Inventory inventory;
    private boolean captured;

    public MinionHolder(UUID minionId, Kind kind) {
        this(minionId, kind, 0);
    }

    public MinionHolder(UUID minionId, Kind kind, int page) {
        this.minionId = minionId;
        this.kind = kind;
        this.page = Math.max(0, page);
    }

    public UUID minionId() {
        return minionId;
    }

    public Kind kind() {
        return kind;
    }

    public int page() {
        return page;
    }

    /** What clicking a slot does, for menus whose content is built at open time (skins, list). */
    public void action(int slot, String action) {
        actions.put(slot, action);
    }

    public String action(int slot) {
        return actions.get(slot);
    }

    /** True the first time only, so items in input slots are taken back exactly once. */
    public synchronized boolean claimCapture() {
        if (captured) {
            return false;
        }
        captured = true;
        return true;
    }

    public void attach(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
