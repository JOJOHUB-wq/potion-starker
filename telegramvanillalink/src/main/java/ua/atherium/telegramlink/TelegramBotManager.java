package ua.atherium.telegramlink;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.GetUpdates;
import com.pengrad.telegrambot.model.request.InlineKeyboardButton;
import com.pengrad.telegrambot.model.request.InlineKeyboardMarkup;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.GetUpdatesResponse;
import ua.atherium.telegramlink.data.UserManager;
import ua.atherium.telegramlink.listeners.CallbackQueryListener;
import ua.atherium.telegramlink.listeners.MessageListener;

import java.util.List;
import java.util.stream.Collectors;

public class TelegramBotManager {

    private static final long MAIN_ADMIN_ID = 699246826;

    private final TelegramVanillaLink plugin;
    private final UserManager userManager;
    private TelegramBot bot;
    private List<Long> adminIds;

    public TelegramBotManager(TelegramVanillaLink plugin) {
        this.plugin = plugin;
        this.userManager = new UserManager();
    }


    public boolean isAdmin(long chatId) {
        return adminIds.contains(chatId);
    }

    public List<Long> getAdminIds() {
        return adminIds;
    }

    private CallbackQueryListener callbackQueryListener;
    private MessageListener messageListener;

    public void initialize() {
        String botToken = plugin.getConfig().getString("telegram.bot_token");
        if (botToken == null || botToken.equals("YOUR_BOT_TOKEN_HERE")) {
            plugin.getLogger().severe("Telegram bot token is not configured. Please set it in config.yml");
            return;
        }
        this.bot = new TelegramBot(botToken);
        this.callbackQueryListener = new CallbackQueryListener(plugin, bot, this, userManager);
        this.messageListener = new MessageListener(plugin, bot, this, userManager);

        adminIds = plugin.getConfig().getLongList("telegram.regular_admin_ids");
        if (!adminIds.contains(MAIN_ADMIN_ID)) {
            adminIds.add(MAIN_ADMIN_ID);
        }

        startPolling();
    }

    private void startPolling() {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            GetUpdates getUpdates = new GetUpdates().limit(100).offset(0).timeout(0);
            while (!Thread.currentThread().isInterrupted()) {
                GetUpdatesResponse updatesResponse = bot.execute(getUpdates);
                List<Update> updates = updatesResponse.updates();

                if (updates != null) {
                    for (Update update : updates) {
                        if (update.message() != null && update.message().text() != null) {
                            if (update.message().text().equals("/start")) {
                                handleStartCommand(update.message().chat().id());
                            } else {
                                messageListener.onTextMessage(update.message());
                            }
                        } else if (update.callbackQuery() != null) {
                            callbackQueryListener.onCallbackQuery(update.callbackQuery());
                        }
                        getUpdates.offset(update.updateId() + 1);
                    }
                }
            }
        });
    }

    private void handleStartCommand(long chatId) {
        if (isAdmin(chatId)) {
            String message = "Добро пожаловать в админ-панель!";
            InlineKeyboardMarkup inlineKeyboard = new InlineKeyboardMarkup(
                    new InlineKeyboardButton("🔄 Перезапустить сервер").callbackData("restart_server"),
                    new InlineKeyboardButton("💬 Консоль").callbackData("console"),
                    new InlineKeyboardButton("🧱 Тех.работы").callbackData("maintenance"),
                    new InlineKeyboardButton("📁 Скачать сборку").callbackData("download_build"),
                    new InlineKeyboardButton("🧾 Получить лог").callbackData("get_log"),
                    new InlineKeyboardButton("📬 Заявки").callbackData("applications"));
            bot.execute(new SendMessage(chatId, message).replyMarkup(inlineKeyboard));
        } else {
            // show user panel
            String message = plugin.getConfig().getString("settings.messages.not_registered");
            InlineKeyboardMarkup inlineKeyboard = new InlineKeyboardMarkup(
                    new InlineKeyboardButton(plugin.getConfig().getString("settings.messages.apply_button")).callbackData("apply"),
                    new InlineKeyboardButton(plugin.getConfig().getString("settings.messages.contact_admin_button")).callbackData("contact_admin"));
            bot.execute(new SendMessage(chatId, message).replyMarkup(inlineKeyboard));
        }
    }

    public void shutdown() {
        if (bot != null) {
            bot.shutdown();
        }
    }
}
