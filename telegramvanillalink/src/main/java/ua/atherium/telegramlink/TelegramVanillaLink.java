package ua.atherium.telegramlink;

import org.bukkit.plugin.java.JavaPlugin;

import ua.atherium.telegramlink.data.CooldownManager;

public final class TelegramVanillaLink extends JavaPlugin {

    private TelegramBotManager botManager;
    private CooldownManager cooldownManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        botManager = new TelegramBotManager(this);
        botManager.initialize();
        cooldownManager = new CooldownManager(this);
    }

    @Override
    public void onDisable() {
        if (botManager != null) {
            botManager.shutdown();
        }
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }
}
