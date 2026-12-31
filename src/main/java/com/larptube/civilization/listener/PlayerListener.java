package com.larptube.civilization.listener;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.gui.IconPickerGUI;
import com.larptube.civilization.manager.FactionManager;
import com.larptube.civilization.manager.OneLifeManager;
import com.larptube.civilization.model.Faction;
import com.larptube.civilization.model.Phase;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerListener implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final LarpTubeCivilization plugin;
    private final Map<UUID, Double> hungerRemainder = new HashMap<>();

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
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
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
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) return;

        Player player = event.getPlayer();
        Faction own = fm.getPlayerFaction(player.getUniqueId());
        if (own == null || own.hasBorder()) return; // manual WorldBorder handles itself

        Faction enemyAtTo = fm.getCloserEnemyFaction(own, to);
        if (enemyAtTo == null) return;

        // Only block crossing the line so players already inside enemy land aren't trapped
        if (fm.getCloserEnemyFaction(own, from) == null) {
            event.setTo(from);
            player.sendActionBar(Component.text("Cannot enter " + enemyAtTo.getDisplayName() + " territory while borders are ON!", net.kyori.adventure.text.format.NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        plugin.getFactionManager().applyPlayerBorder(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        FactionManager fm = plugin.getFactionManager();
        if (fm.isLeader(player.getUniqueId())) {
            Bukkit.getScheduler().runTask(plugin, () -> fm.applyLeaderPerks(player));
        }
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
        OneLifeManager oneLife = plugin.getOneLifeManager();
        if (oneLife.isEnabled()) {
            oneLife.eliminate(player);
        }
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
