package ua.atherium.telegramlink.listeners;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.CallbackQuery;
import ua.atherium.telegramlink.TelegramBotManager;
import ua.atherium.telegramlink.TelegramVanillaLink;
import ua.atherium.telegramlink.data.UserManager;
import ua.atherium.telegramlink.model.User;

import java.util.List;

public class CallbackQueryListener {
    private final TelegramVanillaLink plugin;
    private final TelegramBot bot;
    private final TelegramBotManager botManager;
    private final UserManager userManager;


    public CallbackQueryListener(TelegramVanillaLink plugin, TelegramBot bot, TelegramBotManager botManager, UserManager userManager) {
        this.plugin = plugin;
        this.bot = bot;
        this.botManager = botManager;
        this.userManager = userManager;
    }

    public void onCallbackQuery(CallbackQuery callbackQuery) {
        long chatId = callbackQuery.from().id();
        String data = callbackQuery.data();
        User user = userManager.getUser(chatId);

        if ("apply".equals(data)) {
            long cooldownEnd = plugin.getCooldownManager().getCooldown(chatId);
            if (cooldownEnd > System.currentTimeMillis()) {
                long remainingTime = cooldownEnd - System.currentTimeMillis();
                int remainingDays = (int) (remainingTime / (1000 * 60 * 60 * 24));
                String message = plugin.getConfig().getString("settings.messages.retry_later").replace("%days%", String.valueOf(remainingDays));
                bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, message));
                return;
            }
            user.setState("APPLICATION");
            user.setCurrentQuestionIndex(0);
            askNextQuestion(user);
        } else if ("contact_admin".equals(data)) {
            user.setState("CONTACT_ADMIN");
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Вы вошли в режим связи с администрацией. Напишите свое сообщение, и оно будет переслано всем администраторам."));
        } else if (data.startsWith("accept_application:")) {
            long targetChatId = Long.parseLong(data.split(":")[1]);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "whitelist add " + userManager.getUser(targetChatId).getApplicationAnswers().get(0));
            });
            String message = plugin.getConfig().getString("settings.messages.accepted");
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(targetChatId, message));
        } else if (data.startsWith("deny_application:")) {
            long targetChatId = Long.parseLong(data.split(":")[1]);
            user.setState("AWAITING_DENIAL_REASON");
            user.setTargetUser(targetChatId);
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Пожалуйста, укажите причину отказа."));
        } else if (botManager.isAdmin(chatId)) {
            handleAdminCommands(chatId, data);
        }
    }

    private void handleAdminCommands(long chatId, String data) {
        if ("restart_server".equals(data)) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().shutdown();
            });
        } else if ("maintenance".equals(data)) {
            plugin.getServer().setWhitelist(!plugin.getServer().hasWhitelist());
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Режим тех. работ " + (plugin.getServer().hasWhitelist() ? "включен" : "отключен")));
        } else if ("get_log".equals(data)) {
            java.io.File logFile = new java.io.File("logs/latest.log");
            if (logFile.exists()) {
                bot.execute(new com.pengrad.telegrambot.request.SendDocument(chatId, logFile));
            } else {
                bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Файл логов не найден."));
            }
        } else if ("download_build".equals(data)) {
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Начинаю архивацию сервера..."));
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    java.io.File serverFolder = new java.io.File(".");
                    java.io.File zipFile = new java.io.File(plugin.getDataFolder(), "server.zip");
                    if (zipFile.exists()) {
                        zipFile.delete();
                    }
                    zipFolder(serverFolder.getAbsolutePath(), zipFile.getAbsolutePath());
                    bot.execute(new com.pengrad.telegrambot.request.SendDocument(chatId, zipFile));
                } catch (Exception e) {
                    bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Произошла ошибка при архивации сервера."));
                    e.printStackTrace();
                }
            });
        } else if ("console".equals(data)) {
            userManager.getUser(chatId).setState("CONSOLE");
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Вы вошли в режим консоли. Для выхода напишите /exit"));
        } else if ("applications".equals(data)) {
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(chatId, "Список заявок пока не реализован."));
        }
    }

    private void zipFolder(String sourceFolder, String destinationFile) throws java.io.IOException {
        java.io.FileOutputStream fos = new java.io.FileOutputStream(destinationFile);
        java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(fos);
        java.io.File folder = new java.io.File(sourceFolder);
        addFolderToZip(folder, folder.getName(), zos);
        zos.close();
        fos.close();
    }

    private void addFolderToZip(java.io.File folder, String parentFolder, java.util.zip.ZipOutputStream zos) throws java.io.IOException {
        for (java.io.File file : folder.listFiles()) {
            if (file.isDirectory()) {
                addFolderToZip(file, parentFolder + "/" + file.getName(), zos);
                continue;
            }
            java.io.FileInputStream fis = new java.io.FileInputStream(file);
            java.util.zip.ZipEntry zipEntry = new java.util.zip.ZipEntry(parentFolder + "/" + file.getName());
            zos.putNextEntry(zipEntry);
            byte[] bytes = new byte[1024];
            int length;
            while ((length = fis.read(bytes)) >= 0) {
                zos.write(bytes, 0, length);
            }
            fis.close();
        }
    }

    private void askNextQuestion(User user) {
        List<String> questions = plugin.getConfig().getStringList("settings.application_questions.questions");
        if (user.getCurrentQuestionIndex() < questions.size()) {
            String question = questions.get(user.getCurrentQuestionIndex());
            bot.execute(new com.pengrad.telegrambot.request.SendMessage(user.getChatId(), question));
        } else {
            // All questions answered
        }
    }
}
