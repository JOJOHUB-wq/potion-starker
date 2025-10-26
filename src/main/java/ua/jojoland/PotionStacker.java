package ua.jojoland;

import org.bukkit.plugin.java.JavaPlugin;

public final class PotionStacker extends JavaPlugin {
    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(new PotionListener(this), this);
        getLogger().info("PotionStacker (water-only) enabled successfully!");
    }

    @Override
    public void onDisable() {
        getLogger().info("PotionStacker disabled.");
    }
}
