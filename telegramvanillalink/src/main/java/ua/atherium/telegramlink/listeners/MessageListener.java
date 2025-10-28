package ua.atherium.telegramlink.listeners;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.Message;
import ua.atherium.telegramlink.TelegramBotManager;
import ua.atherium.telegramlink.TelegramVanillaLink;
import ua.atherium.telegramlink.data.UserManager;
import ua.atherium.telegramlink.model.User;

import java.util.List;

public class MessageListener {
    private final TelegramVanillaLink plugin;
    private final TelegramBot bot;
    private final TelegramBotManager botManager;
    private final UserManager userManager;

    public MessageListener(TelegramVanillaLink plugin, TelegramBot bot, TelegramBotManager botManager, UserManager userManager) {
        this.plugin = plugin;
        this.bot = bot;
        this.botManager = botManager;
        this.userManager = userManager;
    }

    public void onTextMessage(Message message) {
        long chatId = message.chat().id();
        String text = message.text();
        User user = userManager.getUser(chatId);

        if ("APPLICATION".equals(user.getState())) {
            user.getApplicationAnswers().add(text);
            user.setCurrentQuestionIndex(user.getCurrentQuestionIndex() + 1);
            askNextQuestion(user);
        } else if ("AWAITING_DENIAL_REASON".equals(user.getState())) {
            long targetChatId = user.getTargetUser();
            String reason = text;
            String denialMessage = plugin.getConfig().getString("settings.messages.denied").replace("%reason%", reason);
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(targetChatId, denialMessage));

            int retryDays = plugin.getConfig().getInt("settings.application_questions.retry_days");
            if (retryDays > 0) {
                long cooldownEnd = System.currentTimeMillis() + (long) retryDays * 24 * 60 * 60 * 1000;
                plugin.getCooldownManager().setCooldown(targetChatId, cooldownEnd);
                String retryMessage = plugin.getConfig().getString("settings.messages.retry_later").replace("%days%", String.valueOf(retryDays));
                bot.execute(new com.pengrad.telegrambot.request.SendMessage(targetChatId, retryMessage));
            }

            user.setState("NONE");
            user.setTargetUser(0);
        } else if ("CONSOLE".equals(user.getState())) {
            if ("/exit".equals(text)) {
                user.setState("NONE");
                bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Вы вышли из режима консоли."));
            } else {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), text);
                });
            }
        } else if ("CONTACT_ADMIN".equals(user.getState())) {
            if ("/exit".equals(text)) {
                user.setState("NONE");
                bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Вы вышли из режима связи с администрацией."));
            } else {
                int messageId = message.messageId();
                for (long adminId : botManager.getAdminIds()) {
                    bot.execute(new com.pengrad.telegrambot.request.ForwardMessage(adminId, chatId, messageId));
                }
            }
        }
    }

    private void askNextQuestion(User user) {
        List<String> questions = plugin.getConfig().getStringList("settings.application_questions.questions");
        if (user.getCurrentQuestionIndex() < questions.size()) {
            String question = questions.get(user.getCurrentQuestionIndex());
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(user.getChatId(), question));
        } else {
            user.setState("NONE");
            sendApplicationToAdmins(user);
            String message = plugin.getConfig().getString("settings.messages.application_sent");
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(user.getChatId(), message));
            userManager.removeUser(user.getChatId());
        }
    }

    private void sendApplicationToAdmins(User user) {
        StringBuilder applicationText = new StringBuilder();
        applicationText.append("Новая заявка от @").append(user.getChatId()).append("\n\n");
        List<String> questions = plugin.getConfig().getStringList("settings.application_questions.questions");
        for (int i = 0; i < questions.size(); i++) {
            applicationText.append(questions.get(i)).append("\n");
            applicationText.append(user.getApplicationAnswers().get(i)).append("\n\n");
        }

        com.pengrad.telegrambot.model.request.InlineKeyboardMarkup inlineKeyboard = new com.pengrad.telegrambot.model.request.InlineKeyboardMarkup(
                new com.pengrad.telegrambot.model.request.InlineKeyboardButton("✅ Принять").callbackData("accept_application:" + user.getChatId()),
                new com.pengrad.telegrambot.model.request.InlineKeyboardButton("❌ Отклонить").callbackData("deny_application:" + user.getChatId()));

        for (long adminId : botManager.getAdminIds()) {
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(adminId, applicationText.toString()).replyMarkup(inlineKeyboard));
        }
    }
}
