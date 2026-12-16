package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Skull;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public final class DeathCacheManager {

    private final Main plugin;

    public DeathCacheManager(Main plugin) {
        this.plugin = plugin;
    }

    private static String key(Block block) {
        return block.getWorld().getName() + ";" + block.getX() + ";" + block.getY() + ";" + block.getZ();
    }

    public boolean isCache(Block block) {
        return block.getType() == Material.PLAYER_HEAD && plugin.data().caches().containsKey(key(block));
    }

    /** Speichert die Items in einem Kopf. false = kein Platz gefunden. */
    public boolean create(Player owner, List<ItemStack> items) {
        Block block = findSpot(owner.getLocation());
        if (block == null) {
            return false;
        }
        block.setType(Material.PLAYER_HEAD, false);
        if (block.getState() instanceof Skull skull) {
            skull.setOwnerProfile(owner.getPlayerProfile());
            skull.update(true, false);
        }
        List<ItemStack> copy = new ArrayList<>();
        items.forEach(item -> copy.add(item.clone()));
        plugin.data().caches().put(key(block), new DataManager.CacheEntry(owner.getName(), copy));
        plugin.data().save();
        plugin.messages().send(owner, "cache_created",
                "x", block.getX(), "y", block.getY(), "z", block.getZ());
        return true;
    }

    private Block findSpot(Location location) {
        World world = location.getWorld();
        int x = location.getBlockX();
        int z = location.getBlockZ();
        int y = location.getBlockY();
        if (y < world.getMinHeight()) {
            // Void-Tod: möglichst auf den höchsten Block an dieser Stelle
            y = Math.max(world.getHighestBlockYAt(x, z) + 1, 64);
        }
        y = Math.min(y, world.getMaxHeight() - 1);
        for (int radius = 0; radius <= 5; radius++) {
            for (int dy = 0; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (y + dy >= world.getMaxHeight()) {
                            continue;
                        }
                        Block block = world.getBlockAt(x + dx, y + dy, z + dz);
                        if (block.isEmpty() || block.isLiquid() || block.isReplaceable()) {
                            return block;
                        }
                    }
                }
            }
        }
        return null;
    }

    public void loot(Player player, Block block) {
        // Zuerst entfernen, damit niemand doppelt looten kann
        DataManager.CacheEntry entry = plugin.data().caches().remove(key(block));
        if (entry == null) {
            return;
        }
        block.setType(Material.AIR);
        Location drop = block.getLocation().add(0.5, 0.5, 0.5);
        for (ItemStack item : entry.items()) {
            if (item != null && !item.getType().isAir()) {
                player.getInventory().addItem(item).values()
                        .forEach(rest -> block.getWorld().dropItemNaturally(drop, rest));
            }
        }
        plugin.data().save();
        plugin.messages().send(player, "cache_looted", "player", entry.owner());
    }
}
