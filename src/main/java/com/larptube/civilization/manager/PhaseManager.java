package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.Phase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;

public class PhaseManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final LarpTubeCivilization plugin;
    private final List<Phase> phases = new ArrayList<>();
    private final Deque<Phase> phaseQueue = new ArrayDeque<>();

    private int currentIndex = -1;
    private Phase activeCustomPhase = null;
    private int remainingSeconds = 0;
    private boolean running = false;
    private boolean paused = false;
    private boolean waitingForNext = false;
    private boolean entryLocked = false;

    private boolean graceActive = false;
    private int graceSeconds = 0;

    private BukkitTask timerTask;

    public PhaseManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void load() {
        phases.clear();
        List<Map<?, ?>> rawList = plugin.getConfig().getMapList("phases");
        for (Map<?, ?> map : rawList) {
            String id = String.valueOf(map.get("id"));
            String display = map.containsKey("display") ? String.valueOf(map.get("display")) : id;
            String instruction = map.containsKey("instruction") ? String.valueOf(map.get("instruction")) : "";
            int duration;
            if (map.get("minutes") instanceof Number n) {
                duration = Math.max(1, n.intValue() * 60);
            } else if (map.get("duration-seconds") instanceof Number n) {
                duration = Math.max(1, n.intValue());
            } else {
                duration = 600;
            }
            boolean pvp = map.get("pvp") instanceof Boolean b && b;
            Boolean oneLife = map.get("one-life") instanceof Boolean b ? b : null;
            Boolean friendlyFire = map.get("friendly-fire") instanceof Boolean b ? b : null;
            Boolean lockEntry = map.get("lock-entry") instanceof Boolean b ? b : null;
            Boolean startGrace = map.get("start-grace") instanceof Boolean b ? b : null;
            double hungerMult = map.get("hunger-multiplier") instanceof Number n ? Math.max(0.0, n.doubleValue()) : 1.0;
            boolean waitAtEnd = map.get("wait-at-end") instanceof Boolean b && b;
            String borderMode = map.get("border-mode") instanceof String s ? s : null;
            phases.add(new Phase(id, display, instruction, Math.max(1, duration), pvp, oneLife, friendlyFire, lockEntry, startGrace, hungerMult, waitAtEnd, borderMode));
        }
    }

    public List<Phase> getPhases() {
        return Collections.unmodifiableList(phases);
    }

    public Phase getCurrentPhase() {
        if (activeCustomPhase != null) {
            return activeCustomPhase;
        }
        if (currentIndex < 0 || currentIndex >= phases.size()) {
            return null;
        }
        return phases.get(currentIndex);
    }

    public List<Phase> getQueuedPhases() {
        return new ArrayList<>(phaseQueue);
    }

    public boolean queuePhase(String id) {
        for (Phase p : phases) {
            if (p.id().equalsIgnoreCase(id)) {
                phaseQueue.addLast(p);
                return true;
            }
        }
        return false;
    }

    public Phase createPhase(String display, int minutes) {
        String baseId = display.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (baseId.isEmpty()) baseId = "custom";
        String id = baseId;
        int suffix = 2;
        while (hasPhaseId(id)) {
            id = baseId + "_" + suffix++;
        }
        boolean pvp = currentIndex >= 0 && currentIndex < phases.size() && phases.get(currentIndex).pvp();
        Phase created = new Phase(id, display, display, Math.max(1, minutes) * 60, pvp, null, null, null, null, 1.0, false, null);
        phases.add(created);

        List<Map<?, ?>> rawList = plugin.getConfig().getMapList("phases");
        List<Map<String, Object>> updated = new ArrayList<>();
        for (Map<?, ?> entry : rawList) {
            Map<String, Object> copy = new java.util.LinkedHashMap<>();
            for (Map.Entry<?, ?> e : entry.entrySet()) {
                copy.put(String.valueOf(e.getKey()), e.getValue());
            }
            updated.add(copy);
        }
        Map<String, Object> newMap = new java.util.LinkedHashMap<>();
        newMap.put("id", created.id());
        newMap.put("display", created.display());
        newMap.put("instruction", created.instruction());
        newMap.put("minutes", Math.max(1, minutes));
        newMap.put("pvp", pvp);
        updated.add(newMap);
        plugin.getConfig().set("phases", updated);
        plugin.saveConfig();
        return created;
    }

    public boolean deletePhase(String id) {
        int removeIdx = -1;
        for (int i = 0; i < phases.size(); i++) {
            if (phases.get(i).id().equalsIgnoreCase(id)) {
                removeIdx = i;
                break;
            }
        }
        if (removeIdx < 0) return false;
        phases.remove(removeIdx);
        phaseQueue.removeIf(p -> p.id().equalsIgnoreCase(id));

        List<Map<?, ?>> rawList = plugin.getConfig().getMapList("phases");
        List<Map<String, Object>> updated = new ArrayList<>();
        for (Map<?, ?> entry : rawList) {
            if (!String.valueOf(entry.get("id")).equalsIgnoreCase(id)) {
                Map<String, Object> copy = new java.util.LinkedHashMap<>();
                for (Map.Entry<?, ?> e : entry.entrySet()) {
                    copy.put(String.valueOf(e.getKey()), e.getValue());
                }
                updated.add(copy);
            }
        }
        plugin.getConfig().set("phases", updated);
        plugin.saveConfig();
        return true;
    }

    private boolean hasPhaseId(String id) {
        for (Phase p : phases) {
            if (p.id().equalsIgnoreCase(id)) return true;
        }
        return false;
    }

    public Phase queueCustomPhase(String display, int minutes) {
        Phase created = createPhase(display, minutes);
        phaseQueue.addLast(created);
        return created;
    }

    public int clearQueue() {
        int size = phaseQueue.size();
        phaseQueue.clear();
        return size;
    }

    public Phase removeQueuedPhase(int oneBasedIndex) {
        if (oneBasedIndex < 1 || oneBasedIndex > phaseQueue.size()) {
            return null;
        }
        List<Phase> list = new ArrayList<>(phaseQueue);
        Phase removed = list.remove(oneBasedIndex - 1);
        phaseQueue.clear();
        phaseQueue.addAll(list);
        return removed;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isPaused() {
        return paused;
    }

    public int getRemainingSeconds() {
        return remainingSeconds;
    }

    public String getFormattedTime() {
        if (waitingForNext) {
            return "Soon";
        }
        if (!running && currentIndex < 0) {
            return plugin.getConfig().getString("scoreboard.idle-time-text", "--:--");
        }
        int mins = remainingSeconds / 60;
        int secs = remainingSeconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    public boolean isPvpAllowed() {
        if (graceActive) return false;
        Phase current = getCurrentPhase();
        return current != null && current.pvp();
    }

    public boolean isGraceActive() {
        return graceActive;
    }

    public int getGraceSeconds() {
        return graceSeconds;
    }

    public String getFormattedGraceTime() {
        if (!graceActive) {
            return "OFF";
        }
        int mins = graceSeconds / 60;
        int secs = graceSeconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    public void startGrace() {
        int mins = Math.max(1, plugin.getConfig().getInt("grace-period.minutes", 45));
        this.graceSeconds = mins * 60;
        this.graceActive = true;
        String msg = plugin.getConfig().getString(
                "grace-period.start-message",
                "<green>Grace Period has started for {minutes} minutes! PvP is OFF.</green>"
        ).replace("{minutes}", String.valueOf(mins));
        Bukkit.broadcast(MM.deserialize(msg));
        ensureTaskRunning();
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
    }

    public void stopGrace(boolean announce) {
        if (!graceActive) return;
        graceActive = false;
        graceSeconds = 0;
        if (announce) {
            String msg = plugin.getConfig().getString(
                    "grace-period.end-message",
                    "<red><bold>Grace Period has ended!</bold></red> <yellow>PvP is now enabled!</yellow>"
            );
            Bukkit.broadcast(MM.deserialize(msg));
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 1.2f);
            }
        }
        if (plugin.getConfig().getBoolean("borders.disable-after-grace", true)
                && plugin.getFactionManager().areBordersEnabled()) {
            plugin.getFactionManager().setBordersEnabled(false);
            Bukkit.broadcast(Component.text("Territory borders are now DOWN! Civilizations can cross.", NamedTextColor.YELLOW));
        }
        if (!running) {
            stopTask();
        }
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
    }

    public void addGraceTime(int seconds) {
        if (!graceActive) {
            graceActive = true;
            graceSeconds = Math.max(1, seconds);
            ensureTaskRunning();
        } else {
            graceSeconds = Math.max(1, graceSeconds + seconds);
        }
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
    }

    public void removeGraceTime(int seconds) {
        if (!graceActive) return;
        graceSeconds -= seconds;
        if (graceSeconds <= 0) {
            stopGrace(true);
        } else {
            plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
        }
    }

    public void setGraceTime(int seconds) {
        graceActive = true;
        graceSeconds = Math.max(1, seconds);
        ensureTaskRunning();
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
    }

    public void setDefaultGraceMinutes(int minutes) {
        plugin.getConfig().set("grace-period.minutes", Math.max(1, minutes));
        plugin.saveConfig();
    }

    public boolean isEntryLocked() {
        return entryLocked;
    }

    public void setEntryLocked(boolean entryLocked) {
        this.entryLocked = entryLocked;
    }

    public boolean start() {
        if (phases.isEmpty()) return false;
        stopTask();
        currentIndex = 0;
        activeCustomPhase = null;
        running = true;
        paused = false;
        entryLocked = false;
        activatePhase(phases.get(0));
        ensureTaskRunning();
        return true;
    }

    public void stop() {
        stopTask();
        running = false;
        paused = false;
        waitingForNext = false;
        entryLocked = false;
        graceActive = false;
        graceSeconds = 0;
        currentIndex = -1;
        activeCustomPhase = null;
        phaseQueue.clear();
        remainingSeconds = 0;
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
    }

    public boolean pause() {
        if (!running || paused) return false;
        paused = true;
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
        return true;
    }

    public boolean resume() {
        if (!running || !paused) return false;
        paused = false;
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
        return true;
    }

    public boolean nextPhase() {
        if (phases.isEmpty() && phaseQueue.isEmpty()) return false;
        if (!running) {
            return start();
        }
        if (!phaseQueue.isEmpty()) {
            Phase queued = phaseQueue.pollFirst();
            activeCustomPhase = queued;
            activatePhase(queued);
            return true;
        }
        activeCustomPhase = null;
        int next = currentIndex + 1;
        if (next >= phases.size()) {
            Bukkit.broadcast(Component.text("The final phase has ended! Event complete.", NamedTextColor.GOLD, TextDecoration.BOLD));
            stop();
            return false;
        }
        currentIndex = next;
        activatePhase(phases.get(currentIndex));
        return true;
    }

    public boolean setPhase(String id) {
        for (int i = 0; i < phases.size(); i++) {
            if (phases.get(i).id().equalsIgnoreCase(id) || phases.get(i).display().equalsIgnoreCase(id)) {
                stopTask();
                currentIndex = i;
                activeCustomPhase = null;
                running = true;
                paused = false;
                activatePhase(phases.get(i));
                ensureTaskRunning();
                return true;
            }
        }
        for (Phase q : phaseQueue) {
            if (q.id().equalsIgnoreCase(id) || q.display().equalsIgnoreCase(id)) {
                phaseQueue.remove(q);
                stopTask();
                activeCustomPhase = q;
                running = true;
                paused = false;
                activatePhase(q);
                ensureTaskRunning();
                return true;
            }
        }
        return false;
    }

    public boolean addTime(int seconds) {
        if (!running) return false;
        waitingForNext = false;
        remainingSeconds = Math.max(1, remainingSeconds + seconds);
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
        return true;
    }

    public boolean removeTime(int seconds) {
        if (!running) return false;
        remainingSeconds -= seconds;
        if (remainingSeconds <= 0) {
            handlePhaseTimerEnd();
        } else {
            plugin.getScoreboardManager().updateAll();
            plugin.getBossBarManager().update();
        }
        return true;
    }

    public boolean setTime(int seconds) {
        if (!running) return false;
        waitingForNext = false;
        remainingSeconds = Math.max(1, seconds);
        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
        return true;
    }

    public boolean setPhaseDuration(String id, int minutes) {
        List<Map<?, ?>> rawList = plugin.getConfig().getMapList("phases");
        boolean found = false;
        List<Map<String, Object>> updated = new ArrayList<>();
        for (Map<?, ?> entry : rawList) {
            Map<String, Object> copy = new java.util.LinkedHashMap<>();
            for (Map.Entry<?, ?> e : entry.entrySet()) {
                copy.put(String.valueOf(e.getKey()), e.getValue());
            }
            if (String.valueOf(copy.get("id")).equalsIgnoreCase(id)) {
                copy.remove("duration-seconds");
                copy.put("minutes", Math.max(1, minutes));
                found = true;
            }
            updated.add(copy);
        }
        if (!found) return false;
        plugin.getConfig().set("phases", updated);
        plugin.saveConfig();
        load();
        return true;
    }

    private void handlePhaseTimerEnd() {
        Phase current = getCurrentPhase();
        if (current != null && current.waitAtEnd()) {
            remainingSeconds = 0;
            waitingForNext = true;
            plugin.getScoreboardManager().updateAll();
            plugin.getBossBarManager().update();
            return;
        }
        nextPhase();
    }

    private void activatePhase(Phase phase) {
        this.waitingForNext = false;
        this.remainingSeconds = phase.durationSeconds();

        if (phase.oneLifeOverride() != null) {
            plugin.getOneLifeManager().setEnabled(phase.oneLifeOverride());
        }
        if (phase.friendlyFireOverride() != null) {
            plugin.getFactionManager().setFriendlyFire(phase.friendlyFireOverride());
        }
        if (phase.lockEntryOverride() != null) {
            this.entryLocked = phase.lockEntryOverride();
        }
        if (phase.borderMode() != null) {
            plugin.getFactionManager().setBorderMode(phase.borderMode());
        }
        if (Boolean.TRUE.equals(phase.startGrace()) && !graceActive) {
            startGrace();
        }

        Component header = Component.text("▶ PHASE: ", NamedTextColor.YELLOW, TextDecoration.BOLD)
                .append(Component.text(phase.display(), NamedTextColor.GREEN, TextDecoration.BOLD));
        Component desc = Component.text(phase.instruction(), NamedTextColor.WHITE);

        Bukkit.broadcast(Component.empty());
        Bukkit.broadcast(header);
        if (!phase.instruction().isEmpty()) {
            Bukkit.broadcast(desc);
        }
        Bukkit.broadcast(Component.empty());

        Title title = Title.title(
                Component.text(phase.display(), NamedTextColor.YELLOW, TextDecoration.BOLD),
                Component.text(phase.instruction(), NamedTextColor.WHITE),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500))
        );

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        }

        plugin.getScoreboardManager().updateAll();
        plugin.getBossBarManager().update();
    }

    private void ensureTaskRunning() {
        if (timerTask == null) {
            startTask();
        }
    }

    private void startTask() {
        timerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (paused) return;

            boolean updated = false;
            if (graceActive) {
                graceSeconds--;
                if (graceSeconds <= 0) {
                    stopGrace(true);
                } else {
                    updated = true;
                }
            }

            if (running && !waitingForNext) {
                remainingSeconds--;
                if (remainingSeconds <= 0) {
                    handlePhaseTimerEnd();
                    return;
                }
                updated = true;
            }

            if (updated) {
                plugin.getScoreboardManager().updateAll();
                plugin.getBossBarManager().update();
            }
        }, 20L, 20L);
    }

    private void stopTask() {
        if (timerTask != null) {
            timerTask.cancel();
            timerTask = null;
        }
    }
}
