package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class FactionManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final LarpTubeCivilization plugin;
    private final Map<String, Faction> factions = new LinkedHashMap<>();
    private final Map<UUID, String> playerFactions = new HashMap<>();
    private final Map<String, UUID> factionLeaders = new HashMap<>();
    private final Set<UUID> factionChatEnabled = new HashSet<>();
    private final Map<UUID, Location> wandPos1 = new HashMap<>();
    private final Map<UUID, Location> wandPos2 = new HashMap<>();

    private boolean autoAssignOnJoin;
    private boolean friendlyFire;
    private boolean tabPrefix;
    private boolean chatPrefix;
    private boolean bordersEnabled;
    private boolean spawnBorderActive = true;
    private int defaultSpawnRadius;
    private final Random random = new Random();

    public FactionManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration dataConfig) {
        factions.clear();
        playerFactions.clear();
        factionLeaders.clear();

        autoAssignOnJoin = plugin.getConfig().getBoolean("factions.auto-assign-on-join", true);
        friendlyFire = dataConfig.contains("factions.friendly-fire")
                ? dataConfig.getBoolean("factions.friendly-fire")
                : plugin.getConfig().getBoolean("factions.friendly-fire", false);
        bordersEnabled = dataConfig.contains("borders.enabled")
                ? dataConfig.getBoolean("borders.enabled")
                : plugin.getConfig().getBoolean("borders.enabled", false);
        spawnBorderActive = dataConfig.getBoolean("borders.spawn-active", true);
        tabPrefix = plugin.getConfig().getBoolean("factions.tab-prefix", true);
        chatPrefix = plugin.getConfig().getBoolean("factions.chat-prefix", true);
        defaultSpawnRadius = Math.max(0, plugin.getConfig().getInt("factions.default-spawn-radius", 10));

        ConfigurationSection listSection = plugin.getConfig().getConfigurationSection("factions.list");
        if (listSection != null) {
            for (String key : listSection.getKeys(false)) {
                String id = key.toLowerCase(Locale.ROOT);
                String displayName = listSection.getString(key + ".display-name", key);
                String icon = listSection.getString(key + ".icon", "[" + displayName + "]");
                String colorName = listSection.getString(key + ".color", "WHITE");
                NamedTextColor color = NamedTextColor.NAMES.value(colorName.toLowerCase(Locale.ROOT));
                if (color == null) {
                    color = NamedTextColor.WHITE;
                }
                if (icon.contains("<sprite:")) {
                    String colorTag = color.toString().toLowerCase(Locale.ROOT);
                    icon = switch (id) {
                        case "ice" -> "<" + colorTag + ">[❄]</" + colorTag + ">";
                        case "sun" -> "<" + colorTag + ">[☀]</" + colorTag + ">";
                        case "nature" -> "<" + colorTag + ">[☘]</" + colorTag + ">";
                        default -> "<" + colorTag + ">[" + displayName.substring(0, 1).toUpperCase(Locale.ROOT) + "]</" + colorTag + ">";
                    };
                }
                Location spawn = dataConfig.getLocation("spawns." + id);
                int radius = dataConfig.getInt("spawn-radii." + id, -1);
                Location pos1 = dataConfig.getLocation("areas." + id + ".pos1");
                Location pos2 = dataConfig.getLocation("areas." + id + ".pos2");
                Location borderCenter = dataConfig.getLocation("borders." + id + ".center");
                double borderSize = dataConfig.getDouble("borders." + id + ".size", 0);
                factions.put(id, new Faction(id, displayName, icon, color, spawn, radius, pos1, pos2, borderCenter, borderSize));
            }
        }

        ConfigurationSection playersSection = dataConfig.getConfigurationSection("players");
        if (playersSection != null) {
            for (String uuidStr : playersSection.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    String factionId = playersSection.getString(uuidStr, "").toLowerCase(Locale.ROOT);
                    if (factions.containsKey(factionId)) {
                        playerFactions.put(uuid, factionId);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ConfigurationSection leadersSection = dataConfig.getConfigurationSection("leaders");
        if (leadersSection != null) {
            for (String factionId : leadersSection.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(leadersSection.getString(factionId, ""));
                    if (factions.containsKey(factionId.toLowerCase(Locale.ROOT))) {
                        factionLeaders.put(factionId.toLowerCase(Locale.ROOT), uuid);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save(YamlConfiguration dataConfig) {
        dataConfig.set("factions.friendly-fire", friendlyFire);
        dataConfig.set("borders.enabled", bordersEnabled);
        dataConfig.set("spawns", null);
        dataConfig.set("spawn-radii", null);
        dataConfig.set("areas", null);
        dataConfig.set("borders", null);
        dataConfig.set("borders.enabled", bordersEnabled);
        dataConfig.set("borders.spawn-active", spawnBorderActive);
        for (Faction faction : factions.values()) {
            if (faction.getSpawnLocation() != null) {
                dataConfig.set("spawns." + faction.getId(), faction.getSpawnLocation());
            }
            if (faction.getSpawnRadius() >= 0) {
                dataConfig.set("spawn-radii." + faction.getId(), faction.getSpawnRadius());
            }
            if (faction.getPos1() != null) {
                dataConfig.set("areas." + faction.getId() + ".pos1", faction.getPos1());
            }
            if (faction.getPos2() != null) {
                dataConfig.set("areas." + faction.getId() + ".pos2", faction.getPos2());
            }
            if (faction.hasBorder()) {
                dataConfig.set("borders." + faction.getId() + ".center", faction.getBorderCenter());
                dataConfig.set("borders." + faction.getId() + ".size", faction.getBorderSize());
            }
        }
        dataConfig.set("players", null);
        for (Map.Entry<UUID, String> entry : playerFactions.entrySet()) {
            dataConfig.set("players." + entry.getKey().toString(), entry.getValue());
        }
        dataConfig.set("leaders", null);
        for (Map.Entry<String, UUID> entry : factionLeaders.entrySet()) {
            dataConfig.set("leaders." + entry.getKey(), entry.getValue().toString());
        }
    }

    public Collection<Faction> getFactions() {
        return Collections.unmodifiableCollection(factions.values());
    }

    public Faction getFaction(String id) {
        if (id == null) return null;
        return factions.get(id.toLowerCase(Locale.ROOT));
    }

    public Faction getPlayerFaction(UUID uuid) {
        String id = playerFactions.get(uuid);
        return id == null ? null : factions.get(id);
    }

    public void assignPlayer(UUID uuid, Faction faction) {
        String oldId = playerFactions.get(uuid);
        if (oldId != null && (faction == null || !oldId.equals(faction.getId()))
                && uuid.equals(factionLeaders.get(oldId))) {
            removeLeader(oldId);
        }
        if (faction == null) {
            playerFactions.remove(uuid);
        } else {
            playerFactions.put(uuid, faction.getId());
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            applyPlayerFormatting(online);
            applyPlayerBorder(online);
        }
        plugin.saveData();
    }

    public Faction assignBalanced(UUID uuid) {
        if (factions.isEmpty()) return null;
        Faction smallest = null;
        int minCount = Integer.MAX_VALUE;
        for (Faction faction : factions.values()) {
            int count = getTotalMemberCount(faction.getId());
            if (count < minCount) {
                minCount = count;
                smallest = faction;
            }
        }
        if (smallest != null) {
            assignPlayer(uuid, smallest);
        }
        return smallest;
    }

    public int balanceOnlineUnassigned() {
        int assigned = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (getPlayerFaction(player.getUniqueId()) == null) {
                if (assignBalanced(player.getUniqueId()) != null) {
                    assigned++;
                }
            }
        }
        return assigned;
    }

    public int getTotalMemberCount(String factionId) {
        int count = 0;
        for (String id : playerFactions.values()) {
            if (id.equals(factionId)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Counts online players in this faction who are not eliminated in One-Life Mode.
     */
    public int getRemainingPlayerCount(String factionId) {
        int count = 0;
        OneLifeManager oneLife = plugin.getOneLifeManager();
        for (Player player : Bukkit.getOnlinePlayers()) {
            String fId = playerFactions.get(player.getUniqueId());
            if (factionId.equals(fId) && !oneLife.isEliminated(player.getUniqueId())) {
                count++;
            }
        }
        return count;
    }

    public List<Player> getOnlineMembers(String factionId) {
        List<Player> members = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (factionId.equals(playerFactions.get(player.getUniqueId()))) {
                members.add(player);
            }
        }
        return members;
    }

    public int getEffectiveSpawnRadius(Faction faction) {
        if (faction == null) return defaultSpawnRadius;
        return faction.getSpawnRadius() >= 0 ? faction.getSpawnRadius() : defaultSpawnRadius;
    }

    public void setWandPos1(UUID uuid, Location loc) {
        wandPos1.put(uuid, loc.clone());
    }

    public void setWandPos2(UUID uuid, Location loc) {
        wandPos2.put(uuid, loc.clone());
    }

    public Location getWandPos1(UUID uuid) {
        return wandPos1.get(uuid);
    }

    public Location getWandPos2(UUID uuid) {
        return wandPos2.get(uuid);
    }

    public void clearWand(UUID uuid) {
        wandPos1.remove(uuid);
        wandPos2.remove(uuid);
    }

    public int teleportToSpawn(Faction faction) {
        if (faction == null) return 0;
        if (faction.hasArea()) {
            List<Player> members = getOnlineMembers(faction.getId());
            for (Player member : members) {
                member.teleport(findSafeAreaLocation(faction.getPos1(), faction.getPos2()));
            }
            return members.size();
        }
        return teleportFaction(faction, faction.getSpawnLocation());
    }

    public int teleportFaction(Faction faction, Location target) {
        if (faction == null || target == null) return 0;
        int radius = getEffectiveSpawnRadius(faction);
        return teleportFaction(faction, target, radius);
    }

    public int teleportFaction(Faction faction, Location target, int radius) {
        if (faction == null || target == null) return 0;
        List<Player> members = getOnlineMembers(faction.getId());
        for (Player member : members) {
            Location dest = radius > 0 ? findSafeSpreadLocation(target, radius) : target;
            member.teleport(dest);
        }
        return members.size();
    }

    private Location findSafeSpreadLocation(Location center, int radius) {
        World world = center.getWorld();
        if (world == null || radius <= 0) return center;

        int baseX = center.getBlockX();
        int baseZ = center.getBlockZ();

        for (int attempt = 0; attempt < 15; attempt++) {
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dz = random.nextInt(radius * 2 + 1) - radius;
            int x = baseX + dx;
            int z = baseZ + dz;

            int y = world.getHighestBlockYAt(x, z);
            Block ground = world.getBlockAt(x, y, z);
            Block feet = world.getBlockAt(x, y + 1, z);
            Block head = world.getBlockAt(x, y + 2, z);

            Material groundType = ground.getType();
            if (groundType.isSolid()
                    && groundType != Material.MAGMA_BLOCK
                    && groundType != Material.CACTUS
                    && !feet.getType().isSolid()
                    && !head.getType().isSolid()
                    && !feet.isLiquid()) {
                return new Location(world, x + 0.5, y + 1.0, z + 0.5, center.getYaw(), center.getPitch());
            }
        }
        return center;
    }

    private Location findSafeAreaLocation(Location pos1, Location pos2) {
        World world = pos1.getWorld();
        if (world == null) return pos1;

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        Location fallback = new Location(world, (minX + maxX) / 2.0 + 0.5, world.getHighestBlockYAt((minX + maxX) / 2, (minZ + maxZ) / 2) + 1.0, (minZ + maxZ) / 2.0 + 0.5);

        for (int attempt = 0; attempt < 20; attempt++) {
            int x = minX + random.nextInt(Math.max(1, maxX - minX + 1));
            int z = minZ + random.nextInt(Math.max(1, maxZ - minZ + 1));
            int y = world.getHighestBlockYAt(x, z);

            Block ground = world.getBlockAt(x, y, z);
            Block feet = world.getBlockAt(x, y + 1, z);
            Block head = world.getBlockAt(x, y + 2, z);

            Material groundType = ground.getType();
            if (groundType.isSolid()
                    && groundType != Material.MAGMA_BLOCK
                    && groundType != Material.CACTUS
                    && !feet.getType().isSolid()
                    && !head.getType().isSolid()
                    && !feet.isLiquid()) {
                return new Location(world, x + 0.5, y + 1.0, z + 0.5);
            }
        }
        return fallback;
    }

    public void applyPlayerFormatting(Player player) {
        if (!tabPrefix) return;
        Faction faction = getPlayerFaction(player.getUniqueId());
        if (faction == null) {
            player.playerListName(Component.text(player.getName(), NamedTextColor.GRAY));
        } else {
            Component prefix = MM.deserialize(faction.getIconMiniMessage()).append(Component.space());
            if (isLeader(player.getUniqueId())) {
                prefix = prefix.append(Component.text("★ ", NamedTextColor.GOLD));
            }
            player.playerListName(prefix.append(Component.text(player.getName(), faction.getColor())));
        }
    }

    public boolean isLeader(UUID uuid) {
        return factionLeaders.containsValue(uuid);
    }

    public UUID getLeader(String factionId) {
        return factionLeaders.get(factionId.toLowerCase(Locale.ROOT));
    }

    public boolean areBordersEnabled() {
        return bordersEnabled;
    }

    public void setBordersEnabled(boolean enabled) {
        this.bordersEnabled = enabled;
        if (enabled) {
            this.spawnBorderActive = true;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyPlayerBorder(player);
        }
        plugin.saveData();
    }

    public void setBorderMode(String mode) {
        if (mode == null) return;
        switch (mode.trim().toLowerCase(Locale.ROOT)) {
            case "spawn" -> {
                this.bordersEnabled = true;
                this.spawnBorderActive = true;
            }
            case "territory" -> {
                this.bordersEnabled = true;
                this.spawnBorderActive = false;
            }
            case "open", "off" -> {
                this.bordersEnabled = false;
                this.spawnBorderActive = false;
            }
            default -> {
                return;
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyPlayerBorder(player);
        }
        plugin.saveData();
    }

    public boolean isSpawnBorderEnforced(Faction faction) {
        return bordersEnabled && spawnBorderActive && faction != null && faction.hasBorder();
    }

    public void setFactionBorder(Faction faction, Location center, double size) {
        if (faction == null) return;
        faction.setBorderCenter(center);
        faction.setBorderSize(size);
        plugin.saveData();
        if (bordersEnabled) {
            for (Player member : getOnlineMembers(faction.getId())) {
                applyPlayerBorder(member);
            }
        }
    }

    public void clearFactionBorder(Faction faction) {
        if (faction == null) return;
        faction.setBorderCenter(null);
        faction.setBorderSize(0);
        plugin.saveData();
        for (Player member : getOnlineMembers(faction.getId())) {
            applyPlayerBorder(member);
        }
    }

    public void applyPlayerBorder(Player player) {
        Faction faction = getPlayerFaction(player.getUniqueId());
        if (!isSpawnBorderEnforced(faction)) {
            player.setWorldBorder(null);
            return;
        }
        Location center = faction.getBorderCenter();
        if (!player.getWorld().equals(center.getWorld())) {
            player.setWorldBorder(null);
            return;
        }
        WorldBorder border = Bukkit.createWorldBorder();
        border.setCenter(center.getX(), center.getZ());
        border.setSize(faction.getBorderSize());
        player.setWorldBorder(border);
    }

    /**
     * Checks if a location is strictly outside the faction's manual square WorldBorder.
     */
    public boolean isOutsideBorder(Faction faction, Location loc) {
        if (faction == null || !faction.hasBorder() || loc == null || loc.getWorld() == null) return false;
        Location center = faction.getBorderCenter();
        if (!loc.getWorld().equals(center.getWorld())) return false;
        double half = faction.getBorderSize() / 2.0 + 0.05;
        return Math.abs(loc.getX() - center.getX()) > half || Math.abs(loc.getZ() - center.getZ()) > half;
    }

    /**
     * Safety net run every 4 ticks to catch relog glitches, pistons, boats, beds, or lagged clients.
     */
    public void enforceAllBorders() {
        if (!bordersEnabled) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            enforcePlayerBounds(player);
        }
    }

    public void enforcePlayerBounds(Player player) {
        if (!bordersEnabled || player == null || !player.isOnline()) return;
        Faction own = getPlayerFaction(player.getUniqueId());
        if (own == null) return;

        Location loc = player.getLocation();
        if (isSpawnBorderEnforced(own)) {
            if (isOutsideBorder(own, loc)) {
                applyPlayerBorder(player);
                pullBackInsideSpawnBorder(player, own);
                player.sendActionBar(Component.text("Cannot leave your spawn border!", NamedTextColor.RED));
            }
            return;
        }

        Faction enemy = getCloserEnemyFaction(own, loc);
        if (enemy != null) {
            pullBackToOwnTerritory(player, own);
            player.sendActionBar(Component.text("Cannot enter " + enemy.getDisplayName() + " territory while borders are ON!", NamedTextColor.RED));
        }
    }

    public void pullBackInsideSpawnBorder(Player player, Faction faction) {
        if (player.isInsideVehicle()) {
            player.leaveVehicle();
        }
        Location loc = player.getLocation();
        Location center = faction.getBorderCenter();
        if (center == null || !loc.getWorld().equals(center.getWorld())) return;

        double half = Math.max(1.0, faction.getBorderSize() / 2.0);
        double dx = loc.getX() - center.getX();
        double dz = loc.getZ() - center.getZ();
        double overshoot = Math.max(Math.abs(dx), Math.abs(dz)) - half;

        Location spawn = faction.getSpawnLocation();
        if (overshoot > 3.0 && spawn != null && spawn.getWorld().equals(loc.getWorld()) && !isOutsideBorder(faction, spawn)) {
            player.teleport(spawn);
            return;
        }

        double insetHalf = Math.max(0.5, half - 0.6);
        double targetX = Math.max(center.getX() - insetHalf, Math.min(center.getX() + insetHalf, loc.getX()));
        double targetZ = Math.max(center.getZ() - insetHalf, Math.min(center.getZ() + insetHalf, loc.getZ()));
        Location target = new Location(loc.getWorld(), targetX, loc.getY(), targetZ, loc.getYaw(), loc.getPitch());
        if (target.getBlock().getType().isSolid() || target.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
            int safeY = loc.getWorld().getHighestBlockYAt(target.getBlockX(), target.getBlockZ()) + 1;
            target.setY(safeY);
        }
        player.teleport(target);
        player.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
    }

    public void pullBackToOwnTerritory(Player player, Faction own) {
        Location ownSpawn = own.getSpawnLocation();
        if (ownSpawn == null || !ownSpawn.getWorld().equals(player.getWorld())) return;

        Location loc = player.getLocation();
        // Check how far past the closest enemy dividing line the player is
        double maxOvershoot = 0.0;
        for (Faction other : factions.values()) {
            if (other.getId().equals(own.getId())) continue;
            Location otherSpawn = other.getSpawnLocation();
            if (otherSpawn == null || !otherSpawn.getWorld().equals(loc.getWorld())) continue;
            double ax = ownSpawn.getX(), az = ownSpawn.getZ();
            double bx = otherSpawn.getX(), bz = otherSpawn.getZ();
            double len = Math.hypot(bx - ax, bz - az);
            if (len < 1.0) continue;
            double nx = (bx - ax) / len, nz = (bz - az) / len;
            double dist = (loc.getX() - (ax + bx) / 2.0) * nx + (loc.getZ() - (az + bz) / 2.0) * nz;
            if (dist > maxOvershoot) {
                maxOvershoot = dist;
            }
        }

        if (player.isInsideVehicle() || maxOvershoot > 6.0) {
            if (player.isInsideVehicle()) {
                player.leaveVehicle();
            }
            player.teleport(ownSpawn);
            return;
        }

        org.bukkit.util.Vector push = ownSpawn.toVector().subtract(loc.toVector()).setY(0);
        if (push.lengthSquared() > 0.001) {
            player.setVelocity(push.normalize().multiply(0.65).setY(0.1));
        }
    }

    /**
     * Returns the other faction whose spawn point is strictly closer to loc than the given faction's spawn.
     * Used for automatic dividing lines when no manual WorldBorder is set.
     */
    public Faction getCloserEnemyFaction(Faction own, Location loc) {
        if (own == null || loc == null || loc.getWorld() == null) return null;
        Location ownSpawn = own.getSpawnLocation();
        if (ownSpawn == null || !loc.getWorld().equals(ownSpawn.getWorld())) return null;

        double ownDx = loc.getX() - ownSpawn.getX();
        double ownDz = loc.getZ() - ownSpawn.getZ();
        double ownDistSq = ownDx * ownDx + ownDz * ownDz;

        Faction closestEnemy = null;
        double closestDistSq = ownDistSq;

        for (Faction other : factions.values()) {
            if (other.getId().equals(own.getId())) continue;
            Location otherSpawn = other.getSpawnLocation();
            if (otherSpawn == null || !loc.getWorld().equals(otherSpawn.getWorld())) continue;

            double dx = loc.getX() - otherSpawn.getX();
            double dz = loc.getZ() - otherSpawn.getZ();
            double distSq = dx * dx + dz * dz;
            if (distSq < closestDistSq) {
                closestDistSq = distSq;
                closestEnemy = other;
            }
        }
        return closestEnemy;
    }

    /**
     * Spawns a visible vertical particle wall along the dividing line whenever a player is near it.
     */
    public void spawnTerritoryBorderParticles() {
        if (!bordersEnabled) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Faction own = getPlayerFaction(player.getUniqueId());
            if (own == null || isSpawnBorderEnforced(own)) continue;
            Location ownSpawn = own.getSpawnLocation();
            if (ownSpawn == null || !player.getWorld().equals(ownSpawn.getWorld())) continue;

            Location pLoc = player.getLocation();
            for (Faction other : factions.values()) {
                if (other.getId().equals(own.getId())) continue;
                Location otherSpawn = other.getSpawnLocation();
                if (otherSpawn == null || !player.getWorld().equals(otherSpawn.getWorld())) continue;

                // Perpendicular bisector between ownSpawn (A) and otherSpawn (B)
                double ax = ownSpawn.getX(), az = ownSpawn.getZ();
                double bx = otherSpawn.getX(), bz = otherSpawn.getZ();
                double mx = (ax + bx) / 2.0, mz = (az + bz) / 2.0;
                double nx = bx - ax, nz = bz - az;
                double len = Math.hypot(nx, nz);
                if (len < 1.0) continue;
                nx /= len;
                nz /= len;

                // Signed distance from player to dividing line (negative = own side, positive = enemy side)
                double dist = (pLoc.getX() - mx) * nx + (pLoc.getZ() - mz) * nz;
                if (Math.abs(dist) > 22.0) continue;

                // Closest point on the dividing line to the player
                double cx = pLoc.getX() - dist * nx;
                double cz = pLoc.getZ() - dist * nz;
                // Tangent vector along the dividing line
                double tx = -nz, tz = nx;

                Particle.DustOptions dust = new Particle.DustOptions(toBukkitColor(other.getColor()), 1.4f);
                double baseY = pLoc.getY();
                for (int along = -10; along <= 10; along += 2) {
                    double wx = cx + tx * along;
                    double wz = cz + tz * along;
                    for (int h = 0; h <= 6; h += 2) {
                        player.spawnParticle(Particle.DUST, wx, baseY + h, wz, 1, 0, 0, 0, 0, dust);
                    }
                }
            }
        }
    }

    private Color toBukkitColor(NamedTextColor color) {
        if (color == NamedTextColor.BLUE || color == NamedTextColor.DARK_BLUE) return Color.fromRGB(85, 85, 255);
        if (color == NamedTextColor.AQUA || color == NamedTextColor.DARK_AQUA) return Color.fromRGB(85, 255, 255);
        if (color == NamedTextColor.GOLD) return Color.fromRGB(255, 170, 0);
        if (color == NamedTextColor.YELLOW) return Color.fromRGB(255, 220, 60);
        if (color == NamedTextColor.DARK_GREEN) return Color.fromRGB(0, 170, 0);
        if (color == NamedTextColor.GREEN) return Color.fromRGB(85, 255, 85);
        if (color == NamedTextColor.RED || color == NamedTextColor.DARK_RED) return Color.fromRGB(255, 85, 85);
        return Color.fromRGB(255, 255, 255);
    }

    public boolean setLeader(Player player) {
        Faction faction = getPlayerFaction(player.getUniqueId());
        if (faction == null) return false;

        UUID oldLeaderUuid = factionLeaders.put(faction.getId(), player.getUniqueId());
        if (oldLeaderUuid != null && !oldLeaderUuid.equals(player.getUniqueId())) {
            Player oldLeader = Bukkit.getPlayer(oldLeaderUuid);
            if (oldLeader != null) {
                clearLeaderPerks(oldLeader);
                applyPlayerFormatting(oldLeader);
            }
        }

        applyLeaderPerks(player);
        applyPlayerFormatting(player);
        plugin.saveData();
        return true;
    }

    public boolean removeLeader(String factionId) {
        UUID removed = factionLeaders.remove(factionId.toLowerCase(Locale.ROOT));
        if (removed == null) return false;
        Player oldLeader = Bukkit.getPlayer(removed);
        if (oldLeader != null) {
            clearLeaderPerks(oldLeader);
            applyPlayerFormatting(oldLeader);
        }
        plugin.saveData();
        return true;
    }

    private Attribute getMaxHealthAttribute() {
        Attribute attr = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic.max_health"));
        if (attr == null) {
            attr = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("max_health"));
        }
        return attr;
    }

    public void applyLeaderPerks(Player player) {
        Attribute attr = getMaxHealthAttribute();
        AttributeInstance maxHealth = attr != null ? player.getAttribute(attr) : null;
        if (maxHealth != null) {
            maxHealth.setBaseValue(40.0);
            player.setHealth(40.0);
        }
        player.setGlowing(false);
        player.removePotionEffect(PotionEffectType.GLOWING);
    }

    public void setFactionIcon(Faction faction, String iconMiniMessage) {
        if (faction == null) return;
        plugin.getConfig().set("factions.list." + faction.getId() + ".icon", iconMiniMessage);
        plugin.saveConfig();
        factions.put(faction.getId(), new Faction(
                faction.getId(),
                faction.getDisplayName(),
                iconMiniMessage,
                faction.getColor(),
                faction.getSpawnLocation(),
                faction.getSpawnRadius(),
                faction.getPos1(),
                faction.getPos2(),
                faction.getBorderCenter(),
                faction.getBorderSize()
        ));
        for (Player p : Bukkit.getOnlinePlayers()) {
            applyPlayerFormatting(p);
        }
        plugin.getScoreboardManager().updateAll();
    }

    public void spawnLeaderCrownParticles() {
        if (factionLeaders.isEmpty()) return;
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 210, 0), 0.70f);
        Particle.DustOptions gem = new Particle.DustOptions(Color.fromRGB(255, 50, 50), 0.55f);
        for (UUID leaderId : factionLeaders.values()) {
            Player leader = Bukkit.getPlayer(leaderId);
            if (leader == null || !leader.isOnline() || leader.isDead()) continue;
            Location base = leader.getLocation().add(0, 2.12, 0);
            World world = base.getWorld();
            if (world == null) continue;

            // Crown base band (16 points)
            for (int i = 0; i < 16; i++) {
                double angle = (Math.PI * 2 / 16) * i;
                double x = Math.cos(angle) * 0.30;
                double z = Math.sin(angle) * 0.30;
                world.spawnParticle(Particle.DUST, base.getX() + x, base.getY(), base.getZ() + z, 1, 0, 0, 0, 0, gold);
            }

            // 4 triangular crown spikes (/\) + jewel tips
            for (int i = 0; i < 4; i++) {
                double angle = (Math.PI / 2) * i;
                double leftAngle = angle - 0.24;
                double rightAngle = angle + 0.24;

                world.spawnParticle(Particle.DUST, base.getX() + Math.cos(leftAngle) * 0.30, base.getY() + 0.11, base.getZ() + Math.sin(leftAngle) * 0.30, 1, 0, 0, 0, 0, gold);
                world.spawnParticle(Particle.DUST, base.getX() + Math.cos(rightAngle) * 0.30, base.getY() + 0.11, base.getZ() + Math.sin(rightAngle) * 0.30, 1, 0, 0, 0, 0, gold);

                double tipX = base.getX() + Math.cos(angle) * 0.30;
                double tipZ = base.getZ() + Math.sin(angle) * 0.30;
                world.spawnParticle(Particle.DUST, tipX, base.getY() + 0.22, tipZ, 1, 0, 0, 0, 0, gold);
                world.spawnParticle(Particle.DUST, tipX, base.getY() + 0.29, tipZ, 1, 0, 0, 0, 0, gem);
            }
        }
    }

    public void clearLeaderPerks(Player player) {
        Attribute attr = getMaxHealthAttribute();
        AttributeInstance maxHealth = attr != null ? player.getAttribute(attr) : null;
        if (maxHealth != null && maxHealth.getBaseValue() > 20.0) {
            maxHealth.setBaseValue(20.0);
            if (player.getHealth() > 20.0) {
                player.setHealth(20.0);
            }
        }
        player.setGlowing(false);
        player.removePotionEffect(PotionEffectType.GLOWING);
    }

    public boolean isAutoAssignOnJoin() {
        return autoAssignOnJoin;
    }

    public boolean isFriendlyFire() {
        return friendlyFire;
    }

    public void setFriendlyFire(boolean friendlyFire) {
        this.friendlyFire = friendlyFire;
        plugin.saveData();
    }

    public boolean isChatPrefix() {
        return chatPrefix;
    }

    public boolean isFactionChatEnabled(UUID uuid) {
        return factionChatEnabled.contains(uuid);
    }

    public void setFactionChat(UUID uuid, boolean enabled) {
        if (enabled) {
            factionChatEnabled.add(uuid);
        } else {
            factionChatEnabled.remove(uuid);
        }
    }

    public boolean toggleFactionChat(UUID uuid) {
        if (factionChatEnabled.contains(uuid)) {
            factionChatEnabled.remove(uuid);
            return false;
        }
        factionChatEnabled.add(uuid);
        return true;
    }
}
