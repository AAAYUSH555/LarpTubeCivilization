package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class AirdropManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private record LootEntry(Material material, int minAmount, int maxAmount) {}

    private final LarpTubeCivilization plugin;
    private final Random random = new Random();
    private final Map<String, Integer> droppedCounts = new HashMap<>();
    private final List<LootEntry> lootTable = new ArrayList<>();

    private int maxPerFaction = 50;
    private int minDistance = 100;
    private int maxDistance = 200;
    private int minItems = 3;
    private int maxItems = 6;

    public AirdropManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration dataConfig) {
        droppedCounts.clear();
        lootTable.clear();

        maxPerFaction = Math.max(1, plugin.getConfig().getInt("airdrop.max-per-faction", 50));
        minDistance = Math.max(10, plugin.getConfig().getInt("airdrop.min-distance", 100));
        maxDistance = Math.max(minDistance, plugin.getConfig().getInt("airdrop.max-distance", 200));
        minItems = Math.max(1, plugin.getConfig().getInt("airdrop.min-items", 3));
        maxItems = Math.max(minItems, plugin.getConfig().getInt("airdrop.max-items", 6));

        List<String> rawLoot = plugin.getConfig().getStringList("airdrop.loot");
        for (String entry : rawLoot) {
            String[] parts = entry.split(":");
            String matName = parts[0].trim().toUpperCase(Locale.ROOT);
            Material mat = Material.matchMaterial(matName);
            if (mat == null || !mat.isItem()) continue;

            int minAmt = 1;
            int maxAmt = 1;
            if (parts.length >= 2) {
                String range = parts[1].trim();
                try {
                    if (range.contains("-")) {
                        String[] bounds = range.split("-");
                        minAmt = Math.max(1, Integer.parseInt(bounds[0].trim()));
                        maxAmt = Math.max(minAmt, Integer.parseInt(bounds[1].trim()));
                    } else {
                        minAmt = Math.max(1, Integer.parseInt(range));
                        maxAmt = minAmt;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            minAmt = Math.min(mat.getMaxStackSize(), minAmt);
            maxAmt = Math.min(mat.getMaxStackSize(), maxAmt);
            lootTable.add(new LootEntry(mat, minAmt, maxAmt));
        }

        if (lootTable.isEmpty()) {
            lootTable.add(new LootEntry(Material.BREAD, 4, 12));
            lootTable.add(new LootEntry(Material.COOKED_BEEF, 3, 8));
            lootTable.add(new LootEntry(Material.APPLE, 3, 8));
        }

        ConfigurationSection counts = dataConfig.getConfigurationSection("airdrops");
        if (counts != null) {
            for (String factionId : counts.getKeys(false)) {
                droppedCounts.put(factionId.toLowerCase(Locale.ROOT), counts.getInt(factionId, 0));
            }
        }
    }

    public void save(YamlConfiguration dataConfig) {
        dataConfig.set("airdrops", null);
        for (Map.Entry<String, Integer> entry : droppedCounts.entrySet()) {
            dataConfig.set("airdrops." + entry.getKey(), entry.getValue());
        }
    }

    public int getDroppedCount(String factionId) {
        return droppedCounts.getOrDefault(factionId.toLowerCase(Locale.ROOT), 0);
    }

    public int getMaxPerFaction() {
        return maxPerFaction;
    }

    public void resetCounts() {
        droppedCounts.clear();
        plugin.saveData();
    }

    /**
     * Drops one supply chest with randomized loot between two faction players in range,
     * or 100-200 blocks away from a solo player.
     */
    public Location dropNearFactionPlayer(Faction faction) {
        if (faction == null) return null;

        int current = getDroppedCount(faction.getId());
        if (current >= maxPerFaction) return null;

        List<Player> candidates = new ArrayList<>();
        OneLifeManager olm = plugin.getOneLifeManager();
        for (Player p : plugin.getFactionManager().getOnlineMembers(faction.getId())) {
            if (!olm.isEliminated(p.getUniqueId())) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) return null;

        Player p1 = candidates.get(random.nextInt(candidates.size()));
        Player partner = findNearbyTeammate(p1, candidates, maxDistance * 2.5);

        Location targetPoint;
        String dropNote;
        if (partner != null) {
            double midX = (p1.getLocation().getX() + partner.getLocation().getX()) / 2.0;
            double midZ = (p1.getLocation().getZ() + partner.getLocation().getZ()) / 2.0;
            targetPoint = new Location(p1.getWorld(), midX, p1.getLocation().getY(), midZ);
            dropNote = "between " + p1.getName() + " & " + partner.getName();
        } else {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = minDistance + random.nextDouble() * (maxDistance - minDistance);
            double x = p1.getLocation().getX() + Math.cos(angle) * dist;
            double z = p1.getLocation().getZ() + Math.sin(angle) * dist;
            targetPoint = new Location(p1.getWorld(), x, p1.getLocation().getY(), z);
            dropNote = (int) dist + " blocks from " + p1.getName();
        }

        Location chestLoc = findSafeChestLocation(targetPoint, 10);
        if (chestLoc == null) return null;

        Block block = chestLoc.getBlock();
        block.setType(Material.CHEST);
        if (block.getState() instanceof Chest chest) {
            Inventory inv = chest.getInventory();
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < inv.getSize(); i++) slots.add(i);
            Collections.shuffle(slots, random);

            List<LootEntry> pool = new ArrayList<>(lootTable);
            Collections.shuffle(pool, random);

            int countToPick = minItems + random.nextInt(maxItems - minItems + 1);
            countToPick = Math.min(countToPick, Math.min(pool.size(), slots.size()));

            for (int i = 0; i < countToPick; i++) {
                LootEntry entry = pool.get(i);
                int amount = entry.minAmount() + random.nextInt(entry.maxAmount() - entry.minAmount() + 1);
                inv.setItem(slots.get(i), new ItemStack(entry.material(), amount));
            }
        }

        World world = chestLoc.getWorld();
        if (world != null) {
            Location top = chestLoc.clone().add(0.5, 1.2, 0.5);
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, top, 25, 0.3, 1.5, 0.3, 0.02);
            world.spawnParticle(Particle.FIREWORK, top, 15, 0.4, 0.4, 0.4, 0.08);
            world.playSound(top, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.0f);
        }

        int newCount = current + 1;
        droppedCounts.put(faction.getId(), newCount);
        plugin.saveData();

        Component msg = MM.deserialize(faction.getIconMiniMessage())
                .append(Component.text(" AIRDROP ", NamedTextColor.YELLOW))
                .append(Component.text("dropped (" + dropNote + ") at ", NamedTextColor.WHITE))
                .append(Component.text(chestLoc.getBlockX() + ", " + chestLoc.getBlockY() + ", " + chestLoc.getBlockZ(), NamedTextColor.GREEN))
                .append(Component.text(" (" + newCount + "/" + maxPerFaction + ")", NamedTextColor.GRAY));

        for (Player member : plugin.getFactionManager().getOnlineMembers(faction.getId())) {
            member.sendMessage(msg);
            member.playSound(member.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
        }
        return chestLoc;
    }

    private Player findNearbyTeammate(Player origin, List<Player> candidates, double maxRange) {
        List<Player> inRange = new ArrayList<>();
        double maxSq = maxRange * maxRange;
        for (Player other : candidates) {
            if (other.equals(origin) || !other.getWorld().equals(origin.getWorld())) continue;
            if (other.getLocation().distanceSquared(origin.getLocation()) <= maxSq) {
                inRange.add(other);
            }
        }
        if (inRange.isEmpty()) return null;
        return inRange.get(random.nextInt(inRange.size()));
    }

    private Location findSafeChestLocation(Location origin, int searchRadius) {
        World world = origin.getWorld();
        if (world == null) return null;

        int baseX = origin.getBlockX();
        int baseZ = origin.getBlockZ();

        for (int attempt = 0; attempt < 25; attempt++) {
            int dx = random.nextInt(searchRadius * 2 + 1) - searchRadius;
            int dz = random.nextInt(searchRadius * 2 + 1) - searchRadius;
            int x = baseX + dx;
            int z = baseZ + dz;
            int y = world.getHighestBlockYAt(x, z);

            Block ground = world.getBlockAt(x, y, z);
            Block above = world.getBlockAt(x, y + 1, z);
            if (ground.getType().isSolid() && !above.getType().isSolid() && !above.isLiquid()) {
                return new Location(world, x, y + 1, z);
            }
        }
        int y = world.getHighestBlockYAt(baseX, baseZ);
        return new Location(world, baseX, y + 1, baseZ);
    }
}
