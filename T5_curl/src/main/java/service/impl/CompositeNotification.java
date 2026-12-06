package service.impl;

import service.NotificationService;
import java.util.List;

/** Отправляет одно уведомление через несколько независимых каналов. */
public class CompositeNotification implements NotificationService {
    private final List<NotificationService> channels;
    public CompositeNotification(List<NotificationService> channels) { this.channels = List.copyOf(channels); }
    @Override public void sendNotification(String message, String email, String phone) {
        channels.forEach(channel -> channel.sendNotification(message, email, phone));
    }
}
