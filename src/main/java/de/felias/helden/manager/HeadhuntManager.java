package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Helden 3: jeder Spieler jagt ein geheimes Ziel. */
public final class HeadhuntManager {

    private final Main plugin;

    public HeadhuntManager(Main plugin) {
        this.plugin = plugin;
    }

    public boolean active() {
        return plugin.mode() == Main.Mode.HELDEN3 && plugin.data().isRunning();
    }

    public int cap() {
        return plugin.getConfig().getInt("headhunt.max_hearts", 4);
    }

    /** Verteilt beim Start Ziele im Kreis: jeder wird genau einmal gejagt. */
    public void assignAll() {
        if (!active()) {
            return;
        }
        List<UUID> online = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.hearts().isAlive(player)) {
                online.add(player.getUniqueId());
            }
        }
        if (online.size() < 2) {
            return;
        }
        Collections.shuffle(online);
        for (int i = 0; i < online.size(); i++) {
            set(online.get(i), online.get((i + 1) % online.size()));
        }
    }

    public void set(UUID hunter, UUID target) {
        PlayerData pd = plugin.data().player(hunter);
        pd.target = target;
        pd.targetSince = System.currentTimeMillis();
        plugin.data().markDirty();
        Player player = Bukkit.getPlayer(hunter);
        if (player != null && target != null) {
            plugin.messages().send(player, "target_show", "target", plugin.data().nameOf(target));
        }
    }

    /** Neues Zufallsziel, möglichst ein Spieler, der online ist und nicht das alte Ziel. */
    public void assignNew(UUID hunter, UUID exclude) {
        PlayerData pd = plugin.data().player(hunter);
        List<UUID> online = new ArrayList<>();
        List<UUID> all = new ArrayList<>();
        for (PlayerData other : plugin.data().players()) {
            if (other.uuid.equals(hunter) || other.eliminated || other.uuid.equals(pd.link)) {
                continue;
            }
            all.add(other.uuid);
            if (Bukkit.getPlayer(other.uuid) != null) {
                online.add(other.uuid);
            }
        }
        List<UUID> pool = online.isEmpty() ? all : online;
        if (pool.size() > 1) {
            pool.remove(exclude);
        }
        if (pool.isEmpty() && pd.target == null) {
            return;
        }
        set(hunter, pool.isEmpty() ? null : pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
    }

    private boolean valid(UUID target) {
        return target != null && !plugin.data().player(target).eliminated;
    }

    public void ensureTarget(UUID hunter) {
        PlayerData pd = plugin.data().player(hunter);
        if (active() && !pd.eliminated && !valid(pd.target)) {
            UUID old = pd.target;
            pd.target = null;
            assignNew(hunter, old);
        }
    }

    public void tick() {
        if (!active()) {
            return;
        }
        long limit = plugin.getConfig().getLong("headhunt.timer_minutes", 0) * 60_000L;
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerData pd = plugin.data().player(player.getUniqueId());
            if (limit > 0 && !pd.eliminated && pd.target != null
                    && System.currentTimeMillis() - pd.targetSince >= limit) {
                assignNew(pd.uuid, pd.target);
            } else {
                ensureTarget(pd.uuid);
            }
        }
    }

    /** Aufruf bei jedem Kill. Gibt nur beim eigenen Ziel eine Belohnung. */
    public void handleKill(UUID killer, UUID victim) {
        if (!active()) {
            return;
        }
        PlayerData pd = plugin.data().player(killer);
        if (pd.eliminated || !victim.equals(pd.target)) {
            return;
        }
        boolean gained = plugin.hearts().gain(killer, cap());
        plugin.messages().broadcast(gained ? "headhunt_kill" : "headhunt_kill_max",
                "player", pd.name, "target", plugin.data().nameOf(victim));
        assignNew(killer, victim);
    }
}
