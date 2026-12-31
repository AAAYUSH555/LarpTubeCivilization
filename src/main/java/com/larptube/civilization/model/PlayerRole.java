package com.larptube.civilization.model;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

public enum PlayerRole {
    HARVESTER("Harvester", Material.GOLDEN_HOE, NamedTextColor.GREEN, List.of(
            "Starts with potatoes & wheat seeds",
            "Also gets carrots & oak saplings",
            "Unbreakable Harvester's Hoe (Fortune I)",
            "Role hoe cannot be dropped"
    )),
    BERSERKER("Berserker", Material.IRON_AXE, NamedTextColor.RED, List.of(
            "Deals +1.5 extra melee damage",
            "Moves 15% faster"
    )),
    MINER("Miner", Material.IRON_PICKAXE, NamedTextColor.AQUA, List.of(
            "Mines faster (Haste I)",
            "30% chance for +1 extra ore drop",
            "Unbreakable Miner's Pickaxe (Efficiency I)",
            "Role pickaxe cannot be dropped"
    ));

    private final String displayName;
    private final Material material;
    private final NamedTextColor color;
    private final List<String> description;

    PlayerRole(String displayName, Material material, NamedTextColor color, List<String> description) {
        this.displayName = displayName;
        this.material = material;
        this.color = color;
        this.description = description;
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

    public List<String> getDescription() {
        return description;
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
