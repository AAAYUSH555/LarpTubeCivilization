package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.PlayerRole;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RoleManager {
    private static final double DEFAULT_ATTACK_DAMAGE = 1.0;
    private static final double BERSERKER_ATTACK_DAMAGE = 2.5;
    private static final double DEFAULT_MOVE_SPEED = 0.1;
    private static final double BERSERKER_MOVE_SPEED = 0.115;

    private final LarpTubeCivilization plugin;
    private final NamespacedKey boundItemKey;
    private final Map<UUID, PlayerRole> playerRoles = new HashMap<>();

    public RoleManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
        this.boundItemKey = new NamespacedKey(plugin, "role_bound_item");
    }

    public void load(YamlConfiguration dataConfig) {
        playerRoles.clear();
        ConfigurationSection section = dataConfig.getConfigurationSection("roles");
        if (section == null) return;

        for (String uuidStr : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                PlayerRole role = PlayerRole.fromId(section.getString(uuidStr));
                if (role != null) {
                    playerRoles.put(uuid, role);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save(YamlConfiguration dataConfig) {
        dataConfig.set("roles", null);
        for (Map.Entry<UUID, PlayerRole> entry : playerRoles.entrySet()) {
            dataConfig.set("roles." + entry.getKey().toString(), entry.getValue().getId());
        }
    }

    public PlayerRole getRole(UUID uuid) {
        return playerRoles.get(uuid);
    }

    public void setRole(UUID uuid, PlayerRole role) {
        if (role == null) {
            playerRoles.remove(uuid);
        } else {
            playerRoles.put(uuid, role);
        }
        plugin.saveData();
    }

    public void applyRolePerks(Player player) {
        PlayerRole role = getRole(player.getUniqueId());

        // Reset Berserker attributes
        AttributeInstance attackAttr = getAttribute(player, "generic.attack_damage", "attack_damage");
        if (attackAttr != null) {
            attackAttr.setBaseValue(role == PlayerRole.BERSERKER ? BERSERKER_ATTACK_DAMAGE : DEFAULT_ATTACK_DAMAGE);
        }
        AttributeInstance speedAttr = getAttribute(player, "generic.movement_speed", "movement_speed");
        if (speedAttr != null) {
            speedAttr.setBaseValue(role == PlayerRole.BERSERKER ? BERSERKER_MOVE_SPEED : DEFAULT_MOVE_SPEED);
        }

        // Apply or clear Miner Haste I
        if (role == PlayerRole.MINER) {
            player.addPotionEffect(new PotionEffect(
                    PotionEffectType.HASTE,
                    PotionEffect.INFINITE_DURATION,
                    0,
                    true,
                    false,
                    true
            ));
        } else {
            PotionEffect haste = player.getPotionEffect(PotionEffectType.HASTE);
            if (haste != null && haste.isInfinite()) {
                player.removePotionEffect(PotionEffectType.HASTE);
            }
        }
    }

    public void giveStarterKit(Player player, PlayerRole role) {
        if (role == PlayerRole.MINER) {
            giveItems(player, createBoundTool(role));
        } else if (role == PlayerRole.HARVESTER) {
            giveItems(
                    player,
                    createBoundTool(role),
                    new ItemStack(Material.POTATO, 8),
                    new ItemStack(Material.WHEAT_SEEDS, 12),
                    new ItemStack(Material.CARROT, 4),
                    new ItemStack(Material.OAK_SAPLING, 4)
            );
        }
    }

    public void ensureBoundTool(Player player) {
        PlayerRole role = getRole(player.getUniqueId());
        if (role != PlayerRole.MINER && role != PlayerRole.HARVESTER) return;

        for (ItemStack item : player.getInventory().getContents()) {
            if (isBoundItem(item)) return;
        }
        giveItems(player, createBoundTool(role));
    }

    public boolean isBoundItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(boundItemKey, PersistentDataType.STRING);
    }

    public boolean isOre(Material type) {
        return type == Material.ANCIENT_DEBRIS || type.name().endsWith("_ORE");
    }

    private ItemStack createBoundTool(PlayerRole role) {
        ItemStack tool = new ItemStack(role == PlayerRole.MINER ? Material.IRON_PICKAXE : Material.GOLDEN_HOE);
        ItemMeta meta = tool.getItemMeta();
        if (meta != null) {
            String name = role == PlayerRole.MINER ? "Miner's Pickaxe" : "Harvester's Hoe";
            meta.displayName(Component.text(name, role.getColor())
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("Bound to you • Cannot be dropped", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            meta.setUnbreakable(true);
            if (role == PlayerRole.MINER) {
                meta.addEnchant(Enchantment.EFFICIENCY, 1, true);
            } else {
                meta.addEnchant(Enchantment.FORTUNE, 1, true);
            }
            meta.getPersistentDataContainer().set(boundItemKey, PersistentDataType.STRING, role.getId());
            tool.setItemMeta(meta);
        }
        return tool;
    }

    private void giveItems(Player player, ItemStack... items) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(items);
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private AttributeInstance getAttribute(Player player, String legacyKey, String modernKey) {
        Attribute attr = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(legacyKey));
        if (attr == null) {
            attr = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(modernKey));
        }
        return attr != null ? player.getAttribute(attr) : null;
    }
}
