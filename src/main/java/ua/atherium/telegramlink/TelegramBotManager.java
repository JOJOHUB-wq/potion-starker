package ua.atherium.telegramlink;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.User;
import com.pengrad.telegrambot.model.request.InlineKeyboardButton;
import com.pengrad.telegrambot.model.request.InlineKeyboardMarkup;
import com.pengrad.telegrambot.model.request.Keyboard;
import com.pengrad.telegrambot.model.request.ReplyKeyboardMarkup;
import com.pengrad.telegrambot.request.ForwardMessage;
import com.pengrad.telegrambot.request.SendMessage;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class TelegramBotManager {

    private final TelegramVanillaLink plugin;
    private final TelegramBot bot;
    private final Map<Long, Integer> userQuestionState = new ConcurrentHashMap<>();
    private final Map<Long, List<String>> userAnswers = new ConcurrentHashMap<>();
    private final Map<Long, String> pendingDenials = new ConcurrentHashMap<>();
    private final List<Long> contactingAdmin = new ArrayList<>();

    public TelegramBotManager(TelegramVanillaLink plugin) {
        this.plugin = plugin;
        this.bot = new TelegramBot(plugin.getConfigManager().getBotToken());
        this.bot.setUpdatesListener(this::handleUpdates);
    }

    private int handleUpdates(List<Update> updates) {
        for (Update update : updates) {
            if (update.message() != null) {
                handleMessage(update.message());
            } else if (update.callbackQuery() != null) {
                String[] data = update.callbackQuery().data().split(":");
                long userId = update.callbackQuery().from().id();
                String action = data[0];
                String value = data.length > 1 ? data[1] : null;

                if (plugin.getAdminPanel().isAdmin(userId) && "admin".equals(action)) {
                    plugin.getAdminPanel().handleAdminCallback(value);
                    return UpdatesListener.CONFIRMED_UPDATES_ALL;
                }

                if ("accept".equals(action)) {
                    handleAcceptApplication(value);
                } else if ("deny".equals(action)) {
                    pendingDenials.put(userId, value);
                    bot.execute(new SendMessage(userId, "Введите причину отказа:"));
                }
            }
        }
        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    private void handleMessage(Message message) {
        long userId = message.from().id();
        String text = message.text();

        if (plugin.getAdminPanel().isAdmin(userId)) {
            if (pendingDenials.containsKey(userId)) {
                handleDenyApplication(pendingDenials.remove(userId), text);
                return;
            }
            plugin.getAdminPanel().handleAdminMessage(message);
            return;
        }

        if ("/start".equals(text)) {
            handleStartCommand(userId);
        } else if (userQuestionState.containsKey(userId)) {
            processApplicationAnswer(userId, text, message.from());
        } else if (contactingAdmin.contains(userId)) {
            forwardMessageToAdmin(message);
        } else {
            handleStartCommand(userId);
        }
    }

    private void handleStartCommand(long userId) {
        ApplicationManager appManager = plugin.getApplicationManager();
        if (appManager.isRegistered(userId)) {
            ReplyKeyboardMarkup keyboard = new ReplyKeyboardMarkup(
                    new String[]{plugin.getConfigManager().getContactAdminButton()}
            ).resizeKeyboard(true);
            bot.execute(new SendMessage(userId, plugin.getConfigManager().getAlreadyRegisteredMessage()).replyMarkup(keyboard));
        } else if (appManager.isOnCooldown(userId)) {
            long remainingMillis = appManager.getCooldown(userId) - System.currentTimeMillis();
            long remainingDays = TimeUnit.MILLISECONDS.toDays(remainingMillis);
            bot.execute(new SendMessage(userId, plugin.getConfigManager().getRetryLaterMessage().replace("%days%", String.valueOf(remainingDays + 1))));
        } else {
            ReplyKeyboardMarkup keyboard = new ReplyKeyboardMarkup(
                    new String[]{plugin.getConfigManager().getApplyButton()}
            ).resizeKeyboard(true);
            bot.execute(new SendMessage(userId, plugin.getConfigManager().getNotRegisteredMessage()).replyMarkup(keyboard));
        }
    }

    private void processApplicationAnswer(long userId, String answer, User user) {
        userAnswers.computeIfAbsent(userId, k -> new ArrayList<>()).add(answer);
        int nextQuestionIndex = userQuestionState.get(userId);
        List<String> questions = plugin.getConfigManager().getQuestions();

        if (nextQuestionIndex < questions.size()) {
            bot.execute(new SendMessage(userId, questions.get(nextQuestionIndex)));
            userQuestionState.put(userId, nextQuestionIndex + 1);
        } else {
            userQuestionState.remove(userId);
            String applicationId = plugin.getApplicationManager().createApplication(userId, user.username(), userAnswers.remove(userId));
            sendApplicationToAdmin(applicationId, user, userAnswers.get(userId));
            bot.execute(new SendMessage(userId, plugin.getConfigManager().getApplicationSentMessage()));
        }
    }

    private void sendApplicationToAdmin(String applicationId, User user, List<String> answers) {
        StringBuilder applicationText = new StringBuilder("Новая заявка от @")
                .append(user.username()).append(" (ID: ").append(user.id()).append(")\n\n");
        List<String> questions = plugin.getConfigManager().getQuestions();
        for (int i = 0; i < questions.size(); i++) {
            applicationText.append(questions.get(i)).append("\nОтвет: ").append(answers.get(i)).append("\n\n");
        }

        InlineKeyboardMarkup inlineKeyboard = new InlineKeyboardMarkup(
                new InlineKeyboardButton("✅ Принять").callbackData("accept:" + applicationId),
                new InlineKeyboardButton("❌ Отклонить").callbackData("deny:" + applicationId)
        );
        bot.execute(new SendMessage(plugin.getAdminPanel().getMainAdminId(), applicationText.toString()).replyMarkup(inlineKeyboard));
    }

    private void handleAcceptApplication(String applicationId) {
        Map<String, Object> appData = (Map<String, Object>) plugin.getApplicationManager().getPendingApplications().get(applicationId);
        if (appData == null) return;

        long userId = (long) appData.get("userId");
        String minecraftNick = ((List<String>) appData.get("answers")).get(0);

        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "whitelist add " + minecraftNick));

        plugin.getApplicationManager().setRegistered(userId, true);
        plugin.getApplicationManager().removeApplication(applicationId);
        bot.execute(new SendMessage(userId, plugin.getConfigManager().getAcceptedMessage()));
    }

    private void handleDenyApplication(String applicationId, String reason) {
        Map<String, Object> appData = (Map<String, Object>) plugin.getApplicationManager().getPendingApplications().get(applicationId);
        if (appData == null) return;

        long userId = (long) appData.get("userId");

        plugin.getApplicationManager().setCooldown(userId);
        plugin.getApplicationManager().removeApplication(applicationId);

        String denialMessage = plugin.getConfigManager().getDeniedMessage().replace("%reason%", reason);
        bot.execute(new SendMessage(userId, denialMessage));
    }

    private void forwardMessageToAdmin(Message message) {
        long userId = message.from().id();
        contactingAdmin.remove(userId);
        String header = "📨 Сообщение от @" + message.from().username() + " (ID: " + userId + "):";
        bot.execute(new SendMessage(plugin.getAdminPanel().getMainAdminId(), header));
        bot.execute(new ForwardMessage(plugin.getAdminPanel().getMainAdminId(), userId, message.messageId()));
    }

    public void sendMessage(long chatId, String text) {
        bot.execute(new SendMessage(chatId, text));
    }

    public void sendMessage(long chatId, String text, InlineKeyboardMarkup keyboard) {
        bot.execute(new SendMessage(chatId, text).replyMarkup(keyboard));
    }

    public void sendDocument(long chatId, java.io.File document) {
        bot.execute(new com.pengrad.telegrambot.request.SendDocument(chatId, document));
    }

    public void shutdown() {
        bot.removeGetUpdatesListener();
    }
}
