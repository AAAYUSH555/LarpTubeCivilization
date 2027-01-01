package com.larptube.civilization;

import com.larptube.civilization.command.EventCommand;
import com.larptube.civilization.command.FactionChatCommand;
import com.larptube.civilization.command.FactionCommand;
import com.larptube.civilization.listener.PlayerListener;
import com.larptube.civilization.manager.AirdropManager;
import com.larptube.civilization.manager.BossBarManager;
import com.larptube.civilization.manager.FactionManager;
import com.larptube.civilization.manager.OneLifeManager;
import com.larptube.civilization.manager.PhaseManager;
import com.larptube.civilization.manager.RoleManager;
import com.larptube.civilization.manager.ScoreboardManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class LarpTubeCivilization extends JavaPlugin {
    private static final int CONFIG_VERSION = 2;

    private File dataFile;
    private YamlConfiguration dataConfig;

    private FactionManager factionManager;
    private OneLifeManager oneLifeManager;
    private PhaseManager phaseManager;
    private ScoreboardManager scoreboardManager;
    private BossBarManager bossBarManager;
    private AirdropManager airdropManager;
    private RoleManager roleManager;
    private boolean spawnersDisabled = true;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        updateConfigIfOutdated();
        initDataFile();

        this.oneLifeManager = new OneLifeManager(this);
        this.factionManager = new FactionManager(this);
        this.phaseManager = new PhaseManager(this);
        this.scoreboardManager = new ScoreboardManager(this);
        this.bossBarManager = new BossBarManager(this);
        this.airdropManager = new AirdropManager(this);
        this.roleManager = new RoleManager(this);

        loadAll();

        Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);

        PluginCommand factionCmd = getCommand("faction");
        if (factionCmd != null) {
            FactionCommand executor = new FactionCommand(this);
            factionCmd.setExecutor(executor);
            factionCmd.setTabCompleter(executor);
        }

        PluginCommand eventCmd = getCommand("event");
        if (eventCmd != null) {
            EventCommand executor = new EventCommand(this);
            eventCmd.setExecutor(executor);
            eventCmd.setTabCompleter(executor);
        }

        FactionChatCommand chatExecutor = new FactionChatCommand(this);
        PluginCommand fchatCmd = getCommand("fchat");
        if (fchatCmd != null) {
            fchatCmd.setExecutor(chatExecutor);
        }
        PluginCommand globalCmd = getCommand("global");
        if (globalCmd != null) {
            globalCmd.setExecutor(chatExecutor);
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            factionManager.applyPlayerFormatting(player);
            factionManager.applyPlayerBorder(player);
            roleManager.applyRolePerks(player);
            scoreboardManager.setupPlayer(player);
            bossBarManager.addPlayer(player);
        }
        scoreboardManager.updateAll();
        bossBarManager.update();

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            factionManager.spawnLeaderCrownParticles();
            factionManager.spawnTerritoryBorderParticles();
            factionManager.enforceAllBorders();
        }, 4L, 4L);

        getLogger().info("LarpTubeCivilization enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (phaseManager != null) {
            phaseManager.stop();
        }
        if (bossBarManager != null) {
            bossBarManager.hideAll();
        }
        saveData();
        getLogger().info("LarpTubeCivilization disabled.");
    }

    public void reloadAll() {
        reloadConfig();
        initDataFile();
        loadAll();
        for (Player player : Bukkit.getOnlinePlayers()) {
            factionManager.applyPlayerFormatting(player);
            factionManager.applyPlayerBorder(player);
            factionManager.enforcePlayerBounds(player);
            roleManager.applyRolePerks(player);
        }
        scoreboardManager.updateAll();
        bossBarManager.update();
    }

    private void loadAll() {
        spawnersDisabled = dataConfig.contains("spawners-disabled")
                ? dataConfig.getBoolean("spawners-disabled")
                : getConfig().getBoolean("disable-spawners", true);
        oneLifeManager.load(dataConfig);
        factionManager.load(dataConfig);
        phaseManager.load();
        bossBarManager.load();
        airdropManager.load(dataConfig);
        roleManager.load(dataConfig);
    }

    private void updateConfigIfOutdated() {
        File configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            saveDefaultConfig();
            return;
        }
        YamlConfiguration diskConfig = YamlConfiguration.loadConfiguration(configFile);
        int currentVersion = diskConfig.getInt("config-version", 1);
        if (currentVersion >= CONFIG_VERSION) return;

        File backupFile = new File(getDataFolder(), "config.old.yml");
        try {
            Files.copy(configFile.toPath(), backupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            saveResource("config.yml", true);
            reloadConfig();
            getLogger().info("Updated config.yml to version " + CONFIG_VERSION + " (old file saved as config.old.yml).");
        } catch (IOException e) {
            getLogger().warning("Could not auto-update config.yml: " + e.getMessage());
        }
    }

    private void initDataFile() {
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                getDataFolder().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("Could not create data.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public void saveData() {
        if (dataConfig == null || dataFile == null) return;
        factionManager.save(dataConfig);
        oneLifeManager.save(dataConfig);
        airdropManager.save(dataConfig);
        roleManager.save(dataConfig);
        dataConfig.set("spawners-disabled", spawnersDisabled);
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }

    public FactionManager getFactionManager() {
        return factionManager;
    }

    public OneLifeManager getOneLifeManager() {
        return oneLifeManager;
    }

    public PhaseManager getPhaseManager() {
        return phaseManager;
    }

    public ScoreboardManager getScoreboardManager() {
        return scoreboardManager;
    }

    public BossBarManager getBossBarManager() {
        return bossBarManager;
    }

    public AirdropManager getAirdropManager() {
        return airdropManager;
    }

    public RoleManager getRoleManager() {
        return roleManager;
    }

    public boolean isSpawnersDisabled() {
        return spawnersDisabled;
    }

    public void setSpawnersDisabled(boolean disabled) {
        this.spawnersDisabled = disabled;
        saveData();
    }
}
