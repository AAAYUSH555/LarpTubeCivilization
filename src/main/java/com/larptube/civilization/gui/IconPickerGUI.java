package com.larptube.civilization.gui;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;

public class IconPickerGUI implements InventoryHolder {
    private record IconOption(Material material, String symbol, String label) {}

    private static final List<IconOption> OPTIONS = List.of(
            new IconOption(Material.BLUE_ICE, "[❄]", "Snowflake"),
            new IconOption(Material.SUNFLOWER, "[☀]", "Sun"),
            new IconOption(Material.EMERALD, "[☘]", "Clover"),
            new IconOption(Material.DIAMOND_SWORD, "[⚔]", "Swords"),
            new IconOption(Material.SHIELD, "[⛊]", "Shield"),
            new IconOption(Material.NETHER_STAR, "[★]", "Star"),
            new IconOption(Material.BLAZE_POWDER, "[🔥]", "Flame"),
            new IconOption(Material.SKELETON_SKULL, "[☠]", "Skull"),
            new IconOption(Material.LIGHTNING_ROD, "[⚡]", "Bolt"),
            new IconOption(Material.GOLD_INGOT, "[👑]", "Crown"),
            new IconOption(Material.WHITE_BANNER, "[⚑]", "Banner"),
            new IconOption(Material.DIAMOND, "[♦]", "Diamond"),
            new IconOption(Material.APPLE, "[♥]", "Heart"),
            new IconOption(Material.ENDER_PEARL, "[✦]", "Spark"),
            new IconOption(Material.COMPASS, "[❖]", "Compass"),
            new IconOption(Material.IRON_AXE, "[⚒]", "Axes"),
            new IconOption(Material.BOW, "[🏹]", "Bow"),
            new IconOption(Material.TOTEM_OF_UNDYING, "[✚]", "Cross")
    );

    private final Faction faction;
    private final Inventory inventory;

    public IconPickerGUI(LarpTubeCivilization plugin, Faction faction, int page) {
        this.faction = faction;
        this.inventory = Bukkit.createInventory(
                this,
                27,
                Component.text("Pick Icon: " + faction.getDisplayName(), NamedTextColor.YELLOW)
        );
        populate();
    }

    private void populate() {
        for (int i = 0; i < OPTIONS.size() && i < 27; i++) {
            IconOption opt = OPTIONS.get(i);
            ItemStack stack = new ItemStack(opt.material());
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(opt.symbol() + " " + opt.label(), faction.getColor()));
                meta.lore(List.of(Component.text("Click to set as faction icon", NamedTextColor.GREEN)));
                stack.setItemMeta(meta);
            }
            inventory.setItem(i, stack);
        }
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public String getFactionId() {
        return faction.getId();
    }

    public String getIconForSlot(int slot) {
        if (slot < 0 || slot >= OPTIONS.size()) return null;
        String colorTag = faction.getColor().toString().toLowerCase(Locale.ROOT);
        return "<" + colorTag + ">" + OPTIONS.get(slot).symbol() + "</" + colorTag + ">";
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
