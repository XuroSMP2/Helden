package de.felias.helden.listener;

import de.felias.helden.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Join, Quit und Combat-Log. */
public final class PlayerQuitListener implements Listener {

    private final Main plugin;
    private final Set<UUID> exemptKicks = new HashSet<>();

    public PlayerQuitListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.initPlayer(player);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.playtime().kickIfExpired(player);
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKick(PlayerKickEvent event) {
        // Kicks durch Admins oder Plugins sind keine Flucht
        switch (event.getCause()) {
            case KICK_COMMAND, PLUGIN, WHITELIST, BANNED, IP_BANNED, RESTART_COMMAND ->
                    exemptKicks.add(event.getPlayer().getUniqueId());
            default -> { }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        boolean exempt = exemptKicks.remove(player.getUniqueId()) || Bukkit.isStopping();
        if (!exempt && plugin.data().isRunning() && plugin.combat().isTagged(player)
                && !player.isDead() && plugin.hearts().isAlive(player)) {
            punish(player);
        }
        plugin.combat().remove(player);
        plugin.data().markDirty();
    }

    private void punish(Player player) {
        UUID id = player.getUniqueId();
        UUID opponentId = plugin.combat().opponent(player);
        Player opponent = opponentId == null ? null : Bukkit.getPlayer(opponentId);

        // Zuerst schließen: Items vom Mauszeiger und Crafting-Feld wandern zurück ins Inventar
        player.closeInventory();
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && !stack.getType().isAir()) {
                items.add(stack.clone());
            }
        }
        // Krone geht an den Gegner
        if (opponent != null && plugin.hearts().wearsCrown(player)) {
            ItemStack crown = player.getInventory().getHelmet().clone();
            items.remove(crown);
            player.getInventory().setHelmet(null);
            opponent.getInventory().addItem(crown).values()
                    .forEach(rest -> opponent.getWorld().dropItemNaturally(opponent.getLocation(), rest));
            plugin.messages().broadcast("crown_taken", "player", opponent.getName());
        }
        if (!items.isEmpty()) {
            if (!plugin.getConfig().getBoolean("death_cache_enabled", true)
                    || !plugin.caches().create(player, items)) {
                items.forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
        }
        player.getInventory().clear();
        player.setLevel(0);
        player.setExp(0);
        plugin.data().player(id).pendingRespawn = true;

        plugin.messages().broadcast("combat_log", "player", player.getName());
        plugin.hearts().lose(id, 1);
        if (opponentId != null) {
            plugin.headhunt().handleKill(opponentId, id);
        }
        plugin.links().killPartner(player, true);
        plugin.data().save();
    }
}
