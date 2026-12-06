package service.impl;

import lombok.extern.slf4j.Slf4j;
import service.NotificationService;

@Slf4j
public class SmsNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String email, String phone) {
        log.info("SMS | recipient={} | status=sent | text={}", mask(phone), message);
    }

    private String mask(String phone) {
        if (phone == null || phone.length() < 4) return "***";
        return "***" + phone.substring(phone.length() - 4);
    }
}
