package ua.atherium.telegramlink.data;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import ua.atherium.telegramlink.TelegramVanillaLink;

import java.io.File;
import java.io.IOException;

public class CooldownManager {
    private final TelegramVanillaLink plugin;
    private File cooldownsFile;
    private FileConfiguration cooldownsConfig;

    public CooldownManager(TelegramVanillaLink plugin) {
        this.plugin = plugin;
        setup();
    }

    public void setup() {
        cooldownsFile = new File(plugin.getDataFolder(), "cooldowns.yml");
        if (!cooldownsFile.exists()) {
            try {
                cooldownsFile.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        cooldownsConfig = YamlConfiguration.loadConfiguration(cooldownsFile);
    }

    public void setCooldown(long chatId, long cooldownEnd) {
        cooldownsConfig.set(String.valueOf(chatId), cooldownEnd);
        save();
    }

    public long getCooldown(long chatId) {
        return cooldownsConfig.getLong(String.valueOf(chatId), 0);
    }

    public void save() {
        try {
            cooldownsConfig.save(cooldownsFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
