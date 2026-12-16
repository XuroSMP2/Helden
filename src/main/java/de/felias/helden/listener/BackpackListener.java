package de.felias.helden.listener;

import de.felias.helden.Main;
import de.felias.helden.manager.BackpackManager;
import de.felias.helden.manager.ItemManager.CustomItem;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class BackpackListener implements Listener {

    private final Main plugin;

    public BackpackListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY
                || (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)
                || !plugin.items().is(event.getItem(), CustomItem.BACKPACK)) {
            return;
        }
        Player player = event.getPlayer();
        // Truhen, Türen usw. lassen sich weiterhin normal benutzen
        if (action == Action.RIGHT_CLICK_BLOCK && !player.isSneaking()
                && event.getClickedBlock().getType().isInteractable()) {
            return;
        }
        event.setCancelled(true);
        plugin.backpacks().open(player);
    }

    private boolean isBackpack(ItemStack stack) {
        return plugin.items().is(stack, CustomItem.BACKPACK);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof BackpackManager.Holder)) {
            return;
        }
        boolean top = event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize();
        boolean blocked = (event.isShiftClick() && !top && isBackpack(event.getCurrentItem()))
                || (top && isBackpack(event.getCursor()))
                || (top && event.getClick() == ClickType.NUMBER_KEY
                    && isBackpack(event.getWhoClicked().getInventory().getItem(event.getHotbarButton())))
                || (top && event.getClick() == ClickType.SWAP_OFFHAND
                    && isBackpack(event.getWhoClicked().getInventory().getItemInOffHand()));
        if (blocked) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof BackpackManager.Holder
                && isBackpack(event.getOldCursor())
                && event.getRawSlots().stream().anyMatch(slot -> slot < event.getView().getTopInventory().getSize())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof BackpackManager.Holder backpack) {
            plugin.backpacks().handleClose(backpack, event.getPlayer());
        }
    }
}
