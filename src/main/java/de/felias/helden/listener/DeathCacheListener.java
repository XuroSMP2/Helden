package de.felias.helden.listener;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import de.felias.helden.Main;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Looten und Schutz der Todes-Köpfe. */
public final class DeathCacheListener implements Listener {

    private final Main plugin;

    public DeathCacheListener(Main plugin) {
        this.plugin = plugin;
    }

    private boolean mayLoot(Player player) {
        return player.getGameMode() != GameMode.SPECTATOR && !player.isDead();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (plugin.caches().isCache(event.getBlock())) {
            event.setCancelled(true);
            if (mayLoot(event.getPlayer())) {
                plugin.caches().loot(event.getPlayer(), event.getBlock());
            }
        }
    }

    // NORMAL: läuft vor den Item-Listenern, damit Looten Vorrang hat
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY
                || !plugin.caches().isCache(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true);
        if (mayLoot(event.getPlayer())) {
            plugin.caches().loot(event.getPlayer(), event.getClickedBlock());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(plugin.caches()::isCache);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(plugin.caches()::isCache);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (plugin.caches().isCache(event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDestroy(BlockDestroyEvent event) {
        if (plugin.caches().isCache(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(plugin.caches()::isCache)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (plugin.caches().isCache(event.getBlock())) {
            event.setCancelled(true);
        }
    }
}
