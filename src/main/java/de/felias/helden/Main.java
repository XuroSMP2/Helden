package de.felias.helden;

import de.felias.helden.command.HeldenCommand;
import de.felias.helden.gui.AdminPanel;
import de.felias.helden.listener.BackpackListener;
import de.felias.helden.listener.DeathCacheListener;
import de.felias.helden.listener.GrapplingHookListener;
import de.felias.helden.listener.ItemListener;
import de.felias.helden.listener.PlayerDamageListener;
import de.felias.helden.listener.PlayerDeathListener;
import de.felias.helden.listener.PlayerQuitListener;
import de.felias.helden.manager.*;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;

public final class Main extends JavaPlugin {

    public enum Mode { HELDEN1, HELDEN2, HELDEN3 }

    private Messages messages;
    private DataManager data;
    private ItemManager items;
    private HeartManager hearts;
    private CombatManager combat;
    private LinkManager links;
    private HeadhuntManager headhunt;
    private BackpackManager backpacks;
    private PlaytimeManager playtime;
    private DeathCacheManager caches;
    private GrapplingHookListener grappling;
    private int ticks;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new Messages(this);
        data = new DataManager(this);
        if (!data.load()) {
            getLogger().severe("data.yml ist beschädigt. Plugin wird deaktiviert, damit nichts überschrieben wird.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        items = new ItemManager(this);
        hearts = new HeartManager(this);
        combat = new CombatManager(this);
        links = new LinkManager(this);
        headhunt = new HeadhuntManager(this);
        backpacks = new BackpackManager(this);
        playtime = new PlaytimeManager(this);
        caches = new DeathCacheManager(this);
        grappling = new GrapplingHookListener(this);
        items.registerRecipes();

        AdminPanel panel = new AdminPanel(this);
        register(new PlayerDeathListener(this));
        register(new PlayerQuitListener(this));
        register(new PlayerDamageListener(this));
        register(new BackpackListener(this));
        register(new DeathCacheListener(this));
        register(new ItemListener(this));
        register(grappling);
        register(panel);

        HeldenCommand command = new HeldenCommand(this, panel);
        for (String name : new String[]{"helden", "rucksack", "panel"}) {
            PluginCommand pluginCommand = getCommand(name);
            if (pluginCommand != null) {
                pluginCommand.setExecutor(command);
                pluginCommand.setTabCompleter(command);
            }
        }

        // Nach /reload sind schon Spieler online
        Bukkit.getOnlinePlayers().forEach(this::initPlayer);
        Bukkit.getScheduler().runTaskTimer(this, this::everySecond, 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (backpacks == null) {
            return;
        }
        grappling.clearAll();
        combat.clearAll();
        backpacks.closeAll();
        data.save();
    }

    private void register(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }

    private void everySecond() {
        ticks++;
        combat.tick();
        playtime.tick();
        headhunt.tick();
        for (Player player : Bukkit.getOnlinePlayers()) {
            hearts.tickCrown(player);
            items.checkBrokenAmulet(player);
            links.tickDisplay(player);
        }
        if (ticks % 30 == 0) {
            backpacks.storeOpen();
            data.save();
        } else {
            data.saveIfDirty();
        }
    }

    /** Wird beim Join (und nach /reload) aufgerufen. */
    public void initPlayer(Player player) {
        PlayerData pd = data.player(player.getUniqueId());
        pd.name = player.getName();
        if (pd.hearts < 0) {
            pd.hearts = hearts.startHearts();
        }
        data.markDirty();
        if (!data.isStarted()) {
            return;
        }
        if (pd.restoreMode) {
            pd.restoreMode = false;
            if (player.getGameMode() == GameMode.SPECTATOR) {
                player.teleport(hearts.respawnLocation(player));
                player.setGameMode(GameMode.SURVIVAL);
            }
        }
        hearts.apply(player);
        if (pd.pendingRespawn) {
            pd.pendingRespawn = false;
            player.teleport(hearts.respawnLocation(player));
            player.setFireTicks(0);
            player.setFallDistance(0);
            player.setFoodLevel(20);
            hearts.fullHeal(player);
        }
        if (pd.eliminated) {
            player.setGameMode(GameMode.SPECTATOR);
        }
        links.updateTabName(player);
        headhunt.ensureTarget(player.getUniqueId());
    }

    public Mode mode() {
        try {
            return Mode.valueOf(getConfig().getString("mode", "HELDEN1").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Mode.HELDEN1;
        }
    }

    public void setMode(Mode mode) {
        getConfig().set("mode", mode.name());
        saveConfig();
        Bukkit.getOnlinePlayers().forEach(player -> {
            links.updateTabName(player);
            headhunt.ensureTarget(player.getUniqueId());
        });
    }

    /** Startet das Projekt neu und setzt alle Spieldaten zurück. */
    public void startChallenge() {
        combat.clearAll();
        data.setStarted(true);
        data.setRunning(true);
        for (PlayerData pd : data.players()) {
            pd.reset(hearts.startHearts());
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerData pd = data.player(player.getUniqueId());
            pd.name = player.getName();
            pd.hearts = hearts.startHearts();
            pd.restoreMode = false;
            if (player.getGameMode() == GameMode.SPECTATOR) {
                player.teleport(hearts.respawnLocation(player));
                player.setGameMode(GameMode.SURVIVAL);
            }
            hearts.apply(player);
            hearts.fullHeal(player);
            links.updateTabName(player);
        }
        headhunt.assignAll();
        data.save();
        messages.broadcast("started", "mode", mode().name(), "hearts", hearts.startHearts());
    }

    public void stopChallenge() {
        data.setRunning(false);
        combat.clearAll();
        data.save();
        messages.broadcast("stopped");
    }

    public void resumeChallenge() {
        data.setRunning(true);
        data.save();
        messages.broadcast("resumed");
    }

    public Messages messages() { return messages; }
    public DataManager data() { return data; }
    public ItemManager items() { return items; }
    public HeartManager hearts() { return hearts; }
    public CombatManager combat() { return combat; }
    public LinkManager links() { return links; }
    public HeadhuntManager headhunt() { return headhunt; }
    public BackpackManager backpacks() { return backpacks; }
    public PlaytimeManager playtime() { return playtime; }
    public DeathCacheManager caches() { return caches; }
}
