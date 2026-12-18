package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class HeartManager {

    private final Main plugin;
    private final Set<UUID> glowing = new HashSet<>();
    private final Attribute maxHealth;

    public HeartManager(Main plugin) {
        this.plugin = plugin;
        // Der Name des Attributs hat sich in 1.21.3 geändert, deshalb über die Registry
        Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("max_health"));
        if (attribute == null) {
            attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic.max_health"));
        }
        this.maxHealth = attribute;
    }

    public int startHearts() {
        return Math.max(1, plugin.getConfig().getInt("start_hearts", 3));
    }

    public int maxHearts() {
        return Math.max(startHearts(), plugin.getConfig().getInt("max_hearts", 10));
    }

    public int get(UUID uuid) {
        int hearts = plugin.data().player(uuid).hearts;
        return hearts < 0 ? startHearts() : hearts;
    }

    public boolean isAlive(Player player) {
        return !plugin.data().player(player.getUniqueId()).eliminated;
    }

    public boolean wearsCrown(Player player) {
        return plugin.getConfig().getBoolean("crown_enabled", true)
                && plugin.items().is(player.getInventory().getHelmet(), ItemManager.CustomItem.CROWN);
    }

    /** Setzt die maximalen Lebenspunkte passend zu den Herzen. */
    public void apply(Player player) {
        if (!plugin.data().isStarted()) {
            return;
        }
        int hearts = Math.max(1, get(player.getUniqueId()));
        AttributeInstance attribute = player.getAttribute(maxHealth);
        if (attribute == null) {
            return;
        }
        if (attribute.getBaseValue() != hearts * 2.0) {
            attribute.setBaseValue(hearts * 2.0);
        }
        if (!player.isDead() && player.getHealth() > attribute.getValue()) {
            player.setHealth(attribute.getValue());
        }
    }

    public double maxHealthOf(Player player) {
        AttributeInstance attribute = player.getAttribute(maxHealth);
        return attribute == null ? 20.0 : attribute.getValue();
    }

    public void fullHeal(Player player) {
        if (!player.isDead()) {
            player.setHealth(maxHealthOf(player));
        }
    }

    public void tickCrown(Player player) {
        boolean crown = wearsCrown(player);
        if (crown) {
            player.setGlowing(true);
            glowing.add(player.getUniqueId());
            // Das Extra-Herz der Krone erscheint als eigenes (Absorption-)Herz neben den normalen
            if (!player.isDead() && player.getAbsorptionAmount() < 2.0) {
                player.setAbsorptionAmount(2.0);
            }
        } else if (glowing.remove(player.getUniqueId())) {
            player.setGlowing(false);
            if (player.getAbsorptionAmount() <= 2.0) {
                player.setAbsorptionAmount(0);
            }
        }
        apply(player);
    }

    /** Ändert die Herzen und scheidet den Spieler bei 0 aus. */
    public void set(UUID uuid, int value) {
        PlayerData pd = plugin.data().player(uuid);
        int hearts = Math.max(0, Math.min(maxHearts(), value));
        pd.hearts = hearts;
        Player player = Bukkit.getPlayer(uuid);
        if (hearts == 0) {
            if (!pd.eliminated) {
                pd.eliminated = true;
                pd.target = null;
                plugin.messages().broadcast("eliminated", "player", pd.name);
                if (player != null) {
                    plugin.combat().remove(player);
                    if (!player.isDead()) {
                        player.setGameMode(GameMode.SPECTATOR);
                    }
                }
            }
        } else if (pd.eliminated) {
            pd.eliminated = false;
            pd.pendingRespawn = false;
            if (player == null) {
                pd.restoreMode = true;
            } else if (!player.isDead()) {
                player.teleport(respawnLocation(player));
                player.setGameMode(GameMode.SURVIVAL);
            }
        }
        if (player != null) {
            apply(player);
        }
        plugin.data().save();
    }

    public void lose(UUID uuid, int amount) {
        if (amount <= 0 || plugin.data().player(uuid).eliminated) {
            return;
        }
        set(uuid, get(uuid) - amount);
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            plugin.messages().send(player, "heart_lost", "amount", amount, "hearts", get(uuid));
        }
    }

    /** Gibt ein Herz, sofern die Obergrenze noch nicht erreicht ist. */
    public boolean gain(UUID uuid, int cap) {
        int current = get(uuid);
        if (plugin.data().player(uuid).eliminated || current >= Math.min(cap, maxHearts())) {
            return false;
        }
        set(uuid, current + 1);
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            plugin.messages().send(player, "heart_gained", "hearts", get(uuid));
        }
        return true;
    }

    public void revive(UUID uuid) {
        set(uuid, startHearts());
    }

    public Location respawnLocation(Player player) {
        Location location = player.getRespawnLocation();
        return location != null ? location : Bukkit.getWorlds().get(0).getSpawnLocation();
    }
}
