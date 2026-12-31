package com.larptube.civilization.command;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.gui.IconPickerGUI;
import com.larptube.civilization.manager.FactionManager;
import com.larptube.civilization.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FactionCommand implements CommandExecutor, TabCompleter {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final LarpTubeCivilization plugin;

    public FactionCommand(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("larptube.admin")) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        FactionManager fm = plugin.getFactionManager();
        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "list" -> {
                sender.sendMessage(Component.text("=== Factions ===", NamedTextColor.YELLOW));
                for (Faction f : fm.getFactions()) {
                    int remaining = fm.getRemainingPlayerCount(f.getId());
                    int total = fm.getTotalMemberCount(f.getId());
                    String spawnStatus = f.hasArea() ? "Area" : (f.getSpawnLocation() != null ? "Set" : "Not Set");
                    String borderStatus = f.hasBorder() ? ((int) f.getBorderSize() + "x" + (int) f.getBorderSize()) : "None";
                    sender.sendMessage(MM.deserialize(f.getIconMiniMessage())
                            .append(Component.text(" " + f.getDisplayName() + " (id: " + f.getId() + ") - Online: " + remaining + " | Total: " + total + " | Spawn: " + spawnStatus + " | Border: " + borderStatus, NamedTextColor.WHITE)));
                }
            }
            case "assign" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /faction assign <player> <faction|none>", NamedTextColor.RED));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player not found or offline: " + args[1], NamedTextColor.RED));
                    return true;
                }
                if (args[2].equalsIgnoreCase("none")) {
                    fm.assignPlayer(target.getUniqueId(), null);
                    plugin.getScoreboardManager().updateAll();
                    sender.sendMessage(Component.text("Removed " + target.getName() + " from their faction.", NamedTextColor.GREEN));
                    return true;
                }
                Faction faction = fm.getFaction(args[2]);
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction: " + args[2], NamedTextColor.RED));
                    return true;
                }
                fm.assignPlayer(target.getUniqueId(), faction);
                plugin.getScoreboardManager().updateAll();
                sender.sendMessage(Component.text("Assigned " + target.getName() + " to " + faction.getDisplayName() + ".", NamedTextColor.GREEN));
            }
            case "balance" -> {
                int count = fm.balanceOnlineUnassigned();
                plugin.getScoreboardManager().updateAll();
                sender.sendMessage(Component.text("Assigned " + count + " unassigned online players evenly across factions.", NamedTextColor.GREEN));
            }
            case "wand" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can get the spawn wand.", NamedTextColor.RED));
                    return true;
                }
                ItemStack axe = new ItemStack(Material.WOODEN_AXE);
                ItemMeta meta = axe.getItemMeta();
                meta.displayName(Component.text("Spawn Area Wand", NamedTextColor.GOLD));
                meta.lore(List.of(
                        Component.text("Left-click block: Set Pos 1", NamedTextColor.GRAY),
                        Component.text("Right-click block: Set Pos 2", NamedTextColor.GRAY),
                        Component.text("Then run /faction setspawn <faction>", NamedTextColor.AQUA)
                ));
                meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "spawn_wand"), PersistentDataType.BYTE, (byte) 1);
                axe.setItemMeta(meta);
                player.getInventory().addItem(axe);
                sender.sendMessage(Component.text("Given Spawn Area Wand! Left-click Pos 1, Right-click Pos 2, then run /faction setspawn <faction>.", NamedTextColor.GREEN));
            }
            case "setspawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can set a faction spawn.", NamedTextColor.RED));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction setspawn <faction> [pos1|pos2|radius]", NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getFaction(args[1]);
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction: " + args[1], NamedTextColor.RED));
                    return true;
                }
                if (args.length >= 3) {
                    String opt = args[2].toLowerCase(Locale.ROOT);
                    if (opt.equals("pos1")) {
                        faction.setPos1(player.getLocation());
                        plugin.saveData();
                        sender.sendMessage(Component.text("Set Position 1 for " + faction.getDisplayName() + ".", NamedTextColor.GREEN));
                        return true;
                    }
                    if (opt.equals("pos2")) {
                        faction.setPos2(player.getLocation());
                        plugin.saveData();
                        sender.sendMessage(Component.text("Set Position 2 for " + faction.getDisplayName() + ".", NamedTextColor.GREEN));
                        return true;
                    }
                    try {
                        int radius = Math.max(0, Integer.parseInt(opt));
                        faction.setPos1(null);
                        faction.setPos2(null);
                        faction.setSpawnRadius(radius);
                        faction.setSpawnLocation(player.getLocation());
                        plugin.saveData();
                        sender.sendMessage(Component.text("Set spawn for " + faction.getDisplayName() + " (radius: " + radius + " blocks).", NamedTextColor.GREEN));
                    } catch (NumberFormatException e) {
                        sender.sendMessage(Component.text("Use a radius number (e.g. 25), pos1, or pos2.", NamedTextColor.RED));
                    }
                    return true;
                }

                Location w1 = fm.getWandPos1(player.getUniqueId());
                Location w2 = fm.getWandPos2(player.getUniqueId());
                if (w1 != null && w2 != null) {
                    faction.setPos1(w1);
                    faction.setPos2(w2);
                    faction.setSpawnLocation(w1);
                    fm.clearWand(player.getUniqueId());
                    plugin.saveData();
                    sender.sendMessage(Component.text("Saved wand area (Pos 1 -> Pos 2) for " + faction.getDisplayName() + "!", NamedTextColor.GREEN));
                } else {
                    faction.setPos1(null);
                    faction.setPos2(null);
                    faction.setSpawnLocation(player.getLocation());
                    plugin.saveData();
                    int effRadius = fm.getEffectiveSpawnRadius(faction);
                    sender.sendMessage(Component.text("Set spawn for " + faction.getDisplayName() + " (radius: " + effRadius + " blocks).", NamedTextColor.GREEN));
                }
            }
            case "tp" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction tp <faction>", NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getFaction(args[1]);
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction: " + args[1], NamedTextColor.RED));
                    return true;
                }
                if (!faction.hasArea() && faction.getSpawnLocation() == null) {
                    sender.sendMessage(Component.text("No spawn set for " + faction.getDisplayName() + ". Use /faction setspawn " + faction.getId() + " first.", NamedTextColor.RED));
                    return true;
                }
                int count = fm.teleportToSpawn(faction);
                sender.sendMessage(Component.text("Teleported " + count + " players from " + faction.getDisplayName() + " to their civilization.", NamedTextColor.GREEN));
            }
            case "tphere" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can use /faction tphere.", NamedTextColor.RED));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction tphere <faction>", NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getFaction(args[1]);
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction: " + args[1], NamedTextColor.RED));
                    return true;
                }
                int count = fm.teleportFaction(faction, player.getLocation());
                sender.sendMessage(Component.text("Teleported " + count + " players from " + faction.getDisplayName() + " to your location.", NamedTextColor.GREEN));
            }
            case "tpall" -> {
                int totalTeleported = 0;
                for (Faction faction : fm.getFactions()) {
                    if (faction.hasArea() || faction.getSpawnLocation() != null) {
                        totalTeleported += fm.teleportToSpawn(faction);
                    } else {
                        sender.sendMessage(Component.text("Skipped " + faction.getDisplayName() + " (no spawn set).", NamedTextColor.YELLOW));
                    }
                }
                sender.sendMessage(Component.text("Teleported " + totalTeleported + " players to their respective civilization spawns.", NamedTextColor.GREEN));
            }
            case "friendlyfire", "ff" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Faction Friendly Fire is currently: " + (fm.isFriendlyFire() ? "ON" : "OFF"), NamedTextColor.AQUA));
                    return true;
                }
                String mode = args[1].toLowerCase(Locale.ROOT);
                if (mode.equals("on") || mode.equals("true")) {
                    fm.setFriendlyFire(true);
                    Bukkit.broadcast(Component.text("Faction Friendly Fire is now ON! Teammates can damage each other.", NamedTextColor.RED));
                } else if (mode.equals("off") || mode.equals("false")) {
                    fm.setFriendlyFire(false);
                    Bukkit.broadcast(Component.text("Faction Friendly Fire is now OFF! Teammates cannot damage each other.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Usage: /faction friendlyfire <on|off>", NamedTextColor.RED));
                }
            }
            case "setleader", "leader" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction setleader <player>", NamedTextColor.RED));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player not found or offline: " + args[1], NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getPlayerFaction(target.getUniqueId());
                if (faction == null) {
                    sender.sendMessage(Component.text(target.getName() + " is not in a faction yet! Assign them first.", NamedTextColor.RED));
                    return true;
                }
                fm.setLeader(target);
                Bukkit.broadcast(MM.deserialize(faction.getIconMiniMessage())
                        .append(Component.text(" " + target.getName() + " is now the Leader of " + faction.getDisplayName() + "! (+10 Hearts & Gold Crown)", NamedTextColor.GOLD)));
            }
            case "removeleader", "unleader" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction removeleader <faction|player>", NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getFaction(args[1]);
                if (faction == null) {
                    Player target = Bukkit.getPlayerExact(args[1]);
                    if (target != null) {
                        faction = fm.getPlayerFaction(target.getUniqueId());
                    }
                }
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction or offline player: " + args[1], NamedTextColor.RED));
                    return true;
                }
                if (fm.removeLeader(faction.getId())) {
                    sender.sendMessage(Component.text("Removed Leader role from " + faction.getDisplayName() + ".", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text(faction.getDisplayName() + " does not have a leader.", NamedTextColor.GRAY));
                }
            }
            case "seticon", "icon" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can open the icon GUI.", NamedTextColor.RED));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction seticon <faction>", NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getFaction(args[1]);
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction: " + args[1], NamedTextColor.RED));
                    return true;
                }
                new IconPickerGUI(plugin, faction, 0).open(player);
            }
            case "setborder", "border" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can set a faction border.", NamedTextColor.RED));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /faction setborder <faction> [radius|clear]", NamedTextColor.RED));
                    return true;
                }
                Faction faction = fm.getFaction(args[1]);
                if (faction == null) {
                    sender.sendMessage(Component.text("Unknown faction: " + args[1], NamedTextColor.RED));
                    return true;
                }
                if (args.length >= 3) {
                    String opt = args[2].toLowerCase(Locale.ROOT);
                    if (opt.equals("clear") || opt.equals("off") || opt.equals("remove")) {
                        fm.clearFactionBorder(faction);
                        sender.sendMessage(Component.text("Cleared territory border for " + faction.getDisplayName() + ".", NamedTextColor.YELLOW));
                        return true;
                    }
                    try {
                        int radius = Math.max(5, Integer.parseInt(opt));
                        double size = radius * 2.0;
                        fm.setFactionBorder(faction, player.getLocation(), size);
                        sender.sendMessage(Component.text("Set " + faction.getDisplayName() + " border to " + (int) size + "x" + (int) size + " around you!", NamedTextColor.GREEN));
                    } catch (NumberFormatException e) {
                        sender.sendMessage(Component.text("Use a radius number (e.g. 250) or 'clear'.", NamedTextColor.RED));
                    }
                    return true;
                }
                Location w1 = fm.getWandPos1(player.getUniqueId());
                Location w2 = fm.getWandPos2(player.getUniqueId());
                if (w1 != null && w2 != null && w1.getWorld() != null && w1.getWorld().equals(w2.getWorld())) {
                    double centerX = (w1.getBlockX() + w2.getBlockX()) / 2.0 + 0.5;
                    double centerZ = (w1.getBlockZ() + w2.getBlockZ()) / 2.0 + 0.5;
                    double size = Math.max(Math.abs(w1.getBlockX() - w2.getBlockX()), Math.abs(w1.getBlockZ() - w2.getBlockZ())) + 1.0;
                    Location center = new Location(w1.getWorld(), centerX, w1.getY(), centerZ);
                    fm.setFactionBorder(faction, center, size);
                    fm.clearWand(player.getUniqueId());
                    sender.sendMessage(Component.text("Set " + faction.getDisplayName() + " border from wand (" + (int) size + "x" + (int) size + ")!", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Either select 2 corners with /faction wand, or run /faction setborder " + faction.getId() + " <radius>", NamedTextColor.YELLOW));
                }
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("=== LarpTubeCivilization: Factions ===", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("Teams & Leaders:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /faction list", NamedTextColor.WHITE).append(Component.text(" - See all factions and alive counts", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction assign <player> <faction|none>", NamedTextColor.WHITE).append(Component.text(" - Put a player on a team", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction balance", NamedTextColor.WHITE).append(Component.text(" - Sort unassigned players evenly", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction friendlyfire on | off", NamedTextColor.WHITE).append(Component.text(" - Let teammates hurt each other", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction setleader <player>", NamedTextColor.WHITE).append(Component.text(" - Give Leader (+10 hearts & crown)", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction removeleader <faction|player>", NamedTextColor.WHITE).append(Component.text(" - Remove Leader role", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction seticon <faction>", NamedTextColor.WHITE).append(Component.text(" - Pick faction sprite icon in GUI", NamedTextColor.GRAY)));

        sender.sendMessage(Component.text("Civilization Spawns:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /faction wand", NamedTextColor.WHITE).append(Component.text(" - Get axe wand to select Pos 1 & 2", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction setspawn <faction> [pos1|pos2|radius]", NamedTextColor.WHITE).append(Component.text(" - Save spawn area", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction setborder <faction> [radius|clear]", NamedTextColor.WHITE).append(Component.text(" - Set island border", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction tp <faction>", NamedTextColor.WHITE).append(Component.text(" - Send a faction to its spawn", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction tphere <faction>", NamedTextColor.WHITE).append(Component.text(" - Pull a faction to your spot", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /faction tpall", NamedTextColor.WHITE).append(Component.text(" - Send all factions to their spawns", NamedTextColor.GRAY)));

        sender.sendMessage(Component.text("Player Chat (Everyone):", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /fchat", NamedTextColor.WHITE).append(Component.text(" - Talk only to your faction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /global", NamedTextColor.WHITE).append(Component.text(" - Go back to normal chat", NamedTextColor.GRAY)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("larptube.admin")) return List.of();
        if (args.length == 1) {
            return filter(List.of("list", "assign", "balance", "wand", "setspawn", "setborder", "tp", "tphere", "tpall", "friendlyfire", "ff", "setleader", "removeleader", "seticon"), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (sub.equals("assign") || sub.equals("setleader") || sub.equals("leader")) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return filter(names, args[1]);
            }
            if (sub.equals("removeleader") || sub.equals("unleader")) {
                List<String> opts = new ArrayList<>(getFactionIds());
                for (Player p : Bukkit.getOnlinePlayers()) opts.add(p.getName());
                return filter(opts, args[1]);
            }
            if (List.of("setspawn", "setborder", "border", "tp", "tphere", "seticon", "icon").contains(sub)) {
                return filter(getFactionIds(), args[1]);
            }
            if (sub.equals("friendlyfire") || sub.equals("ff")) {
                return filter(List.of("on", "off"), args[1]);
            }
        }
        if (args.length == 3 && (sub.equals("setborder") || sub.equals("border"))) {
            return filter(List.of("100", "250", "500", "clear"), args[2]);
        }
        if (args.length == 3 && sub.equals("setspawn")) {
            return filter(List.of("pos1", "pos2", "10", "15", "25", "50", "0"), args[2]);
        }
        if (args.length == 3 && sub.equals("assign")) {
            List<String> ids = new ArrayList<>(getFactionIds());
            ids.add("none");
            return filter(ids, args[2]);
        }
        return List.of();
    }

    private List<String> getFactionIds() {
        List<String> ids = new ArrayList<>();
        for (Faction f : plugin.getFactionManager().getFactions()) {
            ids.add(f.getId());
        }
        return ids;
    }

    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(opt);
            }
        }
        return out;
    }
}
