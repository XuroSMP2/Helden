package de.felias.helden.listener;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import de.felias.helden.Main;
import de.felias.helden.manager.ItemManager.CustomItem;
import de.felias.helden.manager.LinkManager;
import de.felias.helden.manager.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Iterator;
import java.util.List;

public final class PlayerDeathListener implements Listener {

    private final Main plugin;

    public PlayerDeathListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        LinkManager.LinkedDeath linked = plugin.links().takeLinkedDeath(victim.getUniqueId());
        boolean sharedPvp = plugin.links().takeSharedPvp(victim.getUniqueId());

        Player killer = linked == null ? victim.getKiller() : null;
        if (victim.equals(killer)) {
            killer = null;
        }
        if (killer == null && linked == null && plugin.combat().isTagged(victim)
                && plugin.getConfig().getBoolean("combat_death_counts_as_pvp", false)) {
            killer = Bukkit.getPlayer(plugin.combat().opponent(victim));
        }
        boolean pvp = killer != null || sharedPvp || (linked != null && linked.pvp());
        plugin.combat().remove(victim);

        if (!plugin.data().isRunning() || !plugin.hearts().isAlive(victim)) {
            return;
        }

        boolean saved = pvp && consumeLifeSaver(event);
        boolean linkedMode = plugin.links().active() && plugin.links().partnerId(victim.getUniqueId()) != null;

        int loss = 0;
        if (pvp ? plugin.getConfig().getBoolean("pvp_heart_loss", true)
                : plugin.getConfig().getBoolean("pve_heart_loss", false)) {
            loss = 1;
        }
        if (linkedMode && plugin.getConfig().getBoolean("helden2.linked_death_always_costs_heart", true)) {
            loss = 1;
        }

        boolean stolen = killer != null && usedSoulStealer(victim, killer);
        if (stolen) {
            loss++;
        }
        if (saved) {
            loss = 0;
            plugin.messages().send(victim, "life_saver");
        }

        transferCrown(event, killer);

        if (pvp && plugin.getConfig().getBoolean("death_cache_enabled", true)
                && !event.getKeepInventory() && !event.getDrops().isEmpty()
                && plugin.caches().create(victim, event.getDrops())) {
            event.getDrops().clear();
        }

        plugin.hearts().lose(victim.getUniqueId(), loss);

        if (killer != null) {
            if (stolen) {
                plugin.hearts().gain(killer.getUniqueId(), plugin.hearts().maxHearts());
                plugin.messages().broadcast("soul_stealer",
                        "player", killer.getName(), "target", victim.getName());
            }
            plugin.headhunt().handleKill(killer.getUniqueId(), victim.getUniqueId());
        }

        if (linked == null) {
            plugin.links().killPartner(victim, pvp);
        }
    }

    private boolean consumeLifeSaver(PlayerDeathEvent event) {
        List<ItemStack> source = event.getKeepInventory()
                ? java.util.Arrays.asList(event.getEntity().getInventory().getContents())
                : event.getDrops();
        for (Iterator<ItemStack> it = source.iterator(); it.hasNext(); ) {
            ItemStack stack = it.next();
            if (plugin.items().is(stack, CustomItem.LIFE_SAVER)) {
                if (stack.getAmount() > 1 || event.getKeepInventory()) {
                    stack.setAmount(stack.getAmount() - 1);
                } else {
                    it.remove();
                }
                return true;
            }
        }
        return false;
    }

    /** Zählt nur, wenn der tödliche Treffer ein Nahkampfschlag mit dem Schwert war. */
    private boolean usedSoulStealer(Player victim, Player killer) {
        if (!plugin.getConfig().getBoolean("soul_stealer_enabled", true)
                || !(victim.getLastDamageCause() instanceof EntityDamageByEntityEvent damage)
                || !damage.getDamager().equals(killer)
                || !plugin.items().is(killer.getInventory().getItemInMainHand(), CustomItem.SOUL_STEALER)) {
            return false;
        }
        PlayerData pd = plugin.data().player(killer.getUniqueId());
        long now = System.currentTimeMillis();
        if (now < pd.stealerCooldownUntil) {
            return false;
        }
        pd.stealerCooldownUntil = now + plugin.getConfig().getInt("soul_stealer_cooldown", 60) * 1000L;
        return true;
    }

    /** Die getragene Krone geht direkt an den Killer. */
    private void transferCrown(PlayerDeathEvent event, Player killer) {
        if (killer == null || !plugin.hearts().wearsCrown(event.getEntity())) {
            return;
        }
        PlayerInventory victim = event.getEntity().getInventory();
        ItemStack crown = victim.getHelmet().clone();
        if (event.getKeepInventory()) {
            victim.setHelmet(null);
        } else {
            event.getDrops().remove(crown);
        }
        PlayerInventory inventory = killer.getInventory();
        if (inventory.getHelmet() == null) {
            inventory.setHelmet(crown);
        } else {
            inventory.addItem(crown).values()
                    .forEach(rest -> killer.getWorld().dropItemNaturally(killer.getLocation(), rest));
        }
        plugin.messages().broadcast("crown_taken", "player", killer.getName());
    }

    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        Player player = event.getPlayer();
        plugin.hearts().apply(player);
        if (!plugin.data().isStarted()) {
            return;
        }
        if (!plugin.hearts().isAlive(player)) {
            player.setGameMode(GameMode.SPECTATOR);
        } else {
            plugin.data().player(player.getUniqueId()).restoreMode = false;
            if (player.getGameMode() == GameMode.SPECTATOR) {
                // Wurde auf dem Todesbildschirm wiederbelebt
                player.setGameMode(GameMode.SURVIVAL);
            }
            plugin.hearts().fullHeal(player);
        }
    }
}
