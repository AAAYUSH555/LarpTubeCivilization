package com.larptube.civilization.command;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.manager.AirdropManager;
import com.larptube.civilization.manager.BossBarManager;
import com.larptube.civilization.manager.OneLifeManager;
import com.larptube.civilization.manager.PhaseManager;
import com.larptube.civilization.model.Faction;
import com.larptube.civilization.model.Phase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EventCommand implements CommandExecutor, TabCompleter {
    private final LarpTubeCivilization plugin;

    public EventCommand(LarpTubeCivilization plugin) {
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

        PhaseManager pm = plugin.getPhaseManager();
        OneLifeManager olm = plugin.getOneLifeManager();
        BossBarManager bbm = plugin.getBossBarManager();
        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "start" -> {
                if (pm.start()) {
                    bbm.update();
                    sender.sendMessage(Component.text("Event and Grace Period started!", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("No phases configured in config.yml!", NamedTextColor.RED));
                }
            }
            case "pause" -> {
                if (pm.pause()) {
                    bbm.update();
                    sender.sendMessage(Component.text("Event and Grace timers paused.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("Event is not running or is already paused.", NamedTextColor.RED));
                }
            }
            case "resume" -> {
                if (pm.resume()) {
                    bbm.update();
                    sender.sendMessage(Component.text("Event and Grace timers resumed.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Event is not paused.", NamedTextColor.RED));
                }
            }
            case "next" -> {
                pm.nextPhase();
                bbm.update();
                sender.sendMessage(Component.text("Moved to the next phase.", NamedTextColor.GREEN));
            }
            case "stop" -> {
                pm.stop();
                bbm.update();
                sender.sendMessage(Component.text("Event stopped and timers reset.", NamedTextColor.YELLOW));
            }
            case "grace" -> handleGraceCommand(sender, args);
            case "phase" -> handlePhaseCommand(sender, args);
            case "queue" -> handleQueueCommand(sender, args);
            case "lock" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Auto-join lock is currently: " + (pm.isEntryLocked() ? "ON (no auto-assign)" : "OFF (open)"), NamedTextColor.AQUA));
                    return true;
                }
                String mode = args[1].toLowerCase(Locale.ROOT);
                if (mode.equals("on") || mode.equals("true")) {
                    pm.setEntryLocked(true);
                    sender.sendMessage(Component.text("Event auto-join is now LOCKED. New players must be assigned & teleported by staff.", NamedTextColor.YELLOW));
                } else if (mode.equals("off") || mode.equals("false")) {
                    pm.setEntryLocked(false);
                    sender.sendMessage(Component.text("Event auto-join is now UNLOCKED.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Usage: /event lock <on|off>", NamedTextColor.RED));
                }
            }
            case "bossbar" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("BossBar is currently: " + (bbm.isEnabled() ? "ON" : "OFF"), NamedTextColor.AQUA));
                    return true;
                }
                String mode = args[1].toLowerCase(Locale.ROOT);
                if (mode.equals("on") || mode.equals("true")) {
                    bbm.setEnabled(true);
                    sender.sendMessage(Component.text("BossBar enabled.", NamedTextColor.GREEN));
                } else if (mode.equals("off") || mode.equals("false")) {
                    bbm.setEnabled(false);
                    sender.sendMessage(Component.text("BossBar disabled.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("Usage: /event bossbar <on|off>", NamedTextColor.RED));
                }
            }
            case "borders", "border" -> {
                if (args.length < 2) {
                    boolean active = plugin.getFactionManager().areBordersEnabled();
                    sender.sendMessage(Component.text("Territory Borders are currently: " + (active ? "ON" : "OFF"), NamedTextColor.AQUA));
                    return true;
                }
                String mode = args[1].toLowerCase(Locale.ROOT);
                if (mode.equals("on") || mode.equals("true")) {
                    plugin.getFactionManager().setBordersEnabled(true);
                    Bukkit.broadcast(Component.text("Territory borders are now UP! Stay inside your civilization.", NamedTextColor.GREEN));
                } else if (mode.equals("off") || mode.equals("false")) {
                    plugin.getFactionManager().setBordersEnabled(false);
                    Bukkit.broadcast(Component.text("Territory borders are now DOWN! Civilizations can cross.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("Usage: /event borders <on|off>", NamedTextColor.RED));
                }
            }
            case "onelife" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("One Life Mode is currently: " + (olm.isEnabled() ? "ON" : "OFF"), NamedTextColor.AQUA));
                    return true;
                }
                String mode = args[1].toLowerCase(Locale.ROOT);
                if (mode.equals("on") || mode.equals("true")) {
                    olm.setEnabled(true);
                    Bukkit.broadcast(Component.text("One Life Mode is now ENABLED! If you die, you are eliminated.", NamedTextColor.RED));
                } else if (mode.equals("off") || mode.equals("false")) {
                    olm.setEnabled(false);
                    Bukkit.broadcast(Component.text("One Life Mode is now DISABLED! Eliminated players may rejoin.", NamedTextColor.GREEN));
                } else if (mode.equals("reset")) {
                    olm.clearAllEliminations();
                    sender.sendMessage(Component.text("Cleared all eliminated players.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Usage: /event onelife <on|off|reset>", NamedTextColor.RED));
                }
                plugin.getScoreboardManager().updateAll();
            }
            case "revive" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /event revive <player>", NamedTextColor.RED));
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                if (olm.revive(target.getUniqueId())) {
                    plugin.getScoreboardManager().updateAll();
                    sender.sendMessage(Component.text("Revived " + args[1] + ". They can now rejoin.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text(args[1] + " was not marked as eliminated.", NamedTextColor.YELLOW));
                }
            }
            case "airdrop", "drop" -> handleAirdropCommand(sender, args);
            case "spawners", "spawner" -> {
                if (args.length < 2) {
                    boolean disabled = plugin.isSpawnersDisabled();
                    sender.sendMessage(Component.text("Mob Spawners are currently: " + (disabled ? "DISABLED" : "ENABLED"), NamedTextColor.AQUA));
                    return true;
                }
                String mode = args[1].toLowerCase(Locale.ROOT);
                if (mode.equals("off") || mode.equals("disable") || mode.equals("false")) {
                    plugin.setSpawnersDisabled(true);
                    sender.sendMessage(Component.text("Mob Spawners are now DISABLED.", NamedTextColor.YELLOW));
                } else if (mode.equals("on") || mode.equals("enable") || mode.equals("true")) {
                    plugin.setSpawnersDisabled(false);
                    sender.sendMessage(Component.text("Mob Spawners are now ENABLED.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Usage: /event spawners <on|off>", NamedTextColor.RED));
                }
            }
            case "reload" -> {
                plugin.reloadAll();
                sender.sendMessage(Component.text("Reloaded LarpTubeCivilization config, scoreboard, and bossbar.", NamedTextColor.GREEN));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleAirdropCommand(CommandSender sender, String[] args) {
        AirdropManager am = plugin.getAirdropManager();
        if (args.length < 2 || args[1].equalsIgnoreCase("status")) {
            sender.sendMessage(Component.text("=== Airdrops (Max " + am.getMaxPerFaction() + " per faction) ===", NamedTextColor.YELLOW));
            for (Faction f : plugin.getFactionManager().getFactions()) {
                int count = am.getDroppedCount(f.getId());
                sender.sendMessage(Component.text(" " + f.getDisplayName() + ": ", NamedTextColor.WHITE)
                        .append(Component.text(count + " / " + am.getMaxPerFaction(), NamedTextColor.GREEN)));
            }
            sender.sendMessage(Component.text("Usage: /event airdrop <faction|all|status|reset>", NamedTextColor.GRAY));
            return;
        }
        String target = args[1].toLowerCase(Locale.ROOT);
        if (target.equals("reset")) {
            am.resetCounts();
            sender.sendMessage(Component.text("Reset all faction airdrop counts to 0.", NamedTextColor.GREEN));
            return;
        }
        if (target.equals("all")) {
            int dropped = 0;
            for (Faction f : plugin.getFactionManager().getFactions()) {
                if (am.dropNearFactionPlayer(f) != null) {
                    dropped++;
                }
            }
            sender.sendMessage(Component.text("Dropped " + dropped + " airdrop(s) near faction players.", NamedTextColor.GREEN));
            return;
        }
        Faction faction = plugin.getFactionManager().getFaction(target);
        if (faction == null) {
            sender.sendMessage(Component.text("Unknown faction: " + args[1] + " (use faction id, 'all', 'status', or 'reset').", NamedTextColor.RED));
            return;
        }
        if (am.getDroppedCount(faction.getId()) >= am.getMaxPerFaction()) {
            sender.sendMessage(Component.text(faction.getDisplayName() + " has reached the max airdrop limit (" + am.getMaxPerFaction() + ").", NamedTextColor.YELLOW));
            return;
        }
        if (am.dropNearFactionPlayer(faction) != null) {
            sender.sendMessage(Component.text("Dropped an airdrop for " + faction.getDisplayName() + "!", NamedTextColor.GREEN));
        } else {
            sender.sendMessage(Component.text("No online alive players in " + faction.getDisplayName() + " to drop near.", NamedTextColor.RED));
        }
    }

    private void handleGraceCommand(CommandSender sender, String[] args) {
        PhaseManager pm = plugin.getPhaseManager();
        if (args.length < 2) {
            sender.sendMessage(Component.text("Grace Period is currently: " + (pm.isGraceActive() ? pm.getFormattedGraceTime() : "OFF"), NamedTextColor.AQUA));
            sender.sendMessage(Component.text("Usage: /event grace <minutes|set|add|remove|start|end>", NamedTextColor.GRAY));
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "start" -> {
                pm.startGrace();
                plugin.getBossBarManager().update();
                sender.sendMessage(Component.text("Started Grace Period timer.", NamedTextColor.GREEN));
            }
            case "end", "stop", "off" -> {
                if (pm.isGraceActive()) {
                    pm.stopGrace(true);
                    plugin.getBossBarManager().update();
                    sender.sendMessage(Component.text("Ended Grace Period.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("Grace Period is not active.", NamedTextColor.RED));
                }
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event grace set <minutes>", NamedTextColor.RED));
                    return;
                }
                int mins = parseMinutes(args[2]);
                if (mins <= 0) {
                    sender.sendMessage(Component.text("Invalid minutes. Example: /event grace set 30", NamedTextColor.RED));
                    return;
                }
                pm.setDefaultGraceMinutes(mins);
                if (pm.isGraceActive()) {
                    pm.setGraceTime(mins * 60);
                }
                plugin.getBossBarManager().update();
                sender.sendMessage(Component.text("Set Grace Period to " + mins + " minutes.", NamedTextColor.GREEN));
            }
            case "add" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event grace add <minutes|10m|30s>", NamedTextColor.RED));
                    return;
                }
                int secs = parseDurationSeconds(args[2]);
                if (secs <= 0) {
                    sender.sendMessage(Component.text("Invalid time. Example: 10, 10m, or 30s.", NamedTextColor.RED));
                    return;
                }
                pm.addGraceTime(secs);
                plugin.getBossBarManager().update();
                sender.sendMessage(Component.text("Added " + formatShort(secs) + " to Grace Period.", NamedTextColor.GREEN));
            }
            case "remove", "sub" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event grace remove <minutes|15m|30s>", NamedTextColor.RED));
                    return;
                }
                int secs = parseDurationSeconds(args[2]);
                if (secs <= 0) {
                    sender.sendMessage(Component.text("Invalid time. Example: 15, 15m, or 30s.", NamedTextColor.RED));
                    return;
                }
                if (pm.isGraceActive()) {
                    pm.removeGraceTime(secs);
                    plugin.getBossBarManager().update();
                    sender.sendMessage(Component.text("Removed " + formatShort(secs) + " from Grace Period.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("Grace Period is not active.", NamedTextColor.RED));
                }
            }
            default -> {
                int mins = parseMinutes(action);
                if (mins > 0) {
                    pm.setDefaultGraceMinutes(mins);
                    if (pm.isGraceActive()) {
                        pm.setGraceTime(mins * 60);
                    }
                    plugin.getBossBarManager().update();
                    sender.sendMessage(Component.text("Set Grace Period to " + mins + " minutes.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Usage: /event grace <minutes|set|add|remove|start|end>", NamedTextColor.RED));
                }
            }
        }
    }

    private void handleQueueCommand(CommandSender sender, String[] args) {
        PhaseManager pm = plugin.getPhaseManager();
        if (args.length < 2 || args[1].equalsIgnoreCase("list") || args[1].equalsIgnoreCase("check")) {
            List<Phase> queued = pm.getQueuedPhases();
            if (queued.isEmpty()) {
                sender.sendMessage(Component.text("The phase queue is empty.", NamedTextColor.GRAY));
            } else {
                sender.sendMessage(Component.text("=== Queued Next ===", NamedTextColor.AQUA));
                for (int i = 0; i < queued.size(); i++) {
                    Phase q = queued.get(i);
                    int mins = Math.max(1, q.durationSeconds() / 60);
                    sender.sendMessage(Component.text((i + 1) + ". " + q.display() + " (" + mins + "m)", NamedTextColor.WHITE));
                }
            }
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event queue add <phaseId>", NamedTextColor.RED));
                    return;
                }
                if (pm.queuePhase(args[2])) {
                    sender.sendMessage(Component.text("Added '" + args[2] + "' to the queue.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Unknown phase ID: " + args[2], NamedTextColor.RED));
                }
            }
            case "make", "create" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Usage: /event queue make <minutes> <name...>", NamedTextColor.RED));
                    return;
                }
                int mins = parseMinutes(args[2]);
                if (mins <= 0) {
                    sender.sendMessage(Component.text("Invalid minutes. Example: /event queue make 10 Supply Drop", NamedTextColor.RED));
                    return;
                }
                StringBuilder name = new StringBuilder();
                for (int i = 3; i < args.length; i++) {
                    if (i > 3) name.append(" ");
                    name.append(args[i]);
                }
                Phase created = pm.queueCustomPhase(name.toString(), mins);
                sender.sendMessage(Component.text("Created & queued '" + created.display() + "' (id: " + created.id() + ", " + mins + "m)!", NamedTextColor.GREEN));
            }
            case "remove" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event queue remove <number|all>", NamedTextColor.RED));
                    return;
                }
                if (args[2].equalsIgnoreCase("all") || args[2].equalsIgnoreCase("clear")) {
                    int cleared = pm.clearQueue();
                    sender.sendMessage(Component.text("Removed all " + cleared + " queued phase(s).", NamedTextColor.YELLOW));
                    return;
                }
                try {
                    int idx = Integer.parseInt(args[2]);
                    Phase removed = pm.removeQueuedPhase(idx);
                    if (removed != null) {
                        sender.sendMessage(Component.text("Removed #" + idx + " (" + removed.display() + ") from queue.", NamedTextColor.YELLOW));
                    } else {
                        sender.sendMessage(Component.text("No queued phase at position #" + idx + ".", NamedTextColor.RED));
                    }
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("Enter a number or 'all'. Example: /event queue remove 1", NamedTextColor.RED));
                }
            }
            case "clear" -> {
                int cleared = pm.clearQueue();
                sender.sendMessage(Component.text("Cleared " + cleared + " queued phase(s).", NamedTextColor.YELLOW));
            }
            default -> sender.sendMessage(Component.text("Usage: /event queue <list|add|make|remove|clear>", NamedTextColor.RED));
        }
    }

    private void handlePhaseCommand(CommandSender sender, String[] args) {
        PhaseManager pm = plugin.getPhaseManager();
        if (args.length < 2) {
            Phase current = pm.getCurrentPhase();
            sender.sendMessage(Component.text("Current Phase: " + (current != null ? current.display() + " (" + pm.getFormattedTime() + ")" : "None"), NamedTextColor.AQUA));
            sender.sendMessage(Component.text("Usage: /event phase <list|create|delete|set|add|remove|duration>", NamedTextColor.GRAY));
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "list" -> {
                sender.sendMessage(Component.text("=== Phase Order (Top to Bottom) ===", NamedTextColor.GOLD));
                List<Phase> list = pm.getPhases();
                for (int i = 0; i < list.size(); i++) {
                    Phase p = list.get(i);
                    String minsText = (p.durationSeconds() % 60 == 0)
                            ? (p.durationSeconds() / 60) + "m"
                            : p.durationSeconds() + "s";
                    boolean isCurrent = pm.isRunning() && pm.getCurrentPhase() != null && pm.getCurrentPhase().id().equals(p.id());
                    String marker = isCurrent ? " <-- NOW" : "";
                    sender.sendMessage(Component.text((i + 1) + ". " + p.display() + " ", NamedTextColor.YELLOW)
                            .append(Component.text("(id: " + p.id() + ", " + minsText + ")" + marker, isCurrent ? NamedTextColor.GREEN : NamedTextColor.GRAY)));
                }
                List<Phase> queued = pm.getQueuedPhases();
                if (!queued.isEmpty()) {
                    sender.sendMessage(Component.text("Queued Next:", NamedTextColor.AQUA));
                    for (int i = 0; i < queued.size(); i++) {
                        Phase q = queued.get(i);
                        int mins = Math.max(1, q.durationSeconds() / 60);
                        sender.sendMessage(Component.text("  " + (i + 1) + ". " + q.display() + " (" + mins + "m)", NamedTextColor.WHITE));
                    }
                }
            }
            case "create", "make" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Usage: /event phase create <minutes> <name...>", NamedTextColor.RED));
                    return;
                }
                int mins = parseMinutes(args[2]);
                if (mins <= 0) {
                    sender.sendMessage(Component.text("Invalid minutes. Example: /event phase create 10 Supply Drop", NamedTextColor.RED));
                    return;
                }
                StringBuilder name = new StringBuilder();
                for (int i = 3; i < args.length; i++) {
                    if (i > 3) name.append(" ");
                    name.append(args[i]);
                }
                Phase created = pm.createPhase(name.toString(), mins);
                sender.sendMessage(Component.text("Created phase '" + created.display() + "' (id: " + created.id() + ", " + mins + "m)! Use /event phase set " + created.id() + " anytime.", NamedTextColor.GREEN));
            }
            case "delete", "del" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event phase delete <phaseId>", NamedTextColor.RED));
                    return;
                }
                if (pm.deletePhase(args[2])) {
                    sender.sendMessage(Component.text("Deleted phase '" + args[2] + "'.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("Unknown phase ID: " + args[2], NamedTextColor.RED));
                }
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event phase set <phaseId>", NamedTextColor.RED));
                    return;
                }
                if (pm.setPhase(args[2])) {
                    plugin.getBossBarManager().update();
                    sender.sendMessage(Component.text("Switched to phase: " + args[2], NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Unknown phase ID: " + args[2], NamedTextColor.RED));
                }
            }
            case "add" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event phase add <minutes|10m|30s>", NamedTextColor.RED));
                    return;
                }
                int secs = parseDurationSeconds(args[2]);
                if (secs <= 0) {
                    sender.sendMessage(Component.text("Invalid time. Example: 10, 10m, or 30s.", NamedTextColor.RED));
                    return;
                }
                if (pm.addTime(secs)) {
                    plugin.getBossBarManager().update();
                    sender.sendMessage(Component.text("Added " + formatShort(secs) + " to current phase.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("No phase is currently running.", NamedTextColor.RED));
                }
            }
            case "remove", "sub" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /event phase remove <minutes|15m|30s>", NamedTextColor.RED));
                    return;
                }
                int secs = parseDurationSeconds(args[2]);
                if (secs <= 0) {
                    sender.sendMessage(Component.text("Invalid time. Example: 15, 15m, or 30s.", NamedTextColor.RED));
                    return;
                }
                if (pm.removeTime(secs)) {
                    plugin.getBossBarManager().update();
                    sender.sendMessage(Component.text("Removed " + formatShort(secs) + " from current phase.", NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text("No phase is currently running.", NamedTextColor.RED));
                }
            }
            case "duration" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Usage: /event phase duration <phaseId> <minutes>", NamedTextColor.RED));
                    return;
                }
                int mins = parseMinutes(args[3]);
                if (mins <= 0) {
                    sender.sendMessage(Component.text("Invalid minutes. Example: /event phase duration hunger 20", NamedTextColor.RED));
                    return;
                }
                if (pm.setPhaseDuration(args[2], mins)) {
                    sender.sendMessage(Component.text("Saved '" + args[2] + "' default length as " + mins + " minutes.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Unknown phase ID: " + args[2], NamedTextColor.RED));
                }
            }
            default -> sender.sendMessage(Component.text("Usage: /event phase <list|create|delete|set|add|remove|duration>", NamedTextColor.RED));
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("=== LarpTubeCivilization: Event ===", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("Event Controls:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /event start", NamedTextColor.WHITE).append(Component.text(" - Start event + opens auto-join", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event pause | resume | stop", NamedTextColor.WHITE).append(Component.text(" - Control both timers", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event next", NamedTextColor.WHITE).append(Component.text(" - Skip to the next phase", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event bossbar on | off", NamedTextColor.WHITE).append(Component.text(" - Show or hide top bossbar", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event borders on | off", NamedTextColor.WHITE).append(Component.text(" - Turn faction territory borders on/off", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event spawners on | off", NamedTextColor.WHITE).append(Component.text(" - Enable or disable mob spawners", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event airdrop <faction|all|status|reset>", NamedTextColor.WHITE).append(Component.text(" - Drop loot near players", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event lock on | off", NamedTextColor.WHITE).append(Component.text(" - Lock/unlock auto-join", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event reload", NamedTextColor.WHITE).append(Component.text(" - Reload config.yml", NamedTextColor.GRAY)));

        sender.sendMessage(Component.text("Grace Period:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /event grace <mins>", NamedTextColor.WHITE).append(Component.text(" - Set Grace length (e.g. 30)", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event grace add | remove <time>", NamedTextColor.WHITE).append(Component.text(" - Adjust Grace timer", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event grace start | end", NamedTextColor.WHITE).append(Component.text(" - Start or end Grace now", NamedTextColor.GRAY)));

        sender.sendMessage(Component.text("Phases:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /event phase list", NamedTextColor.WHITE).append(Component.text(" - See all phases & queue", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event phase create <mins> <name>", NamedTextColor.WHITE).append(Component.text(" - Create a new phase", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event phase delete <id>", NamedTextColor.WHITE).append(Component.text(" - Delete a phase", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event phase set <id>", NamedTextColor.WHITE).append(Component.text(" - Jump to any phase", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event phase add | remove <time>", NamedTextColor.WHITE).append(Component.text(" - Adjust phase timer", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event phase duration <id> <mins>", NamedTextColor.WHITE).append(Component.text(" - Save phase minutes", NamedTextColor.GRAY)));

        sender.sendMessage(Component.text("Phase Queue:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /event queue", NamedTextColor.WHITE).append(Component.text(" - Check queued phases", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event queue add <id>", NamedTextColor.WHITE).append(Component.text(" - Add a phase to queue", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event queue make <mins> <name>", NamedTextColor.WHITE).append(Component.text(" - Create & queue a phase", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event queue remove <#|all>", NamedTextColor.WHITE).append(Component.text(" - Remove from queue", NamedTextColor.GRAY)));

        sender.sendMessage(Component.text("One Life Mode:", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(" /event onelife on | off | reset", NamedTextColor.WHITE).append(Component.text(" - Toggle One Life Mode", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text(" /event revive <player>", NamedTextColor.WHITE).append(Component.text(" - Allow an eliminated player back in", NamedTextColor.GRAY)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("larptube.admin")) return List.of();
        if (args.length == 1) {
            return filter(List.of("start", "pause", "resume", "next", "stop", "grace", "phase", "queue", "airdrop", "spawners", "lock", "borders", "bossbar", "onelife", "revive", "reload"), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (sub.equals("airdrop") || sub.equals("drop")) {
                List<String> opts = new ArrayList<>(List.of("all", "status", "reset"));
                for (Faction f : plugin.getFactionManager().getFactions()) opts.add(f.getId());
                return filter(opts, args[1]);
            }
            if (sub.equals("lock") || sub.equals("bossbar") || sub.equals("borders") || sub.equals("border") || sub.equals("spawners") || sub.equals("spawner")) {
                return filter(List.of("on", "off"), args[1]);
            }
            if (sub.equals("grace")) {
                return filter(List.of("set", "add", "remove", "start", "end", "15", "30", "45"), args[1]);
            }
            if (sub.equals("queue")) {
                return filter(List.of("list", "add", "make", "remove", "clear"), args[1]);
            }
            if (sub.equals("phase")) {
                return filter(List.of("list", "create", "delete", "set", "add", "remove", "duration"), args[1]);
            }
            if (sub.equals("onelife")) {
                return filter(List.of("on", "off", "reset"), args[1]);
            }
        }
        if (args.length == 3) {
            String act = args[1].toLowerCase(Locale.ROOT);
            if (sub.equals("queue") && act.equals("add")) {
                List<String> ids = new ArrayList<>();
                for (Phase p : plugin.getPhaseManager().getPhases()) ids.add(p.id());
                return filter(ids, args[2]);
            }
            if (sub.equals("queue") && act.equals("make")) {
                return filter(List.of("5", "10", "15", "20", "30"), args[2]);
            }
            if (sub.equals("queue") && act.equals("remove")) {
                return filter(List.of("1", "2", "3", "all"), args[2]);
            }
            if (sub.equals("phase") && (act.equals("set") || act.equals("duration") || act.equals("delete") || act.equals("del"))) {
                List<String> ids = new ArrayList<>();
                for (Phase p : plugin.getPhaseManager().getPhases()) ids.add(p.id());
                for (Phase q : plugin.getPhaseManager().getQueuedPhases()) ids.add(q.id());
                return filter(ids, args[2]);
            }
            if (sub.equals("phase") && (act.equals("create") || act.equals("make"))) {
                return filter(List.of("5", "10", "15", "20", "30"), args[2]);
            }
            if ((sub.equals("grace") || sub.equals("phase")) && List.of("set", "add", "remove").contains(act)) {
                return filter(List.of("5", "10", "15", "30", "45"), args[2]);
            }
        }
        if (args.length == 4 && sub.equals("phase") && args[1].equalsIgnoreCase("duration")) {
            return filter(List.of("15", "20", "30", "45"), args[3]);
        }
        return List.of();
    }

    private int parseDurationSeconds(String input) {
        String s = input.trim().toLowerCase(Locale.ROOT);
        try {
            if (s.endsWith("s")) {
                return Integer.parseInt(s.substring(0, s.length() - 1));
            }
            if (s.endsWith("m")) {
                return Integer.parseInt(s.substring(0, s.length() - 1)) * 60;
            }
            return Integer.parseInt(s) * 60;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private int parseMinutes(String input) {
        String s = input.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith("m")) {
            s = s.substring(0, s.length() - 1);
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private String formatShort(int seconds) {
        if (seconds % 60 == 0) {
            return (seconds / 60) + "m";
        }
        return seconds + "s";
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
