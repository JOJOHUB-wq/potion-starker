package ua.atherium.telegramlink.model;

import java.util.ArrayList;
import java.util.List;

public class User {
    private final long chatId;
    private String state;
    private final List<String> applicationAnswers;
    private int currentQuestionIndex;
    private long targetUser;

    public User(long chatId) {
        this.chatId = chatId;
        this.state = "NONE";
        this.applicationAnswers = new ArrayList<>();
        this.currentQuestionIndex = 0;
    }

    public long getChatId() {
        return chatId;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public List<String> getApplicationAnswers() {
        return applicationAnswers;
    }

    public int getCurrentQuestionIndex() {
        return currentQuestionIndex;
    }

    public void setCurrentQuestionIndex(int currentQuestionIndex) {
        this.currentQuestionIndex = currentQuestionIndex;
    }

    public long getTargetUser() {
        return targetUser;
    }

    public void setTargetUser(long targetUser) {
        this.targetUser = targetUser;
    }
}
