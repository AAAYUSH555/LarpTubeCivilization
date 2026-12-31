package com.larptube.civilization.model;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

import java.util.Locale;

public enum PlayerRole {
    HARVESTER("Harvester", Material.GOLDEN_HOE, NamedTextColor.GREEN),
    BERSERKER("Berserker", Material.IRON_AXE, NamedTextColor.RED),
    MINER("Miner", Material.IRON_PICKAXE, NamedTextColor.AQUA);

    private final String displayName;
    private final Material material;
    private final NamedTextColor color;

    PlayerRole(String displayName, Material material, NamedTextColor color) {
        this.displayName = displayName;
        this.material = material;
        this.color = color;
    }

    public String getId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName() {
        return displayName;
    }

    public Material getMaterial() {
        return material;
    }

    public NamedTextColor getColor() {
        return color;
    }

    public static PlayerRole fromId(String id) {
        if (id == null) return null;
        String lower = id.toLowerCase(Locale.ROOT);
        for (PlayerRole role : values()) {
            if (role.getId().equals(lower)) {
                return role;
            }
        }
        return null;
    }
}
