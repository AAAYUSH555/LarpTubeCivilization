package com.larptube.civilization.gui;

import com.larptube.civilization.model.PlayerRole;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RolePickerGUI implements InventoryHolder {
    private static final Map<Integer, PlayerRole> SLOT_ROLES = Map.of(
            11, PlayerRole.HARVESTER,
            13, PlayerRole.BERSERKER,
            15, PlayerRole.MINER
    );

    private final Inventory inventory;

    public RolePickerGUI() {
        this.inventory = Bukkit.createInventory(
                this,
                27,
                Component.text("Choose Your Role", NamedTextColor.YELLOW)
        );
        populate();
    }

    private void populate() {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.displayName(Component.empty());
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }

        for (Map.Entry<Integer, PlayerRole> entry : SLOT_ROLES.entrySet()) {
            PlayerRole role = entry.getValue();
            ItemStack stack = new ItemStack(role.getMaterial());
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                meta.displayName(Component.text(role.getDisplayName(), role.getColor())
                        .decoration(TextDecoration.ITALIC, false));
                List<Component> lore = new ArrayList<>();
                for (String line : role.getDescription()) {
                    lore.add(Component.text("• " + line, NamedTextColor.WHITE)
                            .decoration(TextDecoration.ITALIC, false));
                }
                lore.add(Component.empty());
                lore.add(Component.text("Click to choose " + role.getDisplayName(), NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
                meta.lore(lore);
                stack.setItemMeta(meta);
            }
            inventory.setItem(entry.getKey(), stack);
        }
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public PlayerRole getRoleForSlot(int slot) {
        return SLOT_ROLES.get(slot);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
