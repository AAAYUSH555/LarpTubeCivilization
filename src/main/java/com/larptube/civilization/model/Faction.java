package com.larptube.civilization.model;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;

public class Faction {
    private final String id;
    private final String displayName;
    private final String iconMiniMessage;
    private final NamedTextColor color;
    private Location spawnLocation;
    private int spawnRadius;
    private Location pos1;
    private Location pos2;
    private Location borderCenter;
    private double borderSize;

    public Faction(String id, String displayName, String iconMiniMessage, NamedTextColor color,
                   Location spawnLocation, int spawnRadius, Location pos1, Location pos2,
                   Location borderCenter, double borderSize) {
        this.id = id;
        this.displayName = displayName;
        this.iconMiniMessage = iconMiniMessage;
        this.color = color;
        this.spawnLocation = spawnLocation;
        this.spawnRadius = spawnRadius;
        this.pos1 = pos1;
        this.pos2 = pos2;
        this.borderCenter = borderCenter;
        this.borderSize = borderSize;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIconMiniMessage() {
        return iconMiniMessage;
    }

    public NamedTextColor getColor() {
        return color;
    }

    public Location getSpawnLocation() {
        return spawnLocation == null ? null : spawnLocation.clone();
    }

    public void setSpawnLocation(Location spawnLocation) {
        this.spawnLocation = spawnLocation == null ? null : spawnLocation.clone();
    }

    public int getSpawnRadius() {
        return spawnRadius;
    }

    public void setSpawnRadius(int spawnRadius) {
        this.spawnRadius = spawnRadius;
    }

    public Location getPos1() {
        return pos1 == null ? null : pos1.clone();
    }

    public void setPos1(Location pos1) {
        this.pos1 = pos1 == null ? null : pos1.clone();
    }

    public Location getPos2() {
        return pos2 == null ? null : pos2.clone();
    }

    public void setPos2(Location pos2) {
        this.pos2 = pos2 == null ? null : pos2.clone();
    }

    public boolean hasArea() {
        return pos1 != null && pos2 != null
                && pos1.getWorld() != null
                && pos1.getWorld().equals(pos2.getWorld());
    }

    public Location getBorderCenter() {
        return borderCenter == null ? null : borderCenter.clone();
    }

    public void setBorderCenter(Location borderCenter) {
        this.borderCenter = borderCenter == null ? null : borderCenter.clone();
    }

    public double getBorderSize() {
        return borderSize;
    }

    public void setBorderSize(double borderSize) {
        this.borderSize = borderSize;
    }

    public boolean hasBorder() {
        return borderCenter != null && borderCenter.getWorld() != null && borderSize > 0;
    }
}
