package ua.atherium.telegramlink;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

public class ConfigManager {

    private final TelegramVanillaLink plugin;
    private String botToken;
    private String alreadyRegisteredMessage;
    private String notRegisteredMessage;
    private String applyButton;
    private String contactAdminButton;
    private String applicationSentMessage;
    private String acceptedMessage;
    private String deniedMessage;
    private String retryLaterMessage;
    private int retryDays;
    private List<String> questions;

    public ConfigManager(TelegramVanillaLink plugin) {
        this.plugin = plugin;
        load();
    }

    private void load() {
        plugin.saveDefaultConfig();
        FileConfiguration config = plugin.getConfig();

        botToken = config.getString("telegram.bot_token");
        alreadyRegisteredMessage = config.getString("settings.messages.already_registered");
        notRegisteredMessage = config.getString("settings.messages.not_registered");
        applyButton = config.getString("settings.messages.apply_button");
        contactAdminButton = config.getString("settings.messages.contact_admin_button");
        applicationSentMessage = config.getString("settings.messages.application_sent");
        acceptedMessage = config.getString("settings.messages.accepted");
        deniedMessage = config.getString("settings.messages.denied");
        retryLaterMessage = config.getString("settings.messages.retry_later");
        retryDays = config.getInt("settings.application_questions.retry_days");
        questions = config.getStringList("settings.application_questions.questions");
    }

    public String getBotToken() {
        return botToken;
    }

    public String getAlreadyRegisteredMessage() {
        return alreadyRegisteredMessage;
    }

    public String getNotRegisteredMessage() {
        return notRegisteredMessage;
    }

    public String getApplyButton() {
        return applyButton;
    }

    public String getContactAdminButton() {
        return contactAdminButton;
    }

    public String getApplicationSentMessage() {
        return applicationSentMessage;
    }

    public String getAcceptedMessage() {
        return acceptedMessage;
    }

    public String getDeniedMessage() {
        return deniedMessage;
    }

    public String getRetryLaterMessage() {
        return retryLaterMessage;
    }

    public int getRetryDays() {
        return retryDays;
    }

    public List<String> getQuestions() {
        return questions;
    }
}
