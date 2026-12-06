package model;

import exception.InvalidSubscriptionException;

/** Проверяет российский номер: +7 и десять цифр либо 8 и десять цифр. */
public final class PhoneValidator {
    private PhoneValidator() {}

    public static String normalize(String phone) {
        if (phone == null) {
            throw new InvalidSubscriptionException("Номер телефона обязателен.");
        }
        String normalized = phone.replaceAll("[\\s()\\-]", "");
        if (!normalized.matches("(?:\\+7|8)\\d{10}")) {
            throw new InvalidSubscriptionException(
                    "Некорректный номер телефона. Используйте +7 и 10 цифр или 8 и 10 цифр.");
        }
        return normalized;
    }
}
