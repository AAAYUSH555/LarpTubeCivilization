package com.larptube.civilization.command;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.manager.FactionManager;
import com.larptube.civilization.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class FactionChatCommand implements CommandExecutor {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final LarpTubeCivilization plugin;

    public FactionChatCommand(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can use this command.", NamedTextColor.RED));
            return true;
        }

        FactionManager fm = plugin.getFactionManager();
        if (command.getName().equalsIgnoreCase("global")) {
            if (fm.isFactionChatEnabled(player.getUniqueId())) {
                fm.setFactionChat(player.getUniqueId(), false);
                player.sendMessage(Component.text("Switched to Global Chat.", NamedTextColor.GREEN));
            } else {
                player.sendMessage(Component.text("You are already in Global Chat.", NamedTextColor.GRAY));
            }
            return true;
        }

        Faction faction = fm.getPlayerFaction(player.getUniqueId());
        if (faction == null) {
            player.sendMessage(Component.text("You are not in a faction!", NamedTextColor.RED));
            return true;
        }

        // Support one-off message: /fchat <message>
        if (args.length > 0) {
            String msg = String.join(" ", args);
            Component formatted = Component.text("[Faction] ", NamedTextColor.DARK_GRAY)
                    .append(MM.deserialize(faction.getIconMiniMessage()))
                    .append(Component.space())
                    .append(Component.text(player.getName(), faction.getColor()))
                    .append(Component.text(": ", NamedTextColor.GRAY))
                    .append(Component.text(msg, NamedTextColor.WHITE));
            for (Player member : fm.getOnlineMembers(faction.getId())) {
                member.sendMessage(formatted);
            }
            return true;
        }

        boolean nowEnabled = fm.toggleFactionChat(player.getUniqueId());
        if (nowEnabled) {
            player.sendMessage(Component.text("Faction Chat ", NamedTextColor.GRAY)
                    .append(Component.text("ENABLED", NamedTextColor.GREEN))
                    .append(Component.text(" — only your faction can see your messages. Use /fchat or /global to exit.", NamedTextColor.GRAY)));
        } else {
            player.sendMessage(Component.text("Switched back to Global Chat.", NamedTextColor.GREEN));
        }
        return true;
    }
}
