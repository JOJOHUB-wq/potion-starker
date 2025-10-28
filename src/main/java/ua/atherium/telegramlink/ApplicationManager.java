package ua.atherium.telegramlink;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class ApplicationManager {

    private final TelegramVanillaLink plugin;
    private final File dataFolder;
    private final File registeredUsersFile;
    private final File applicationsFile;
    private final File cooldownsFile;
    private final FileConfiguration registeredUsersConfig;
    private final FileConfiguration applicationsConfig;
    private final FileConfiguration cooldownsConfig;

    public ApplicationManager(TelegramVanillaLink plugin) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "data");
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        this.registeredUsersFile = new File(dataFolder, "registered_users.yml");
        this.applicationsFile = new File(dataFolder, "applications.yml");
        this.cooldownsFile = new File(dataFolder, "cooldowns.yml");

        this.registeredUsersConfig = loadConfig(registeredUsersFile);
        this.applicationsConfig = loadConfig(applicationsFile);
        this.cooldownsConfig = loadConfig(cooldownsFile);
    }

    private FileConfiguration loadConfig(File file) {
        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    private void saveConfig(FileConfiguration config, File file) {
        try {
            config.save(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public boolean isRegistered(long userId) {
        return registeredUsersConfig.getBoolean(String.valueOf(userId));
    }

    public void setRegistered(long userId, boolean registered) {
        registeredUsersConfig.set(String.valueOf(userId), registered ? true : null);
        saveConfig(registeredUsersConfig, registeredUsersFile);
    }

    public boolean hasPendingApplication(long userId) {
        return applicationsConfig.isConfigurationSection(String.valueOf(userId));
    }

    public String createApplication(long userId, String username, List<String> answers) {
        String applicationId = UUID.randomUUID().toString().substring(0, 8);
        String path = "apps." + applicationId;
        applicationsConfig.set(path + ".userId", userId);
        applicationsConfig.set(path + ".username", username);
        applicationsConfig.set(path + ".answers", answers);
        saveConfig(applicationsConfig, applicationsFile);
        return applicationId;
    }

    public void removeApplication(String applicationId) {
        applicationsConfig.set("apps." + applicationId, null);
        saveConfig(applicationsConfig, applicationsFile);
    }

    public Map<String, Map<String, Object>> getPendingApplications() {
        if (!applicationsConfig.isConfigurationSection("apps")) {
            return Collections.emptyMap();
        }
        return applicationsConfig.getConfigurationSection("apps").getValues(false)
                .entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> (Map<String, Object>) entry.getValue()
                ));
    }


    public void setCooldown(long userId) {
        long cooldownUntil = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(plugin.getConfigManager().getRetryDays());
        cooldownsConfig.set(String.valueOf(userId), cooldownUntil);
        saveConfig(cooldownsConfig, cooldownsFile);
    }

    public long getCooldown(long userId) {
        return cooldownsConfig.getLong(String.valueOf(userId), 0);
    }

    public boolean isOnCooldown(long userId) {
        return System.currentTimeMillis() < getCooldown(userId);
    }
}
