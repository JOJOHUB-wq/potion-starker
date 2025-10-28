package ua.atherium.telegramlink.data;

import ua.atherium.telegramlink.model.User;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UserManager {
    private final Map<Long, User> userState = new ConcurrentHashMap<>();

    public User getUser(long chatId) {
        return userState.computeIfAbsent(chatId, User::new);
    }

    public void removeUser(long chatId) {
        userState.remove(chatId);
    }

    public java.util.Collection<User> getUsers() {
        return userState.values();
    }
}
