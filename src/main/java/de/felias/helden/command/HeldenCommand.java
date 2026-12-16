package de.felias.helden.command;

import de.felias.helden.Main;
import de.felias.helden.gui.AdminPanel;
import de.felias.helden.manager.ItemManager.CustomItem;
import de.felias.helden.manager.PlayerData;
import de.felias.helden.manager.PlaytimeManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class HeldenCommand implements TabExecutor {

    private static final List<String> PLAYER = List.of("info", "list", "headhunt", "time");
    private static final List<String> ADMIN = List.of("start", "stop", "resume", "sethearts", "revive", "link",
            "unlink", "setheadhunt", "mode", "playtime", "givecrown", "give", "reload");

    private final Main plugin;
    private final AdminPanel panel;

    public HeldenCommand(Main plugin, AdminPanel panel) {
        this.plugin = plugin;
        this.panel = panel;
    }

    private void msg(CommandSender to, String key, Object... placeholders) {
        plugin.messages().send(to, key, placeholders);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, String[] args) {
        switch (command.getName()) {
            case "panel" -> {
                if (!sender.hasPermission("helden.admin")) {
                    msg(sender, "no_permission");
                } else if (sender instanceof Player player) {
                    panel.openMain(player);
                } else {
                    msg(sender, "player_only");
                }
            }
            case "rucksack" -> {
                if (!sender.hasPermission("helden.admin")) {
                    msg(sender, "no_permission");
                } else if (args.length != 2 || !args[0].equalsIgnoreCase("geben")) {
                    msg(sender, "usage", "usage", "/rucksack geben <Spieler>");
                } else {
                    give(sender, CustomItem.BACKPACK, args[1]);
                }
            }
            default -> helden(sender, args);
        }
        return true;
    }

    private void helden(CommandSender sender, String[] args) {
        if (args.length == 0) {
            msg(sender, "help");
            if (sender.hasPermission("helden.admin")) {
                msg(sender, "help_admin");
            }
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        boolean admin = ADMIN.contains(sub);
        if (!sender.hasPermission(admin ? "helden.admin" : "helden.play")) {
            msg(sender, "no_permission");
            return;
        }
        switch (sub) {
            case "info" -> info(sender);
            case "list" -> list(sender);
            case "headhunt" -> headhunt(sender);
            case "time" -> time(sender);
            case "start" -> {
                if (plugin.data().isStarted() && !(args.length > 1 && args[1].equalsIgnoreCase("confirm"))) {
                    msg(sender, "start_confirm");
                } else {
                    plugin.startChallenge();
                }
            }
            case "stop" -> {
                if (!plugin.data().isStarted()) {
                    msg(sender, "not_started");
                } else {
                    plugin.stopChallenge();
                }
            }
            case "resume" -> {
                if (!plugin.data().isStarted()) {
                    msg(sender, "not_started");
                } else if (plugin.data().isRunning()) {
                    msg(sender, "already_running");
                } else {
                    plugin.resumeChallenge();
                }
            }
            case "sethearts" -> setHearts(sender, args);
            case "revive" -> {
                if (args.length != 2) {
                    msg(sender, "usage", "usage", "/helden revive <Spieler>");
                    return;
                }
                PlayerData pd = find(sender, args[1]);
                if (pd != null) {
                    plugin.hearts().revive(pd.uuid);
                    msg(sender, "revived", "player", pd.name);
                }
            }
            case "link" -> {
                if (args.length != 3) {
                    msg(sender, "usage", "usage", "/helden link <Spieler1> <Spieler2>");
                    return;
                }
                PlayerData a = find(sender, args[1]);
                PlayerData b = a == null ? null : find(sender, args[2]);
                if (b == null) {
                    return;
                }
                if (a == b) {
                    msg(sender, "link_self");
                    return;
                }
                plugin.links().link(a.uuid, b.uuid);
                msg(sender, "linked", "player1", a.name, "player2", b.name);
            }
            case "unlink" -> {
                if (args.length != 2) {
                    msg(sender, "usage", "usage", "/helden unlink <Spieler>");
                    return;
                }
                PlayerData pd = find(sender, args[1]);
                if (pd != null) {
                    msg(sender, plugin.links().unlink(pd.uuid) ? "unlinked" : "no_link", "player", pd.name);
                }
            }
            case "setheadhunt" -> {
                if (args.length != 3) {
                    msg(sender, "usage", "usage", "/helden setheadhunt <Jäger> <Ziel>");
                    return;
                }
                PlayerData hunter = find(sender, args[1]);
                PlayerData target = hunter == null ? null : find(sender, args[2]);
                if (target == null) {
                    return;
                }
                if (hunter == target) {
                    msg(sender, "link_self");
                    return;
                }
                plugin.headhunt().set(hunter.uuid, target.uuid);
                plugin.data().save();
                msg(sender, "target_set", "hunter", hunter.name, "target", target.name);
            }
            case "mode" -> {
                String value = args.length == 2 ? args[1] : "";
                Main.Mode mode = switch (value) {
                    case "1" -> Main.Mode.HELDEN1;
                    case "2" -> Main.Mode.HELDEN2;
                    case "3" -> Main.Mode.HELDEN3;
                    default -> null;
                };
                if (mode == null) {
                    msg(sender, "mode_invalid");
                    return;
                }
                plugin.setMode(mode);
                msg(sender, "mode_changed", "mode", mode.name());
            }
            case "playtime" -> {
                if (args.length != 2 || !(args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    msg(sender, "usage", "usage", "/helden playtime <on|off>");
                    return;
                }
                boolean on = args[1].equalsIgnoreCase("on");
                plugin.data().setPlaytimeEnabled(on);
                plugin.data().save();
                msg(sender, on ? "playtime_on" : "playtime_off");
            }
            case "givecrown" -> {
                if (args.length != 2) {
                    msg(sender, "usage", "usage", "/helden givecrown <Spieler>");
                } else if (!plugin.getConfig().getBoolean("crown_enabled", true)) {
                    msg(sender, "crown_disabled");
                } else {
                    give(sender, CustomItem.CROWN, args[1]);
                }
            }
            case "give" -> {
                CustomItem item = args.length == 3 ? CustomItem.byId(args[1]) : null;
                if (item == null) {
                    msg(sender, "unknown_item", "items",
                            String.join(", ", Arrays.stream(CustomItem.values()).map(i -> i.id).toList()));
                } else {
                    give(sender, item, args[2]);
                }
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.items().registerRecipes();
                plugin.setMode(plugin.mode());
                msg(sender, "reloaded");
            }
            default -> msg(sender, "help");
        }
    }

    private void give(CommandSender sender, CustomItem item, String name) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null) {
            msg(sender, "player_not_found", "player", name);
            return;
        }
        plugin.items().give(target, item);
        msg(sender, "item_given", "player", target.getName(), "item", item.displayName);
        if (item == CustomItem.CROWN) {
            plugin.messages().broadcast("crown_given", "player", target.getName());
        }
    }

    private PlayerData find(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        PlayerData pd = online != null ? plugin.data().player(online.getUniqueId()) : plugin.data().byName(name);
        if (pd == null) {
            msg(sender, "player_not_found", "player", name);
        }
        return pd;
    }

    private void setHearts(CommandSender sender, String[] args) {
        if (args.length != 3) {
            msg(sender, "usage", "usage", "/helden sethearts <Spieler> <Anzahl>");
            return;
        }
        PlayerData pd = find(sender, args[1]);
        if (pd == null) {
            return;
        }
        int value;
        try {
            value = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            value = -1;
        }
        if (value < 0 || value > plugin.hearts().maxHearts()) {
            msg(sender, "invalid_number", "max", plugin.hearts().maxHearts());
            return;
        }
        plugin.hearts().set(pd.uuid, value);
        msg(sender, "hearts_set", "player", pd.name, "hearts", value);
    }

    private void info(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg(sender, "player_only");
            return;
        }
        PlayerData pd = plugin.data().player(player.getUniqueId());
        String state = plugin.messages().raw(!plugin.data().isStarted() ? "state_idle"
                : plugin.data().isRunning() ? "state_running" : "state_paused");
        msg(sender, "info_header");
        msg(sender, "info_hearts", "hearts", plugin.hearts().get(pd.uuid));
        msg(sender, "info_mode", "mode", plugin.mode().name(), "state", state);
        msg(sender, "info_target", "target",
                plugin.mode() == Main.Mode.HELDEN3 ? plugin.data().nameOf(pd.target) : "-");
        msg(sender, "info_link", "partner", plugin.data().nameOf(pd.link));
    }

    private void list(CommandSender sender) {
        msg(sender, "list_header");
        for (PlayerData pd : plugin.data().players()) {
            msg(sender, "list_entry", "player", pd.name, "hearts", plugin.hearts().get(pd.uuid),
                    "status", plugin.messages().raw(pd.eliminated ? "list_eliminated" : "list_alive"));
        }
    }

    private void headhunt(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg(sender, "player_only");
        } else if (plugin.mode() != Main.Mode.HELDEN3) {
            msg(sender, "target_wrong_mode");
        } else {
            plugin.headhunt().ensureTarget(player.getUniqueId());
            UUID target = plugin.data().player(player.getUniqueId()).target;
            if (target == null) {
                msg(sender, "target_none");
            } else {
                msg(sender, "target_show", "target", plugin.data().nameOf(target));
            }
        }
    }

    private void time(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg(sender, "player_only");
        } else if (!plugin.playtime().limited(player)) {
            msg(sender, "time_unlimited");
        } else {
            msg(sender, "time_left", "time", PlaytimeManager.format(plugin.playtime().remainingSeconds(player)));
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission("helden.admin");
        if (command.getName().equals("rucksack")) {
            if (args.length == 1) {
                options.add("geben");
            } else if (args.length == 2) {
                return null; // Spielernamen
            }
        } else if (command.getName().equals("helden")) {
            if (args.length == 1) {
                options.addAll(PLAYER);
                if (admin) {
                    options.addAll(ADMIN);
                }
            } else if (admin) {
                String sub = args[0].toLowerCase(Locale.ROOT);
                if (args.length == 2) {
                    switch (sub) {
                        case "mode" -> options.addAll(List.of("1", "2", "3"));
                        case "playtime" -> options.addAll(List.of("on", "off"));
                        case "start" -> options.add("confirm");
                        case "give" -> Arrays.stream(CustomItem.values()).forEach(i -> options.add(i.id));
                        case "sethearts", "revive", "link", "unlink", "setheadhunt", "givecrown" -> {
                            return null;
                        }
                        default -> { }
                    }
                } else if (args.length == 3 && List.of("link", "setheadhunt", "give").contains(sub)) {
                    return null;
                }
            }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.startsWith(typed));
        return options;
    }
}
