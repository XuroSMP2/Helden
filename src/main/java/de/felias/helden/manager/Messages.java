package de.felias.helden.manager;

import de.felias.helden.Main;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

public final class Messages {

    private final Main plugin;

    public Messages(Main plugin) {
        this.plugin = plugin;
    }

    public static Component component(String legacy) {
        return LegacyComponentSerializer.legacySection().deserialize(legacy);
    }

    /** Text ohne Prefix. Platzhalter als Paare: "name", wert. */
    public String raw(String key, Object... placeholders) {
        String text = plugin.getConfig().getString("messages." + key, key);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            text = text.replace("{" + placeholders[i] + "}", String.valueOf(placeholders[i + 1]));
        }
        return text;
    }

    public void send(CommandSender to, String key, Object... placeholders) {
        to.sendMessage(component(raw("prefix") + raw(key, placeholders)));
    }

    public void broadcast(String key, Object... placeholders) {
        Bukkit.broadcast(component(raw("prefix") + raw(key, placeholders)));
    }
}
