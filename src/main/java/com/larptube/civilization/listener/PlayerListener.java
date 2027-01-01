package com.larptube.civilization.listener;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.gui.IconPickerGUI;
import com.larptube.civilization.gui.RolePickerGUI;
import com.larptube.civilization.manager.FactionManager;
import com.larptube.civilization.manager.OneLifeManager;
import com.larptube.civilization.manager.RoleManager;
import com.larptube.civilization.model.Faction;
import com.larptube.civilization.model.Phase;
import com.larptube.civilization.model.PlayerRole;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.util.Vector;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class PlayerListener implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final LarpTubeCivilization plugin;
    private final Map<UUID, Double> hungerRemainder = new HashMap<>();
    private final Random random = new Random();

    public PlayerListener(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        OneLifeManager oneLife = plugin.getOneLifeManager();
        if (oneLife.isEnabled() && oneLife.isEliminated(event.getUniqueId())) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, oneLife.getKickComponent());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        FactionManager fm = plugin.getFactionManager();

        if (fm.getPlayerFaction(player.getUniqueId()) == null) {
            if (plugin.getPhaseManager().isEntryLocked()) {
                player.sendMessage(Component.text("Preparation has ended! Ask a staff member to assign your faction and teleport you.", net.kyori.adventure.text.format.NamedTextColor.YELLOW));
            } else if (fm.isAutoAssignOnJoin()) {
                Faction assigned = fm.assignBalanced(player.getUniqueId());
                if (assigned != null) {
                    player.sendMessage(Component.text("You have been assigned to the ")
                            .append(MM.deserialize(assigned.getIconMiniMessage()))
                            .append(Component.text(" " + assigned.getDisplayName() + " faction!")));
                }
            }
        }

        fm.applyPlayerFormatting(player);
        fm.applyPlayerBorder(player);
        if (fm.isLeader(player.getUniqueId())) {
            fm.applyLeaderPerks(player);
        } else {
            fm.clearLeaderPerks(player);
        }
        plugin.getScoreboardManager().setupPlayer(player);
        plugin.getBossBarManager().addPlayer(player);
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();

        RoleManager rm = plugin.getRoleManager();
        if (rm.getRole(player.getUniqueId()) == null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && rm.getRole(player.getUniqueId()) == null) {
                    new RolePickerGUI().open(player);
                }
            }, 5L);
        } else {
            rm.applyRolePerks(player);
        }

        // Re-send per-player WorldBorder after login packets finish so the client cannot lose it on rejoin
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            fm.applyPlayerBorder(player);
            fm.enforcePlayerBounds(player);
        }, 10L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            fm.applyPlayerBorder(player);
        }, 40L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        hungerRemainder.remove(event.getPlayer().getUniqueId());
        plugin.getScoreboardManager().removePlayer(event.getPlayer());
        plugin.getBossBarManager().removePlayer(event.getPlayer());
        Bukkit.getScheduler().runTask(plugin, () -> {
            plugin.getScoreboardManager().updateAll();
            plugin.getBossBarManager().update();
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onTerritoryMove(PlayerMoveEvent event) {
        FactionManager fm = plugin.getFactionManager();
        if (!fm.areBordersEnabled()) return;

        org.bukkit.Location from = event.getFrom();
        org.bukkit.Location to = event.getTo();
        if (Math.abs(from.getX() - to.getX()) < 0.01 && Math.abs(from.getZ() - to.getZ()) < 0.01) return;

        Player player = event.getPlayer();
        Faction own = fm.getPlayerFaction(player.getUniqueId());
        if (own == null) return;

        if (fm.isSpawnBorderEnforced(own)) {
            if (!fm.isOutsideBorder(own, to)) return;
            player.sendActionBar(Component.text("Cannot leave your spawn border!", NamedTextColor.RED));
            if (!fm.isOutsideBorder(own, from)) {
                event.setTo(from);
            } else {
                fm.applyPlayerBorder(player);
                fm.pullBackInsideSpawnBorder(player, own);
            }
            return;
        }

        Faction enemyAtTo = fm.getCloserEnemyFaction(own, to);
        if (enemyAtTo == null) return;

        player.sendActionBar(Component.text("Cannot enter " + enemyAtTo.getDisplayName() + " territory while borders are ON!", NamedTextColor.RED));

        if (fm.getCloserEnemyFaction(own, from) == null) {
            event.setTo(from);
        } else {
            fm.pullBackToOwnTerritory(player, own);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTerritoryTeleport(PlayerTeleportEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause != PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                && cause != PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT
                && cause != PlayerTeleportEvent.TeleportCause.NETHER_PORTAL
                && cause != PlayerTeleportEvent.TeleportCause.END_PORTAL
                && cause != PlayerTeleportEvent.TeleportCause.DISMOUNT) {
            return;
        }
        FactionManager fm = plugin.getFactionManager();
        if (!fm.areBordersEnabled()) return;

        Player player = event.getPlayer();
        Faction own = fm.getPlayerFaction(player.getUniqueId());
        if (own == null) return;

        if (fm.isSpawnBorderEnforced(own)) {
            if (fm.isOutsideBorder(own, event.getTo())) {
                event.setCancelled(true);
                player.sendActionBar(Component.text("Cannot teleport outside your spawn border!", NamedTextColor.RED));
            }
            return;
        }

        Faction enemyAtTo = fm.getCloserEnemyFaction(own, event.getTo());
        if (enemyAtTo != null) {
            event.setCancelled(true);
            player.sendActionBar(Component.text("Cannot enter " + enemyAtTo.getDisplayName() + " territory!", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onVehicleMove(VehicleMoveEvent event) {
        FactionManager fm = plugin.getFactionManager();
        if (!fm.areBordersEnabled()) return;
        if (Math.abs(event.getFrom().getX() - event.getTo().getX()) < 0.01
                && Math.abs(event.getFrom().getZ() - event.getTo().getZ()) < 0.01) {
            return;
        }
        for (org.bukkit.entity.Entity passenger : new java.util.ArrayList<>(event.getVehicle().getPassengers())) {
            if (!(passenger instanceof Player player)) continue;
            Faction own = fm.getPlayerFaction(player.getUniqueId());
            if (own == null) continue;

            if (fm.isSpawnBorderEnforced(own)) {
                if (fm.isOutsideBorder(own, event.getTo())) {
                    player.sendActionBar(Component.text("Cannot leave your spawn border!", NamedTextColor.RED));
                    event.getVehicle().setVelocity(new Vector(0, 0, 0));
                    fm.pullBackInsideSpawnBorder(player, own);
                }
                continue;
            }

            Faction enemyAtTo = fm.getCloserEnemyFaction(own, event.getTo());
            if (enemyAtTo != null) {
                event.getVehicle().setVelocity(new Vector(0, 0, 0));
                fm.pullBackToOwnTerritory(player, own);
                player.sendActionBar(Component.text("Cannot cross into " + enemyAtTo.getDisplayName() + " territory!", NamedTextColor.RED));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        FactionManager fm = plugin.getFactionManager();
        if (!fm.areBordersEnabled()) return;

        Faction own = fm.getPlayerFaction(player.getUniqueId());
        if (own == null) return;

        org.bukkit.Location mountLoc = event.getMount().getLocation();
        if (fm.isSpawnBorderEnforced(own)) {
            if (fm.isOutsideBorder(own, mountLoc)) {
                event.setCancelled(true);
                player.sendActionBar(Component.text("Cannot mount outside your spawn border!", NamedTextColor.RED));
            }
            return;
        }

        Faction enemy = fm.getCloserEnemyFaction(own, mountLoc);
        if (enemy != null) {
            event.setCancelled(true);
            player.sendActionBar(Component.text("Cannot mount inside " + enemy.getDisplayName() + " territory!", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        FactionManager fm = plugin.getFactionManager();
        fm.applyPlayerBorder(player);
        fm.enforcePlayerBounds(player);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            fm.applyPlayerBorder(player);
            fm.enforcePlayerBounds(player);
        }, 5L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        FactionManager fm = plugin.getFactionManager();
        RoleManager rm = plugin.getRoleManager();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (fm.isLeader(player.getUniqueId())) {
                fm.applyLeaderPerks(player);
            }
            fm.applyPlayerBorder(player);
            fm.enforcePlayerBounds(player);
            rm.applyRolePerks(player);
            rm.ensureBoundTool(player);
        });
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            fm.applyPlayerBorder(player);
            fm.enforcePlayerBounds(player);
        }, 10L);
    }

    @EventHandler
    public void onWandUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!player.hasPermission("larptube.admin")) return;

        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.WOODEN_AXE || !item.hasItemMeta()) return;

        NamespacedKey key = new NamespacedKey(plugin, "spawn_wand");
        if (!item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return;
        if (event.getClickedBlock() == null) return;

        event.setCancelled(true);
        FactionManager fm = plugin.getFactionManager();
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            fm.setWandPos1(player.getUniqueId(), event.getClickedBlock().getLocation());
            player.sendMessage(Component.text("Position 1 set! (" + event.getClickedBlock().getX() + ", " + event.getClickedBlock().getZ() + ")", net.kyori.adventure.text.format.NamedTextColor.AQUA));
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            fm.setWandPos2(player.getUniqueId(), event.getClickedBlock().getLocation());
            player.sendMessage(Component.text("Position 2 set! (" + event.getClickedBlock().getX() + ", " + event.getClickedBlock().getZ() + ")", net.kyori.adventure.text.format.NamedTextColor.AQUA));
        }
    }

    @EventHandler
    public void onIconGuiClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof IconPickerGUI gui)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int slot = event.getRawSlot();
        Faction faction = plugin.getFactionManager().getFaction(gui.getFactionId());
        if (faction == null) {
            player.closeInventory();
            return;
        }

        String iconTag = gui.getIconForSlot(slot);
        if (iconTag == null) return;

        plugin.getFactionManager().setFactionIcon(faction, iconTag);
        player.closeInventory();
        player.sendMessage(Component.text("Updated " + faction.getDisplayName() + " icon to ", net.kyori.adventure.text.format.NamedTextColor.GREEN)
                .append(MM.deserialize(iconTag)));
    }

    @EventHandler
    public void onRoleGuiClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RolePickerGUI gui)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        PlayerRole role = gui.getRoleForSlot(event.getRawSlot());
        if (role == null) return;

        RoleManager rm = plugin.getRoleManager();
        rm.setRole(player.getUniqueId(), role);
        rm.applyRolePerks(player);
        rm.giveStarterKit(player, role);
        player.closeInventory();
        player.sendMessage(Component.text("You chose the ", NamedTextColor.GREEN)
                .append(Component.text(role.getDisplayName(), role.getColor()))
                .append(Component.text(" role!", NamedTextColor.GREEN)));
    }

    @EventHandler
    public void onBoundItemClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getView().getTopInventory().getType() == InventoryType.CRAFTING) return;

        RoleManager rm = plugin.getRoleManager();
        boolean touchesBound = rm.isBoundItem(event.getCurrentItem())
                || rm.isBoundItem(event.getCursor())
                || (event.getHotbarButton() >= 0 && rm.isBoundItem(player.getInventory().getItem(event.getHotbarButton())));
        if (touchesBound) {
            event.setCancelled(true);
            player.sendActionBar(Component.text("You cannot move your role tool into another inventory!", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onRoleGuiDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof RolePickerGUI) {
            event.setCancelled(true);
            return;
        }
        if (event.getView().getTopInventory().getType() != InventoryType.CRAFTING
                && plugin.getRoleManager().isBoundItem(event.getOldCursor())) {
            int topSize = event.getView().getTopInventory().getSize();
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot < topSize) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler
    public void onDropItem(PlayerDropItemEvent event) {
        if (plugin.getRoleManager().isBoundItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("You cannot drop your role tool!", NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoundItemInteractEntity(PlayerInteractEntityEvent event) {
        org.bukkit.entity.Entity target = event.getRightClicked();
        if (!(target instanceof org.bukkit.entity.ItemFrame)
                && !(target instanceof org.bukkit.entity.ArmorStand)
                && !(target instanceof org.bukkit.entity.Allay)) {
            return;
        }
        ItemStack item = event.getPlayer().getInventory().getItem(event.getHand());
        if (plugin.getRoleManager().isBoundItem(item)) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("You cannot give away your role tool!", NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL || !event.isDropItems()) return;

        RoleManager rm = plugin.getRoleManager();
        if (rm.getRole(player.getUniqueId()) != PlayerRole.MINER) return;
        if (!rm.isOre(event.getBlock().getType())) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.containsEnchantment(Enchantment.SILK_TOUCH)) return;
        if (random.nextDouble() >= 0.30) return;

        Collection<ItemStack> drops = event.getBlock().getDrops(tool, player);
        if (!drops.isEmpty()) {
            ItemStack extra = new ItemStack(drops.iterator().next().getType(), 1);
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), extra);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMilkConsume(PlayerItemConsumeEvent event) {
        if (event.getItem().getType() != Material.MILK_BUCKET) return;
        Player player = event.getPlayer();
        RoleManager rm = plugin.getRoleManager();
        if (rm.getRole(player.getUniqueId()) == PlayerRole.MINER) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    rm.applyRolePerks(player);
                }
            });
        }
    }

    @EventHandler
    public void onRoleGuiClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof RolePickerGUI)) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!plugin.isEnabled()) return;

        if (plugin.getRoleManager().getRole(player.getUniqueId()) == null) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && plugin.getRoleManager().getRole(player.getUniqueId()) == null) {
                    new RolePickerGUI().open(player);
                }
            });
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFoodChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Phase current = plugin.getPhaseManager().getCurrentPhase();
        if (current == null || !plugin.getPhaseManager().isRunning()) return;

        double mult = current.hungerMultiplier();
        if (mult == 1.0) return;

        int oldLevel = player.getFoodLevel();
        int newLevel = event.getFoodLevel();
        if (newLevel >= oldLevel) return; // only scale hunger loss, not eating

        if (mult <= 0.0) {
            event.setCancelled(true);
            return;
        }

        int rawLoss = oldLevel - newLevel;
        double totalLoss = rawLoss * mult + hungerRemainder.getOrDefault(player.getUniqueId(), 0.0);
        int appliedLoss = (int) Math.floor(totalLoss);
        hungerRemainder.put(player.getUniqueId(), totalLoss - appliedLoss);
        event.setFoodLevel(Math.max(0, oldLevel - appliedLoss));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawnerSpawn(SpawnerSpawnEvent event) {
        if (plugin.isSpawnersDisabled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        event.getDrops().removeIf(plugin.getRoleManager()::isBoundItem);
        player.getWorld().strikeLightningEffect(player.getLocation());

        OneLifeManager oneLife = plugin.getOneLifeManager();
        if (oneLife.isEnabled()) {
            oneLife.eliminate(player);
        }
        event.deathMessage(oneLife.buildEliminationMessage(player));
        Bukkit.getScheduler().runTask(plugin, () -> plugin.getScoreboardManager().updateAll());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }

        if (attacker == null || attacker.equals(victim)) return;

        // Check phase PvP rule if an event is running
        if (plugin.getPhaseManager().isRunning() && !plugin.getPhaseManager().isPvpAllowed()) {
            event.setCancelled(true);
            return;
        }

        // Check friendly fire between same faction members
        FactionManager fm = plugin.getFactionManager();
        if (!fm.isFriendlyFire()) {
            Faction fVictim = fm.getPlayerFaction(victim.getUniqueId());
            Faction fAttacker = fm.getPlayerFaction(attacker.getUniqueId());
            if (fVictim != null && fVictim.equals(fAttacker)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        FactionManager fm = plugin.getFactionManager();
        Player sender = event.getPlayer();
        Faction faction = fm.getPlayerFaction(sender.getUniqueId());

        if (faction != null && fm.isFactionChatEnabled(sender.getUniqueId())) {
            event.viewers().removeIf(audience -> {
                if (audience instanceof Player viewer) {
                    Faction viewerFaction = fm.getPlayerFaction(viewer.getUniqueId());
                    return !faction.equals(viewerFaction);
                }
                return false;
            });

            Component prefix = Component.text("[Faction] ", net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY)
                    .append(MM.deserialize(faction.getIconMiniMessage()))
                    .append(Component.space());
            event.renderer((source, sourceDisplayName, message, viewer) ->
                    prefix.append(sourceDisplayName.color(faction.getColor()))
                            .append(Component.text(": ", net.kyori.adventure.text.format.NamedTextColor.GRAY))
                            .append(message));
            return;
        }

        if (!fm.isChatPrefix() || faction == null) return;

        Component prefix = MM.deserialize(faction.getIconMiniMessage()).append(Component.space());
        if (fm.isLeader(event.getPlayer().getUniqueId())) {
            prefix = prefix.append(Component.text("★ ", net.kyori.adventure.text.format.NamedTextColor.GOLD));
        }
        final Component finalPrefix = prefix;
        event.renderer((source, sourceDisplayName, message, viewer) ->
                finalPrefix.append(sourceDisplayName.color(faction.getColor()))
                        .append(Component.text(": "))
                        .append(message));
    }
}
