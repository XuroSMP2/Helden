package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;

public final class PlaytimeManager {

    private final Main plugin;

    public PlaytimeManager(Main plugin) {
        this.plugin = plugin;
    }

    private String today() {
        try {
            return LocalDate.now(ZoneId.of(plugin.getConfig().getString("timezone", "Europe/Berlin"))).toString();
        } catch (DateTimeException e) {
            return LocalDate.now().toString();
        }
    }

    public boolean limited(Player player) {
        return plugin.data().isRunning() && plugin.data().isPlaytimeEnabled()
                && plugin.hearts().isAlive(player) && !player.hasPermission("helden.playtime.bypass");
    }

    private PlayerData current(Player player) {
        PlayerData pd = plugin.data().player(player.getUniqueId());
        String today = today();
        if (!today.equals(pd.playtimeDate)) {
            pd.playtimeDate = today;
            pd.playtimeSeconds = 0;
            plugin.data().markDirty();
        }
        return pd;
    }

    public int remainingSeconds(Player player) {
        int limit = plugin.getConfig().getInt("daily_playtime_minutes", 60) * 60;
        return Math.max(0, limit - current(player).playtimeSeconds);
    }

    public static String format(int seconds) {
        return String.format("%d:%02d min", seconds / 60, seconds % 60);
    }

    public void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!limited(player) || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            PlayerData pd = current(player);
            if (remainingSeconds(player) > 0) {
                pd.playtimeSeconds++;
                int left = remainingSeconds(player);
                if (left == 300 || left == 60) {
                    plugin.messages().send(player, "time_warning", "time", format(left));
                }
            }
            kickIfExpired(player);
        }
    }

    public void kickIfExpired(Player player) {
        // Im Kampf wird erst nach Ablauf des Timers gekickt
        if (limited(player) && remainingSeconds(player) <= 0 && !plugin.combat().isTagged(player)) {
            plugin.data().save();
            player.kick(Messages.component(plugin.messages().raw("time_up")));
        }
    }
}
