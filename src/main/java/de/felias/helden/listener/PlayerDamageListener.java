package de.felias.helden.listener;

import de.felias.helden.Main;
import org.bukkit.GameMode;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;

/** Combat-Markierung und Link-Schaden. */
public final class PlayerDamageListener implements Listener {

    private final Main plugin;

    public PlayerDamageListener(Main plugin) {
        this.plugin = plugin;
    }

    private static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) {
            return player;
        }
        if (damager instanceof TNTPrimed tnt && tnt.getSource() instanceof Player player) {
            return player;
        }
        if (damager instanceof Tameable pet && pet.getOwner() instanceof Player player) {
            return player;
        }
        return null;
    }

    private static boolean playing(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !plugin.data().isRunning() || !playing(victim)) {
            return;
        }
        Player attacker = event instanceof EntityDamageByEntityEvent byEntity
                ? attacker(byEntity.getDamager()) : null;
        boolean pvp = attacker != null && !attacker.equals(victim);
        if (pvp && playing(attacker)) {
            plugin.combat().tag(victim, attacker);
            plugin.combat().tag(attacker, victim);
        }
        plugin.links().shareDamage(victim, Math.min(event.getFinalDamage(), victim.getHealth()), pvp);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player) {
            double missing = plugin.hearts().maxHealthOf(player) - player.getHealth();
            plugin.links().shareHeal(player, Math.min(event.getAmount(), Math.max(0, missing)));
        }
    }
}
