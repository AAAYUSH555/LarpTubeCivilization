package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.*;

public class OneLifeManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final LarpTubeCivilization plugin;
    private final Set<UUID> eliminatedPlayers = new HashSet<>();
    private boolean enabled;
    private String kickMessage;
    private String broadcastElimination;

    public OneLifeManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration dataConfig) {
        eliminatedPlayers.clear();
        enabled = dataConfig.contains("one-life.enabled")
                ? dataConfig.getBoolean("one-life.enabled")
                : plugin.getConfig().getBoolean("one-life.enabled", false);

        kickMessage = plugin.getConfig().getString(
                "one-life.kick-message",
                "<red><bold>YOU HAVE BEEN ELIMINATED!</bold></red>\n<gray>One Life Mode is enabled.</gray>"
        );
        broadcastElimination = plugin.getConfig().getString(
                "one-life.broadcast-elimination",
                "<red>ELIMINATION!</red> <{color}>{faction}</{color}> <white>{player}</white> <gray>has been eliminated!</gray> <white>{remaining}</white> <gray>remain in the</gray> <{color}>{faction}</{color}> <gray>civilization.</gray>"
        );

        for (String uuidStr : dataConfig.getStringList("one-life.eliminated")) {
            try {
                eliminatedPlayers.add(UUID.fromString(uuidStr));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save(YamlConfiguration dataConfig) {
        dataConfig.set("one-life.enabled", enabled);
        List<String> list = new ArrayList<>();
        for (UUID uuid : eliminatedPlayers) {
            list.add(uuid.toString());
        }
        dataConfig.set("one-life.eliminated", list);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        plugin.saveData();
    }

    public boolean isEliminated(UUID uuid) {
        return eliminatedPlayers.contains(uuid);
    }

    public void eliminate(Player player) {
        if (!enabled || player.hasPermission("larptube.onelife.bypass")) {
            return;
        }
        eliminatedPlayers.add(player.getUniqueId());
        plugin.saveData();

        // Kick on the next tick so death handling finishes cleanly
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.kick(getKickComponent());
            }
            plugin.getScoreboardManager().updateAll();
        });
    }

    public Component buildEliminationMessage(Player player) {
        FactionManager fm = plugin.getFactionManager();
        Faction faction = fm.getPlayerFaction(player.getUniqueId());
        if (faction == null) {
            return MM.deserialize("<red>ELIMINATION!</red> <white>" + player.getName() + "</white> <gray>has been eliminated!</gray>");
        }
        int remaining = fm.getRemainingPlayerCount(faction.getId());
        if (!isEliminated(player.getUniqueId())) {
            remaining = Math.max(0, remaining - 1);
        }
        String colorTag = faction.getColor().toString().toLowerCase(Locale.ROOT);
        String msg = broadcastElimination
                .replace("{player}", player.getName())
                .replace("{faction}", faction.getDisplayName())
                .replace("{color}", colorTag)
                .replace("{remaining}", String.valueOf(remaining));
        return MM.deserialize(msg);
    }

    public boolean revive(UUID uuid) {
        boolean removed = eliminatedPlayers.remove(uuid);
        if (removed) {
            plugin.saveData();
        }
        return removed;
    }

    public void clearAllEliminations() {
        eliminatedPlayers.clear();
        plugin.saveData();
    }

    public Component getKickComponent() {
        return MM.deserialize(kickMessage);
    }
}
