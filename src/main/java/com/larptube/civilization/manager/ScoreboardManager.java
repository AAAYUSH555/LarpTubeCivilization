package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Faction;
import com.larptube.civilization.model.Phase;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.*;

public class ScoreboardManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String OBJECTIVE_NAME = "ltc_board";

    private final LarpTubeCivilization plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();

    public ScoreboardManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void setupPlayer(Player player) {
        org.bukkit.scoreboard.ScoreboardManager manager = Bukkit.getScoreboardManager();
        Scoreboard board = manager.getNewScoreboard();
        Component title = MM.deserialize(plugin.getConfig().getString(
                "scoreboard.title", "<#E6D5B8><bold>LarpTube Civilization</bold></#E6D5B8>"));
        Objective obj = board.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, title);
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        boards.put(player.getUniqueId(), board);
        player.setScoreboard(board);
        updatePlayer(player);
    }

    public void removePlayer(Player player) {
        boards.remove(player.getUniqueId());
    }

    public void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayer(player);
        }
    }

    public void updatePlayer(Player player) {
        Scoreboard board = boards.get(player.getUniqueId());
        if (board == null) {
            setupPlayer(player);
            return;
        }
        Objective obj = board.getObjective(OBJECTIVE_NAME);
        if (obj == null) return;

        Component title = MM.deserialize(plugin.getConfig().getString(
                "scoreboard.title", "<#E6D5B8><bold>LarpTube Civilization</bold></#E6D5B8>"));
        obj.displayName(title);

        List<Component> lines = buildLines();
        int totalLines = lines.size();

        for (String entry : new HashSet<>(board.getEntries())) {
            if (entry.startsWith("ltc_")) {
                int idx = parseIndex(entry);
                if (idx < 0 || idx >= totalLines) {
                    board.resetScores(entry);
                }
            } else {
                board.resetScores(entry);
            }
        }

        for (int i = 0; i < totalLines; i++) {
            int scoreValue = totalLines - 1 - i;
            String entryKey = "ltc_" + scoreValue;
            Score score = obj.getScore(entryKey);
            score.customName(lines.get(i));
            score.numberFormat(NumberFormat.blank());
            score.setScore(scoreValue);
        }
    }

    private List<Component> buildLines() {
        List<Component> lines = new ArrayList<>();
        PhaseManager pm = plugin.getPhaseManager();
        FactionManager fm = plugin.getFactionManager();
        Phase current = pm.getCurrentPhase();

        String timeText = pm.isRunning() || current != null ? pm.getFormattedTime() : "--:--";
        String phaseName = current != null ? current.display() : "Waiting";
        String graceText = pm.getFormattedGraceTime();
        if (pm.isPaused()) {
            timeText = timeText + " (Paused)";
        }

        List<String> configLines = plugin.getConfig().getStringList("scoreboard.lines");
        if (configLines.isEmpty()) {
            configLines = List.of(
                    "",
                    "<white>Next Phase: </white><green>{time}</green>",
                    "<white>Phase: </white><green>{phase}</green>",
                    "<white>Grace: </white><green>{grace}</green>",
                    "",
                    "<yellow><bold>Remaining Players</bold></yellow>",
                    "{factions}",
                    ""
            );
        }

        String factionFormat = plugin.getConfig().getString(
                "scoreboard.faction-format",
                "{icon} <white>{faction}: </white><green>{count}</green>"
        );

        for (String rawLine : configLines) {
            if (rawLine.trim().equals("{factions}")) {
                for (Faction faction : fm.getFactions()) {
                    int count = fm.getRemainingPlayerCount(faction.getId());
                    String colorTag = faction.getColor().toString().toLowerCase(Locale.ROOT);
                    String formatted = factionFormat
                            .replace("{icon}", faction.getIconMiniMessage())
                            .replace("{faction}", faction.getDisplayName())
                            .replace("{color}", colorTag)
                            .replace("{count}", String.valueOf(count));
                    lines.add(MM.deserialize(formatted));
                }
            } else if (rawLine.isEmpty()) {
                lines.add(Component.empty());
            } else {
                String cleaned = rawLine.replaceAll("<sprite:[^>]*>\\s*", "");
                String replaced = cleaned
                        .replace("{phase}", phaseName)
                        .replace("{time}", timeText)
                        .replace("{grace}", graceText);
                lines.add(MM.deserialize(replaced));
            }
        }
        return lines;
    }

    private int parseIndex(String entry) {
        try {
            return Integer.parseInt(entry.substring(4));
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
