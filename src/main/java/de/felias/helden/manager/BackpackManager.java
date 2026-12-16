package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class BackpackManager {

    public static final class Holder implements InventoryHolder {
        public final UUID id;
        private Inventory inventory;

        private Holder(UUID id) {
            this.id = id;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final Main plugin;
    /** Pro Rucksack genau ein Inventar, damit nichts dupliziert werden kann. */
    private final Map<UUID, Inventory> open = new HashMap<>();

    public BackpackManager(Main plugin) {
        this.plugin = plugin;
    }

    /** Öffnet den Rucksack in der Haupthand. */
    public void open(Player player) {
        ItemStack item = player.getInventory().getItemInMainHand();
        ItemMeta meta = item.getItemMeta();
        String stored = meta.getPersistentDataContainer().get(plugin.items().backpackKey(), PersistentDataType.STRING);
        UUID id;
        if (stored == null) {
            id = UUID.randomUUID();
            meta.getPersistentDataContainer().set(plugin.items().backpackKey(), PersistentDataType.STRING, id.toString());
            item.setItemMeta(meta);
            player.getInventory().setItemInMainHand(item);
        } else {
            id = UUID.fromString(stored);
        }
        Inventory inventory = open.computeIfAbsent(id, key -> {
            Holder holder = new Holder(key);
            holder.inventory = Bukkit.createInventory(holder, 27, Messages.component("§6Rucksack"));
            ItemStack[] contents = plugin.data().backpacks().get(key);
            if (contents != null) {
                holder.inventory.setContents(Arrays.copyOf(contents, 27));
            }
            return holder.inventory;
        });
        player.openInventory(inventory);
    }

    private void store(UUID id, Inventory inventory) {
        ItemStack[] contents = inventory.getContents();
        ItemStack[] copy = new ItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            copy[i] = contents[i] == null ? null : contents[i].clone();
        }
        plugin.data().backpacks().put(id, copy);
        plugin.data().markDirty();
    }

    public void storeOpen() {
        open.forEach(this::store);
    }

    public void handleClose(Holder holder, HumanEntity viewer) {
        store(holder.id, holder.getInventory());
        if (holder.getInventory().getViewers().stream().allMatch(v -> v.equals(viewer))) {
            open.remove(holder.id);
        }
        plugin.data().save();
    }

    public void closeAll() {
        storeOpen();
        for (Inventory inventory : new ArrayList<>(open.values())) {
            new ArrayList<>(inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }
        open.clear();
    }
}
