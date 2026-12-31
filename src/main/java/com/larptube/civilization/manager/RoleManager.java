package com.larptube.civilization.manager;

import com.larptube.civilization.LarpTubeCivilization;
import com.larptube.civilization.model.PlayerRole;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RoleManager {
    private final LarpTubeCivilization plugin;
    private final Map<UUID, PlayerRole> playerRoles = new HashMap<>();

    public RoleManager(LarpTubeCivilization plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration dataConfig) {
        playerRoles.clear();
        ConfigurationSection section = dataConfig.getConfigurationSection("roles");
        if (section == null) return;

        for (String uuidStr : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                PlayerRole role = PlayerRole.fromId(section.getString(uuidStr));
                if (role != null) {
                    playerRoles.put(uuid, role);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save(YamlConfiguration dataConfig) {
        dataConfig.set("roles", null);
        for (Map.Entry<UUID, PlayerRole> entry : playerRoles.entrySet()) {
            dataConfig.set("roles." + entry.getKey().toString(), entry.getValue().getId());
        }
    }

    public PlayerRole getRole(UUID uuid) {
        return playerRoles.get(uuid);
    }

    public void setRole(UUID uuid, PlayerRole role) {
        if (role == null) {
            playerRoles.remove(uuid);
        } else {
            playerRoles.put(uuid, role);
        }
        plugin.saveData();
    }
}
