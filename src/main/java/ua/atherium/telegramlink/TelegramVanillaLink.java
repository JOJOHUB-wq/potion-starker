package ua.atherium.telegramlink;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class TelegramVanillaLink extends JavaPlugin implements Listener {

    private ConfigManager configManager;
    private TelegramBotManager telegramBotManager;
    private ApplicationManager applicationManager;
    private AdminPanel adminPanel;
    private boolean maintenanceMode = false;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        applicationManager = new ApplicationManager(this);
        adminPanel = new AdminPanel(this);
        telegramBotManager = new TelegramBotManager(this);

        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        if (telegramBotManager != null) {
            telegramBotManager.shutdown();
        }
    }

    @EventHandler
    public void onPlayerLogin(PlayerLoginEvent event) {
        if (maintenanceMode) {
            event.disallow(PlayerLoginEvent.Result.KICK_OTHER, "§cСервер находится на технических работах.");
        }
    }

    public void setMaintenanceMode(boolean maintenanceMode) {
        this.maintenanceMode = maintenanceMode;
    }

    public boolean isMaintenanceMode() {
        return maintenanceMode;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public ApplicationManager getApplicationManager() {
        return applicationManager;
    }

    public AdminPanel getAdminPanel() {
        return adminPanel;
    }

    public TelegramBotManager getTelegramBotManager() {
        return telegramBotManager;
    }
}
