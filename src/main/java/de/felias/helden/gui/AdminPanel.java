package de.felias.helden.gui;

import de.felias.helden.Main;
import de.felias.helden.manager.ItemManager.CustomItem;
import de.felias.helden.manager.Messages;
import de.felias.helden.manager.PlayerData;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class AdminPanel implements Listener {

    private static final int PLAYERS_PER_PAGE = 36;

    /** selected == null: Hauptmenü, sonst Menü für diesen Spieler. */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        private final UUID selected;
        private int page;
        private boolean confirmStart;
        private final Map<Integer, Runnable> actions = new HashMap<>();

        private Holder(UUID selected) {
            this.selected = selected;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final Main plugin;

    public AdminPanel(Main plugin) {
        this.plugin = plugin;
    }

    private static Holder create(UUID selected, String title) {
        Holder holder = new Holder(selected);
        holder.inventory = Bukkit.createInventory(holder, 54, Messages.component(title));
        return holder;
    }

    private static void button(Holder holder, int slot, ItemStack stack, String name,
                               Runnable action, String... lore) {
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Messages.component(name).decoration(TextDecoration.ITALIC, false));
        meta.lore(Arrays.stream(lore)
                .map(line -> Messages.component(line).decoration(TextDecoration.ITALIC, false))
                .toList());
        stack.setItemMeta(meta);
        holder.inventory.setItem(slot, stack);
        holder.actions.put(slot, action);
    }

    private static void button(Holder holder, int slot, Material icon, String name,
                               Runnable action, String... lore) {
        button(holder, slot, new ItemStack(icon), name, action, lore);
    }

    public void openMain(Player admin) {
        openMain(admin, 0);
    }

    private void openMain(Player admin, int page) {
        Holder holder = create(null, "§cHelden Admin-Panel");
        holder.page = page;

        button(holder, 0, Material.LIME_DYE, "§aProjekt starten (Reset)", () -> {
            if (plugin.data().isStarted() && !holder.confirmStart) {
                holder.confirmStart = true;
                plugin.messages().send(admin, "start_confirm");
                return;
            }
            plugin.startChallenge();
            openMain(admin, page);
        }, "§7Zweimal klicken, wenn schon gestartet");

        boolean running = plugin.data().isRunning();
        button(holder, 1, running ? Material.RED_DYE : Material.YELLOW_DYE,
                running ? "§ePausieren" : "§aFortsetzen", () -> {
                    if (!plugin.data().isStarted()) {
                        plugin.messages().send(admin, "not_started");
                    } else if (plugin.data().isRunning()) {
                        plugin.stopChallenge();
                    } else {
                        plugin.resumeChallenge();
                    }
                    openMain(admin, page);
                });

        button(holder, 3, Material.COMPASS, "§bModus: " + plugin.mode().name(), () -> {
            Main.Mode[] modes = Main.Mode.values();
            plugin.setMode(modes[(plugin.mode().ordinal() + 1) % modes.length]);
            plugin.messages().send(admin, "mode_changed", "mode", plugin.mode().name());
            openMain(admin, page);
        }, "§7Klicken zum Wechseln");

        boolean limit = plugin.data().isPlaytimeEnabled();
        button(holder, 5, Material.CLOCK, "§fZeitlimit: " + (limit ? "§aan" : "§caus"), () -> {
            plugin.data().setPlaytimeEnabled(!limit);
            plugin.data().save();
            openMain(admin, page);
        });

        button(holder, 8, Material.BOOK, "§eConfig neu laden", () -> {
            plugin.reloadConfig();
            plugin.items().registerRecipes();
            plugin.setMode(plugin.mode());
            plugin.messages().send(admin, "reloaded");
            openMain(admin, page);
        });

        List<PlayerData> players = new ArrayList<>(plugin.data().players());
        int from = page * PLAYERS_PER_PAGE;
        for (int i = from; i < Math.min(players.size(), from + PLAYERS_PER_PAGE); i++) {
            PlayerData pd = players.get(i);
            button(holder, 9 + i - from, head(pd.uuid), "§f" + pd.name, () -> openPlayer(admin, pd.uuid),
                    "§c" + plugin.hearts().get(pd.uuid) + " ❤",
                    plugin.messages().raw(pd.eliminated ? "list_eliminated" : "list_alive"),
                    "§7Link: " + plugin.data().nameOf(pd.link),
                    "§7Ziel: " + plugin.data().nameOf(pd.target));
        }
        if (page > 0) {
            button(holder, 45, Material.ARROW, "§7Vorherige Seite", () -> openMain(admin, page - 1));
        }
        if (from + PLAYERS_PER_PAGE < players.size()) {
            button(holder, 53, Material.ARROW, "§7Nächste Seite", () -> openMain(admin, page + 1));
        }
        admin.openInventory(holder.inventory);
    }

    private ItemStack head(UUID uuid) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
        stack.setItemMeta(meta);
        return stack;
    }

    private void openPlayer(Player admin, UUID uuid) {
        PlayerData pd = plugin.data().player(uuid);
        Holder holder = create(uuid, "§cSpieler: " + pd.name);

        button(holder, 4, head(uuid), "§f" + pd.name, () -> { },
                "§c" + plugin.hearts().get(uuid) + " ❤");
        button(holder, 19, Material.RED_DYE, "§c-1 Herz", () -> {
            plugin.hearts().set(uuid, plugin.hearts().get(uuid) - 1);
            openPlayer(admin, uuid);
        });
        button(holder, 21, Material.LIME_DYE, "§a+1 Herz", () -> {
            plugin.hearts().set(uuid, plugin.hearts().get(uuid) + 1);
            openPlayer(admin, uuid);
        });
        button(holder, 23, Material.TOTEM_OF_UNDYING, "§aWiederbeleben", () -> {
            plugin.hearts().revive(uuid);
            plugin.messages().send(admin, "revived", "player", pd.name);
            openPlayer(admin, uuid);
        });
        button(holder, 25, Material.SHEARS, "§eLink auflösen", () -> {
            plugin.messages().send(admin, plugin.links().unlink(uuid) ? "unlinked" : "no_link",
                    "player", pd.name);
            openPlayer(admin, uuid);
        }, "§7Partner: " + plugin.data().nameOf(pd.link));
        button(holder, 31, Material.TARGET, "§eNeues Headhunt-Ziel", () -> {
            plugin.headhunt().assignNew(uuid, pd.target);
            openPlayer(admin, uuid);
        }, "§7Ziel: " + plugin.data().nameOf(pd.target));

        int slot = 37;
        for (CustomItem item : CustomItem.values()) {
            button(holder, slot++, plugin.items().create(item), item.displayName, () -> {
                Player target = Bukkit.getPlayer(uuid);
                if (target == null) {
                    plugin.messages().send(admin, "player_not_found", "player", pd.name);
                } else if (item == CustomItem.CROWN && !plugin.getConfig().getBoolean("crown_enabled", true)) {
                    plugin.messages().send(admin, "crown_disabled");
                } else {
                    plugin.items().give(target, item);
                    plugin.messages().send(admin, "item_given", "player", pd.name, "item", item.displayName);
                }
            }, "§7Klicken zum Vergeben");
        }
        button(holder, 49, Material.ARROW, "§7Zurück", () -> openMain(admin));
        admin.openInventory(holder.inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player admin) || !admin.hasPermission("helden.admin")) {
            return;
        }
        Runnable action = holder.actions.get(event.getRawSlot());
        if (action != null) {
            // Inventare nicht direkt im Klick-Event wechseln
            Bukkit.getScheduler().runTask(plugin, action);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }
}
