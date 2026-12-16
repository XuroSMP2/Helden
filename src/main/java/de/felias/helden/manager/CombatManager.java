package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

import java.util.*;

public final class CombatManager {

    private static final class Tag {
        long until;
        UUID opponent;
        BossBar bar;
    }

    private final Main plugin;
    private final Map<UUID, Tag> tags = new HashMap<>();

    public CombatManager(Main plugin) {
        this.plugin = plugin;
    }

    private int duration() {
        return Math.max(0, plugin.getConfig().getInt("combat_log_time", 30));
    }

    public void tag(Player player, Player opponent) {
        if (duration() == 0) {
            return;
        }
        Tag tag = tags.computeIfAbsent(player.getUniqueId(), id -> {
            Tag created = new Tag();
            created.bar = Bukkit.createBossBar("", BarColor.RED, BarStyle.SOLID);
            created.bar.addPlayer(player);
            return created;
        });
        tag.until = System.currentTimeMillis() + duration() * 1000L;
        tag.opponent = opponent.getUniqueId();
        show(player, tag);
    }

    public boolean isTagged(Player player) {
        Tag tag = tags.get(player.getUniqueId());
        return tag != null && tag.until > System.currentTimeMillis();
    }

    public UUID opponent(Player player) {
        Tag tag = tags.get(player.getUniqueId());
        return tag == null ? null : tag.opponent;
    }

    public void remove(Player player) {
        Tag tag = tags.remove(player.getUniqueId());
        if (tag != null) {
            tag.bar.removeAll();
        }
    }

    public void clearAll() {
        tags.values().forEach(tag -> tag.bar.removeAll());
        tags.clear();
    }

    public void tick() {
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<UUID, Tag>> it = tags.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Tag> entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || entry.getValue().until <= now) {
                entry.getValue().bar.removeAll();
                it.remove();
            } else {
                show(player, entry.getValue());
            }
        }
    }

    private void show(Player player, Tag tag) {
        long seconds = Math.max(0, (tag.until - System.currentTimeMillis() + 999) / 1000);
        tag.bar.setTitle(plugin.messages().raw("combat_bossbar", "seconds", seconds));
        tag.bar.setProgress(Math.max(0, Math.min(1, seconds / (double) duration())));
        player.sendActionBar(Messages.component(plugin.messages().raw("combat_actionbar", "seconds", seconds)));
    }
}
