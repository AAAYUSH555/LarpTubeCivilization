package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Phase;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;

public class BossBarManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final LarpTubeCivilization plugin;
    private BossBar bossBar;
    private boolean enabled;
    private String textTemplate;
    private BossBar.Color color;
    private BossBar.Overlay overlay;

    public BossBarManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void load() {
        enabled = plugin.getConfig().getBoolean("bossbar.enabled", true);
        textTemplate = plugin.getConfig().getString(
                "bossbar.text",
                "<yellow><bold>{phase}</bold></yellow> <gray>·</gray> <white>Next: <green>{time}</green></white> <gray>·</gray> <white>Grace: <green>{grace}</green></white>"
        );
        color = parseColor(plugin.getConfig().getString("bossbar.color", "YELLOW"));
        overlay = parseOverlay(plugin.getConfig().getString("bossbar.style", "PROGRESS"));

        if (bossBar == null) {
            bossBar = BossBar.bossBar(Component.empty(), 1.0f, color, overlay);
        } else {
            bossBar.color(color);
            bossBar.overlay(overlay);
        }

        if (enabled) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.showBossBar(bossBar);
            }
            update();
        } else {
            hideAll();
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        plugin.getConfig().set("bossbar.enabled", enabled);
        plugin.saveConfig();
        if (enabled) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.showBossBar(bossBar);
            }
            update();
        } else {
            hideAll();
        }
    }

    public void addPlayer(Player player) {
        if (enabled && bossBar != null) {
            player.showBossBar(bossBar);
        }
    }

    public void removePlayer(Player player) {
        if (bossBar != null) {
            player.hideBossBar(bossBar);
        }
    }

    public void hideAll() {
        if (bossBar == null) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.hideBossBar(bossBar);
        }
    }

    public void update() {
        if (!enabled || bossBar == null) return;

        PhaseManager pm = plugin.getPhaseManager();
        Phase current = pm.getCurrentPhase();

        String phaseName = current != null ? current.display() : "Waiting";
        String instruction = current != null ? current.instruction() : "Event starting soon";
        String timeText = pm.isRunning() || current != null ? pm.getFormattedTime() : "--:--";
        if (pm.isPaused()) {
            timeText = timeText + " (Paused)";
        }
        String graceText = pm.getFormattedGraceTime();

        String formatted = textTemplate
                .replace("{phase}", phaseName)
                .replace("{instruction}", instruction)
                .replace("{time}", timeText)
                .replace("{grace}", graceText);

        bossBar.name(MM.deserialize(formatted));

        float progress = 1.0f;
        if (current != null && pm.isRunning() && current.durationSeconds() > 0) {
            progress = Math.max(0.0f, Math.min(1.0f, (float) pm.getRemainingSeconds() / current.durationSeconds()));
        }
        bossBar.progress(progress);
    }

    private BossBar.Color parseColor(String name) {
        try {
            return BossBar.Color.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BossBar.Color.YELLOW;
        }
    }

    private BossBar.Overlay parseOverlay(String name) {
        try {
            return BossBar.Overlay.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BossBar.Overlay.PROGRESS;
        }
    }
}
