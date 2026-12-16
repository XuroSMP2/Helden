package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Helden 2: geteilter Schaden, geteilte Heilung, gemeinsamer Tod. */
public final class LinkManager {

    /** Tod, der durch den Link ausgelöst wird. */
    public record LinkedDeath(boolean pvp) { }

    private final Main plugin;
    private final Map<UUID, LinkedDeath> linkedDeaths = new HashMap<>();
    private final Set<UUID> sharedPvp = new HashSet<>();

    public LinkManager(Main plugin) {
        this.plugin = plugin;
    }

    public boolean active() {
        return plugin.mode() == Main.Mode.HELDEN2 && plugin.data().isRunning();
    }

    public UUID partnerId(UUID uuid) {
        return plugin.data().player(uuid).link;
    }

    private Player livingPartner(Player player) {
        UUID id = partnerId(player.getUniqueId());
        Player partner = id == null ? null : Bukkit.getPlayer(id);
        if (partner == null || partner.isDead() || !plugin.hearts().isAlive(partner)
                || partner.getGameMode() == GameMode.CREATIVE || partner.getGameMode() == GameMode.SPECTATOR) {
            return null;
        }
        return partner;
    }

    public void link(UUID a, UUID b) {
        unlink(a);
        unlink(b);
        plugin.data().player(a).link = b;
        plugin.data().player(b).link = a;
        plugin.data().save();
        updateTabName(a);
        updateTabName(b);
    }

    public boolean unlink(UUID uuid) {
        PlayerData pd = plugin.data().player(uuid);
        UUID other = pd.link;
        if (other == null) {
            return false;
        }
        pd.link = null;
        plugin.data().player(other).link = null;
        plugin.data().save();
        updateTabName(uuid);
        updateTabName(other);
        return true;
    }

    private void updateTabName(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            updateTabName(player);
        }
    }

    public void updateTabName(Player player) {
        UUID partner = partnerId(player.getUniqueId());
        if (plugin.mode() == Main.Mode.HELDEN2 && partner != null) {
            player.playerListName(Messages.component(player.getName()
                    + plugin.messages().raw("link_tab", "partner", plugin.data().nameOf(partner))));
        } else {
            player.playerListName(null);
        }
    }

    /** Anzeige über den Herzen, solange kein Kampf-Countdown läuft. */
    public void tickDisplay(Player player) {
        UUID partner = partnerId(player.getUniqueId());
        if (plugin.mode() == Main.Mode.HELDEN2 && partner != null && !plugin.combat().isTagged(player)) {
            player.sendActionBar(Messages.component(
                    plugin.messages().raw("link_actionbar", "partner", plugin.data().nameOf(partner))));
        }
    }

    public void shareDamage(Player source, double amount, boolean pvp) {
        if (!active() || amount <= 0 || livingPartner(source) == null) {
            return;
        }
        // Einen Tick später: stirbt die Quelle, übernimmt handleDeath den Partner
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player partner = livingPartner(source);
            if (partner == null || source.isDead()) {
                return;
            }
            partner.playHurtAnimation(0);
            double health = partner.getHealth() - amount;
            if (health > 0) {
                partner.setHealth(health);
            } else if (!useTotem(partner)) {
                if (pvp) {
                    sharedPvp.add(partner.getUniqueId());
                }
                partner.setHealth(0);
            }
        });
    }

    private boolean useTotem(Player player) {
        PlayerInventory inv = player.getInventory();
        ItemStack off = inv.getItemInOffHand();
        ItemStack main = inv.getItemInMainHand();
        ItemStack totem = main.getType() == Material.TOTEM_OF_UNDYING ? main
                : off.getType() == Material.TOTEM_OF_UNDYING ? off : null;
        if (totem == null) {
            return false;
        }
        totem.setAmount(totem.getAmount() - 1);
        player.setHealth(1);
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 900, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 800, 0));
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 1f);
        return true;
    }

    public void shareHeal(Player source, double amount) {
        if (!active() || amount <= 0) {
            return;
        }
        Player partner = livingPartner(source);
        if (partner != null) {
            // setHealth löst kein Heil-Event aus, also keine Endlosschleife
            partner.setHealth(Math.min(plugin.hearts().maxHealthOf(partner), partner.getHealth() + amount));
        }
    }

    public LinkedDeath takeLinkedDeath(UUID uuid) {
        return linkedDeaths.remove(uuid);
    }

    public boolean takeSharedPvp(UUID uuid) {
        return sharedPvp.remove(uuid);
    }

    /** Der Partner stirbt mit. */
    public void killPartner(Player victim, boolean pvp) {
        if (!active()) {
            return;
        }
        UUID id = partnerId(victim.getUniqueId());
        if (id == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player partner = livingPartner(victim);
            if (partner != null) {
                linkedDeaths.put(id, new LinkedDeath(pvp));
                partner.setHealth(0);
                linkedDeaths.remove(id);
            }
        });
        if (Bukkit.getPlayer(id) == null
                && plugin.getConfig().getBoolean("helden2.offline_partner_loses_heart", false)) {
            plugin.hearts().lose(id, 1);
        }
    }
}
