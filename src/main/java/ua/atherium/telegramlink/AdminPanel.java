package ua.atherium.telegramlink;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.request.InlineKeyboardButton;
import com.pengrad.telegrambot.model.request.InlineKeyboardMarkup;
import com.pengrad.telegrambot.request.SendDocument;
import com.pengrad.telegrambot.request.SendMessage;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class AdminPanel {

    private final TelegramVanillaLink plugin;
    private static final long MAIN_ADMIN_ID = 699995555L; // PLACEHOLDER
    private final Set<Long> adminsInConsoleMode = new HashSet<>();


    public AdminPanel(TelegramVanillaLink plugin) {
        this.plugin = plugin;
    }

    public boolean isAdmin(long userId) {
        return userId == MAIN_ADMIN_ID;
    }

    public long getMainAdminId() {
        return MAIN_ADMIN_ID;
    }

    public void handleAdminMessage(Message message) {
        long userId = message.from().id();
        String text = message.text();

        if (adminsInConsoleMode.contains(userId)) {
            if (text.equalsIgnoreCase("/exit")) {
                adminsInConsoleMode.remove(userId);
                plugin.getTelegramBotManager().sendMessage(userId, "Выход из режима консоли.");
            } else {
                executeConsoleCommand(text);
            }
            return;
        }

        switch (text.toLowerCase()) {
            case "/admin":
                sendAdminPanel(userId);
                break;
            case "🔄 перезапустить сервер":
                restartServer();
                break;
            case "💬 консоль":
                adminsInConsoleMode.add(userId);
                plugin.getTelegramBotManager().sendMessage(userId, "Вы вошли в режим консоли. Отправьте команду или /exit для выхода.");
                break;
            case "🧱 включить/выключить тех.работы":
                toggleMaintenance();
                break;
            case "📁 скачать сборку":
                sendServerBackup(userId);
                break;
            case "🧾 получить лог":
                sendLogFile(userId);
                break;
            case "📬 заявки":
                showPendingApplications(userId);
                break;
        }
    }

    private void sendAdminPanel(long userId) {
        InlineKeyboardMarkup inlineKeyboard = new InlineKeyboardMarkup(
                new InlineKeyboardButton[]{
                        new InlineKeyboardButton("🔄 Перезапустить сервер").callbackData("admin:restart"),
                        new InlineKeyboardButton("💬 Консоль").callbackData("admin:console")
                },
                new InlineKeyboardButton[]{
                        new InlineKeyboardButton("🧱 Включить/выключить тех.работы").callbackData("admin:maintenance"),
                        new InlineKeyboardButton("📁 Скачать сборку").callbackData("admin:backup")
                },
                new InlineKeyboardButton[]{
                        new InlineKeyboardButton("🧾 Получить лог").callbackData("admin:log"),
                        new InlineKeyboardButton("📬 Заявки").callbackData("admin:apps")
                }
        );
        plugin.getTelegramBotManager().sendMessage(userId, "Админ-панель:", inlineKeyboard);
    }

    public void handleAdminCallback(String action) {
        long adminId = getMainAdminId();
        switch (action) {
            case "restart":
                restartServer();
                break;
            case "console":
                adminsInConsoleMode.add(adminId);
                plugin.getTelegramBotManager().sendMessage(adminId, "Вы вошли в режим консоли. Отправьте команду или /exit для выхода.");
                break;
            case "maintenance":
                toggleMaintenance();
                break;
            case "backup":
                sendServerBackup(adminId);
                break;
            case "log":
                sendLogFile(adminId);
                break;
            case "apps":
                showPendingApplications(adminId);
                break;
        }
    }

    private void restartServer() {
        plugin.getTelegramBotManager().sendMessage(MAIN_ADMIN_ID, "Сервер перезапускается...");
        Bukkit.getScheduler().runTask(plugin, Bukkit::shutdown);
    }

    private void executeConsoleCommand(String command) {
        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
        plugin.getTelegramBotManager().sendMessage(MAIN_ADMIN_ID, "Команда '" + command + "' выполнена.");
    }

    private void toggleMaintenance() {
        plugin.setMaintenanceMode(!plugin.isMaintenanceMode());
        String status = plugin.isMaintenanceMode() ? "включены" : "выключены";
        plugin.getTelegramBotManager().sendMessage(MAIN_ADMIN_ID, "Технические работы " + status + ".");
    }

    private void sendServerBackup(long userId) {
        plugin.getTelegramBotManager().sendMessage(userId, "Начинаю архивацию сервера. Это может занять некоторое время...");
        File backupDir = new File(plugin.getDataFolder(), "backups");
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }
        File zipFile = new File(backupDir, "server.zip");

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try (FileOutputStream fos = new FileOutputStream(zipFile);
                 ZipOutputStream zos = new ZipOutputStream(fos)) {
                Path sourcePath = Paths.get(plugin.getServer().getWorldContainer().getAbsolutePath());
                try (Stream<Path> stream = Files.walk(sourcePath)) {
                    stream.filter(path -> !path.toFile().isDirectory() && !path.toString().contains(zipFile.getName()))
                          .forEach(path -> {
                              ZipEntry zipEntry = new ZipEntry(sourcePath.relativize(path).toString());
                              try {
                                  zos.putNextEntry(zipEntry);
                                  Files.copy(path, zos);
                                  zos.closeEntry();
                              } catch (IOException e) {
                                  System.err.println("Error while adding file to zip: " + path);
                                  e.printStackTrace();
                              }
                          });
                }
                plugin.getTelegramBotManager().sendMessage(userId, "Архивация завершена. Отправляю файл...");
                plugin.getTelegramBotManager().sendDocument(userId, zipFile);

            } catch (IOException e) {
                plugin.getTelegramBotManager().sendMessage(userId, "Ошибка при создании архива.");
                e.printStackTrace();
            }
        });
    }

    private void sendLogFile(long userId) {
        File logFile = new File("logs/latest.log");
        if (logFile.exists()) {
            plugin.getTelegramBotManager().sendDocument(userId, logFile);
        } else {
            plugin.getTelegramBotManager().sendMessage(userId, "Лог-файл не найден.");
        }
    }

    private void showPendingApplications(long userId) {
        Map<String, Map<String, Object>> apps = plugin.getApplicationManager().getPendingApplications();
        if (apps.isEmpty()) {
            plugin.getTelegramBotManager().sendMessage(userId, "Нет ожидающих заявок.");
            return;
        }

        apps.forEach((appId, appData) -> {
            long appUserId = (long) appData.get("userId");
            String username = (String) appData.get("username");
            List<String> answers = (List<String>) appData.get("answers");

            StringBuilder applicationText = new StringBuilder("Заявка от @")
                    .append(username).append(" (ID: ").append(appUserId).append(")\n\n");
            List<String> questions = plugin.getConfigManager().getQuestions();
            for (int i = 0; i < questions.size(); i++) {
                applicationText.append(questions.get(i)).append("\nОтвет: ").append(answers.get(i)).append("\n\n");
            }

            InlineKeyboardMarkup inlineKeyboard = new InlineKeyboardMarkup(
                    new InlineKeyboardButton("✅ Принять").callbackData("accept:" + appId),
                    new InlineKeyboardButton("❌ Отклонить").callbackData("deny:" + appId)
            );
            plugin.getTelegramBotManager().sendMessage(userId, applicationText.toString(), inlineKeyboard);
        });
    }
}
