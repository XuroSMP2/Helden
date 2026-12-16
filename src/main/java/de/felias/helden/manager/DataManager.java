package de.felias.helden.manager;

import de.felias.helden.Main;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.logging.Level;

public final class DataManager {

    private final Main plugin;
    private final File file;
    private final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    private final Map<UUID, ItemStack[]> backpacks = new HashMap<>();
    private final Map<String, CacheEntry> caches = new HashMap<>();
    private boolean started;
    private boolean running;
    private boolean playtimeEnabled = true;
    private boolean dirty;

    public record CacheEntry(String owner, List<ItemStack> items) { }

    public DataManager(Main plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public boolean load() {
        if (!file.exists()) {
            return true;
        }
        YamlConfiguration yml = new YamlConfiguration();
        try {
            yml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().log(Level.SEVERE, "data.yml konnte nicht gelesen werden", e);
            return false;
        }
        started = yml.getBoolean("started");
        running = yml.getBoolean("running");
        playtimeEnabled = yml.getBoolean("playtime_enabled", true);

        ConfigurationSection section = yml.getConfigurationSection("players");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection s = section.getConfigurationSection(key);
                PlayerData pd = new PlayerData(UUID.fromString(key));
                pd.name = s.getString("name", "?");
                pd.hearts = s.getInt("hearts", -1);
                pd.eliminated = s.getBoolean("eliminated");
                pd.link = uuid(s.getString("link"));
                pd.target = uuid(s.getString("target"));
                pd.targetSince = s.getLong("target_since");
                pd.playtimeDate = s.getString("playtime_date", "");
                pd.playtimeSeconds = s.getInt("playtime_seconds");
                pd.stealerCooldownUntil = s.getLong("stealer_cooldown");
                pd.pendingRespawn = s.getBoolean("pending_respawn");
                pd.restoreMode = s.getBoolean("restore_mode");
                players.put(pd.uuid, pd);
            }
        }
        ConfigurationSection bags = yml.getConfigurationSection("backpacks");
        if (bags != null) {
            for (String key : bags.getKeys(false)) {
                backpacks.put(UUID.fromString(key), items(bags.getList(key)).toArray(new ItemStack[0]));
            }
        }
        for (Map<?, ?> map : yml.getMapList("death_caches")) {
            caches.put((String) map.get("pos"),
                    new CacheEntry((String) map.get("owner"), items((List<?>) map.get("items"))));
        }
        return true;
    }

    private static List<ItemStack> items(List<?> list) {
        List<ItemStack> result = new ArrayList<>();
        if (list != null) {
            for (Object o : list) {
                result.add(o instanceof ItemStack stack ? stack : null);
            }
        }
        return result;
    }

    private static UUID uuid(String s) {
        return s == null || s.isEmpty() ? null : UUID.fromString(s);
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("started", started);
        yml.set("running", running);
        yml.set("playtime_enabled", playtimeEnabled);
        for (PlayerData pd : players.values()) {
            String p = "players." + pd.uuid + ".";
            yml.set(p + "name", pd.name);
            yml.set(p + "hearts", pd.hearts);
            yml.set(p + "eliminated", pd.eliminated);
            yml.set(p + "link", pd.link == null ? null : pd.link.toString());
            yml.set(p + "target", pd.target == null ? null : pd.target.toString());
            yml.set(p + "target_since", pd.targetSince);
            yml.set(p + "playtime_date", pd.playtimeDate);
            yml.set(p + "playtime_seconds", pd.playtimeSeconds);
            yml.set(p + "stealer_cooldown", pd.stealerCooldownUntil);
            yml.set(p + "pending_respawn", pd.pendingRespawn);
            yml.set(p + "restore_mode", pd.restoreMode);
        }
        backpacks.forEach((id, contents) -> yml.set("backpacks." + id, Arrays.asList(contents)));
        List<Map<String, Object>> list = new ArrayList<>();
        caches.forEach((pos, entry) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("pos", pos);
            map.put("owner", entry.owner());
            map.put("items", entry.items());
            list.add(map);
        });
        yml.set("death_caches", list);

        // Erst in eine Temp-Datei schreiben, damit ein Absturz data.yml nicht zerstört
        File tmp = new File(plugin.getDataFolder(), "data.yml.tmp");
        try {
            yml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "data.yml konnte nicht gespeichert werden", e);
        }
    }

    public void markDirty() { dirty = true; }

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    public PlayerData player(UUID uuid) {
        return players.computeIfAbsent(uuid, PlayerData::new);
    }

    public Collection<PlayerData> players() { return players.values(); }

    public PlayerData byName(String name) {
        for (PlayerData pd : players.values()) {
            if (pd.name.equalsIgnoreCase(name)) {
                return pd;
            }
        }
        return null;
    }

    public String nameOf(UUID uuid) {
        PlayerData pd = uuid == null ? null : players.get(uuid);
        return pd == null ? "-" : pd.name;
    }

    public Map<UUID, ItemStack[]> backpacks() { return backpacks; }
    public Map<String, CacheEntry> caches() { return caches; }

    public boolean isStarted() { return started; }
    public boolean isRunning() { return running; }
    public boolean isPlaytimeEnabled() { return playtimeEnabled; }

    public void setStarted(boolean value) { started = value; dirty = true; }
    public void setRunning(boolean value) { running = value; dirty = true; }
    public void setPlaytimeEnabled(boolean value) { playtimeEnabled = value; dirty = true; }
}
