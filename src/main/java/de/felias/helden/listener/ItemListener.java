package de.felias.helden.listener;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import de.felias.helden.Main;
import de.felias.helden.manager.ItemManager.CustomItem;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.NamespacedKey;
import org.bukkit.Keyed;

import java.util.concurrent.ThreadLocalRandom;

/** Amulette, Krone, Drops und Rezept-Schutz. */
public final class ItemListener implements Listener {

    private final Main plugin;

    public ItemListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY
                || (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        CustomItem type = plugin.items().type(event.getItem());
        if (type != CustomItem.SOUL_AMULET && type != CustomItem.BROKEN_AMULET) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (!plugin.data().isRunning()) {
            plugin.messages().send(player, "not_started");
        } else if (type == CustomItem.BROKEN_AMULET) {
            plugin.items().useBrokenAmulet(player, stack);
        } else if (plugin.hearts().gain(player.getUniqueId(), plugin.hearts().maxHearts())) {
            stack.setAmount(stack.getAmount() - 1);
            plugin.messages().send(player, "amulet_used");
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        } else {
            plugin.messages().send(player, "amulet_max");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.items().type(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onArmor(PlayerArmorChangeEvent event) {
        plugin.hearts().tickCrown(event.getPlayer());
    }

    /** Spezial-Items dürfen nicht in normalen Rezepten verbraucht werden. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        Recipe recipe = event.getRecipe();
        if (recipe instanceof Keyed keyed
                && keyed.getKey().getNamespace().equals(new NamespacedKey(plugin, "x").getNamespace())) {
            return;
        }
        for (ItemStack stack : event.getInventory().getMatrix()) {
            if (plugin.items().type(stack) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        for (CustomItem item : CustomItem.values()) {
            NamespacedKey key = new NamespacedKey(plugin, item.id);
            if (org.bukkit.Bukkit.getRecipe(key) != null) {
                event.getPlayer().discoverRecipe(key);
            }
        }
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        if (!plugin.data().isRunning() || event.getEntity().getKiller() == null
                || event.getEntity() instanceof Player) {
            return;
        }
        double chance = plugin.getConfig().getDouble(
                "broken_amulet.drop_chances." + event.getEntityType().name(), 0);
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            event.getDrops().add(plugin.items().create(CustomItem.BROKEN_AMULET));
        }
    }
}
