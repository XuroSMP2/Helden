package de.felias.helden.listener;

import de.felias.helden.Main;
import de.felias.helden.manager.ItemManager.CustomItem;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public final class GrapplingHookListener implements Listener {

    private static final double RANGE = 30;
    private static final double FLY_SPEED = 3;
    private static final int MAX_ATTACHED_TICKS = 200;
    private static final long COOLDOWN_MS = 1000;

    private final Main plugin;
    private final Map<UUID, Hook> hooks = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> noFallUntil = new HashMap<>();

    public GrapplingHookListener(Main plugin) {
        this.plugin = plugin;
    }

    private final class Hook extends BukkitRunnable {
        private final Player owner;
        private final Vector direction;
        private Location position;
        private Entity target;
        private boolean attached;
        private boolean pulling;
        private double travelled;
        private int ticks;
        private int pullTicks;

        private Hook(Player owner) {
            this.owner = owner;
            this.position = owner.getEyeLocation();
            this.direction = position.getDirection().normalize();
        }

        @Override
        public void run() {
            if (!owner.isOnline() || owner.isDead() || !owner.getWorld().equals(position.getWorld())
                    || !holdsHook(owner)) {
                release(owner);
                return;
            }
            if (!attached) {
                fly();
            } else {
                if (target != null) {
                    if (!target.isValid() || !target.getWorld().equals(owner.getWorld())) {
                        release(owner);
                        return;
                    }
                    position = target.getLocation().add(0, target.getHeight() / 2, 0);
                }
                ticks++;
                if (pulling) {
                    pull();
                } else if (ticks >= MAX_ATTACHED_TICKS || owner.getLocation().distance(position) > RANGE + 10) {
                    release(owner);
                    return;
                }
            }
            if (hooks.get(owner.getUniqueId()) == this) {
                drawRope();
            }
        }

        private void fly() {
            double step = Math.min(FLY_SPEED, RANGE - travelled);
            RayTraceResult result = position.getWorld().rayTrace(position, direction, step,
                    FluidCollisionMode.NEVER, true, 0.3,
                    entity -> entity instanceof LivingEntity && !entity.equals(owner)
                            && !(entity instanceof Player p && p.getGameMode() == GameMode.SPECTATOR));
            if (result != null) {
                position = result.getHitPosition().toLocation(position.getWorld());
                target = result.getHitEntity();
                attached = true;
                owner.playSound(owner.getLocation(), Sound.ENTITY_ARROW_HIT, 1f, 1.2f);
                return;
            }
            position.add(direction.clone().multiply(step));
            travelled += step;
            if (travelled >= RANGE) {
                release(owner);
            }
        }

        private void pull() {
            Vector delta = position.toVector().subtract(owner.getLocation().toVector());
            double distance = delta.length();
            if (distance < 1.8 || ++pullTicks > 50) {
                // Kleiner Schwung nach oben, um über Kanten zu kommen
                owner.setVelocity(owner.getVelocity().multiply(0.4).setY(0.35));
                release(owner);
                return;
            }
            double speed = Math.min(1.4, 0.35 + distance * 0.1);
            Vector wanted = delta.normalize().multiply(speed);
            wanted.setY(wanted.getY() + 0.08);
            owner.setVelocity(owner.getVelocity().multiply(0.3).add(wanted.multiply(0.7)));
            owner.setFallDistance(0);
            noFallUntil.put(owner.getUniqueId(), System.currentTimeMillis() + 3000);
        }

        private void drawRope() {
            Location from = owner.getEyeLocation().subtract(0, 0.4, 0);
            Vector line = position.toVector().subtract(from.toVector());
            double length = line.length();
            if (length < 0.5) {
                return;
            }
            Vector step = line.normalize().multiply(0.8);
            for (double d = 0; d < length; d += 0.8) {
                owner.getWorld().spawnParticle(Particle.CRIT, from.add(step), 1, 0, 0, 0, 0);
            }
        }
    }

    private boolean holdsHook(Player player) {
        return plugin.items().is(player.getInventory().getItemInMainHand(), CustomItem.GRAPPLING_HOOK);
    }

    private void release(Player player) {
        Hook hook = hooks.remove(player.getUniqueId());
        if (hook != null) {
            hook.cancel();
            cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + COOLDOWN_MS);
        }
    }

    public void clearAll() {
        hooks.values().forEach(BukkitRunnable::cancel);
        hooks.clear();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY
                || (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)
                || !plugin.items().is(event.getItem(), CustomItem.GRAPPLING_HOOK)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Hook hook = hooks.get(player.getUniqueId());
        if (hook != null) {
            if (hook.attached && !hook.pulling) {
                hook.pulling = true;
                player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.8f);
            }
            return;
        }
        if (cooldowns.getOrDefault(player.getUniqueId(), 0L) > System.currentTimeMillis()) {
            return;
        }
        hook = new Hook(player);
        hooks.put(player.getUniqueId(), hook);
        player.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.4f);
        hook.runTaskTimer(plugin, 0L, 1L);
    }

    /** Die normale Angel-Funktion ist beim Greifhaken aus. */
    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        var inventory = event.getPlayer().getInventory();
        if (holdsHook(event.getPlayer())
                || plugin.items().is(inventory.getItemInOffHand(), CustomItem.GRAPPLING_HOOK)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            release(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.LOW)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player) {
            Long until = noFallUntil.remove(player.getUniqueId());
            if (until != null && until > System.currentTimeMillis()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        release(event.getPlayer());
        noFallUntil.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        release(event.getEntity());
    }
}
