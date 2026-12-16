package de.felias.helden.manager;

import de.felias.helden.Main;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Alle Spezial-Items und ihre Rezepte. */
public final class ItemManager {

    public enum CustomItem {
        BACKPACK("rucksack", "§6Rucksack", Material.LEATHER_HORSE_ARMOR, 1001, "§7Rechtsklick zum Öffnen"),
        GRAPPLING_HOOK("greifhaken", "§bGreifhaken", Material.FISHING_ROD, 1002, "§7Rechtsklick: schießen / ziehen, Sneak: lösen"),
        SOUL_AMULET("soul_amulet", "§dSoul Amulet", Material.HEART_OF_THE_SEA, 1003, "§7Rechtsklick: +1 Herz"),
        BROKEN_AMULET("broken_amulet", "§8Broken Soul Amulet", Material.FIREWORK_STAR, 1004, "§7Raubt ein Herz"),
        SOUL_STEALER("soul_stealer", "§4Soul Stealer", Material.NETHERITE_SWORD, 1005, "§7Ein Kill raubt ein Herz"),
        CROWN("krone", "§eKrone der Helden", Material.GOLDEN_HELMET, 1006, "§7+1 Herz, aber alle sehen dich"),
        LIFE_SAVER("life_saver", "§aLife Saver", Material.NAUTILUS_SHELL, 1007, "§7Rettet beim PvP-Tod ein Herz");

        public final String id;
        public final String displayName;
        final Material material;
        final int modelData;
        final String lore;

        CustomItem(String id, String displayName, Material material, int modelData, String lore) {
            this.id = id;
            this.displayName = displayName;
            this.material = material;
            this.modelData = modelData;
            this.lore = lore;
        }

        public static CustomItem byId(String id) {
            for (CustomItem item : values()) {
                if (item.id.equalsIgnoreCase(id)) {
                    return item;
                }
            }
            return null;
        }
    }

    private final Main plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey backpackKey;

    public ItemManager(Main plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "item");
        this.backpackKey = new NamespacedKey(plugin, "backpack_id");
    }

    public NamespacedKey backpackKey() {
        return backpackKey;
    }

    @SuppressWarnings("deprecation")
    public ItemStack create(CustomItem type) {
        ItemStack stack = new ItemStack(type.material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Messages.component(type.displayName).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Messages.component(type.lore).decoration(TextDecoration.ITALIC, false)));
        meta.setCustomModelData(type.modelData);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, type.id);
        if (type == CustomItem.CROWN || type == CustomItem.GRAPPLING_HOOK) {
            meta.setUnbreakable(true);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public CustomItem type(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        String id = stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        return id == null ? null : CustomItem.byId(id);
    }

    public boolean is(ItemStack stack, CustomItem type) {
        return type(stack) == type;
    }

    public void give(Player player, CustomItem type) {
        player.getInventory().addItem(create(type)).values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    public void checkBrokenAmulet(Player player) {
        if (!plugin.getConfig().getBoolean("broken_amulet.trigger_on_receive", true)) {
            return;
        }
        for (ItemStack stack : player.getInventory().getContents()) {
            if (is(stack, CustomItem.BROKEN_AMULET)) {
                useBrokenAmulet(player, stack);
                return;
            }
        }
    }

    public void useBrokenAmulet(Player player, ItemStack stack) {
        GameMode mode = player.getGameMode();
        if (!plugin.data().isRunning() || player.isDead() || !plugin.hearts().isAlive(player)
                || (mode != GameMode.SURVIVAL && mode != GameMode.ADVENTURE)) {
            return;
        }
        stack.setAmount(stack.getAmount() - 1);
        plugin.messages().send(player, "broken_amulet");
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_HURT, 1f, 0.7f);
        plugin.hearts().lose(player.getUniqueId(), 1);
    }

    private ShapedRecipe recipe(CustomItem type, String... shape) {
        NamespacedKey key = new NamespacedKey(plugin, type.id);
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, create(type));
        recipe.shape(shape);
        return recipe;
    }

    public void registerRecipes() {
        ShapedRecipe backpack = recipe(CustomItem.BACKPACK, "LLL", "LCL", "LLL");
        backpack.setIngredient('L', Material.LEATHER);
        backpack.setIngredient('C', Material.CHEST);
        Bukkit.addRecipe(backpack);

        ShapedRecipe hook = recipe(CustomItem.GRAPPLING_HOOK, "I I", " S ", " I ");
        hook.setIngredient('I', Material.IRON_INGOT);
        hook.setIngredient('S', Material.STRING);
        Bukkit.addRecipe(hook);

        ShapedRecipe amulet = recipe(CustomItem.SOUL_AMULET, "DGD", "GNG", "DGD");
        amulet.setIngredient('D', Material.DIAMOND);
        amulet.setIngredient('G', Material.GOLD_BLOCK);
        amulet.setIngredient('N', Material.NETHER_STAR);
        Bukkit.addRecipe(amulet);

        if (plugin.getConfig().getBoolean("soul_stealer_enabled", true)) {
            ShapedRecipe stealer = recipe(CustomItem.SOUL_STEALER, "DND", " S ", "D D");
            stealer.setIngredient('D', Material.DIAMOND_BLOCK);
            stealer.setIngredient('N', Material.NETHER_STAR);
            stealer.setIngredient('S', Material.NETHERITE_SWORD);
            Bukkit.addRecipe(stealer);
        }

        ShapedRecipe saver = recipe(CustomItem.LIFE_SAVER, "GGG", "GTG", "GGG");
        saver.setIngredient('G', Material.GOLDEN_APPLE);
        saver.setIngredient('T', Material.TOTEM_OF_UNDYING);
        Bukkit.addRecipe(saver);
    }
}
