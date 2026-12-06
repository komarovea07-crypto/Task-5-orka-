package service.impl;

import lombok.extern.slf4j.Slf4j;
import service.NotificationService;

@Slf4j
public class EmailNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String email, String phone) {
        log.info("EMAIL | recipient={} | status=sent | text={}", mask(email), message);
    }

    private String mask(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        return (local.isEmpty() ? "***" : local.substring(0, 1) + "***") + email.substring(at);
    }
}
