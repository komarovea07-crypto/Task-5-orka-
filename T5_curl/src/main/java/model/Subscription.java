package model;

import exception.InvalidSubscriptionException;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Getter
@ToString
@EqualsAndHashCode
public abstract class Subscription {
    public static final String CONCERT_NAME = "5ORKA";
    private final String ownerName;
    private final String phone;
    private final double basePrice;
    private final String planName;
    private final String concertName;
    private final List<Option> options = new ArrayList<>();
    private final PromoCode appliedPromo;

    protected Subscription(String ownerName, String phone, double basePrice, String planName,
                           String concertName, PromoCode appliedPromo) {
        if (ownerName == null || ownerName.isBlank()) throw new InvalidSubscriptionException("Имя покупателя не должно быть пустым");
        String validatedPhone = PhoneValidator.normalize(phone);
        if (!Double.isFinite(basePrice) || basePrice <= 0) throw new InvalidSubscriptionException("Стоимость билета должна быть положительной");
        if (planName == null || planName.isBlank()) throw new InvalidSubscriptionException("Категория билета не должна быть пустой");
        if (concertName == null || concertName.isBlank()) throw new InvalidSubscriptionException("Название концерта не должно быть пустым");
        this.ownerName = ownerName;
        this.phone = validatedPhone;
        this.basePrice = basePrice;
        this.planName = planName.toUpperCase();
        this.concertName = concertName;
        if (appliedPromo != null) appliedPromo.validate();
        this.appliedPromo = appliedPromo;
    }

    public void addOption(Option option) {
        if (option == null) throw new IllegalArgumentException("Дополнительная услуга не может быть null");
        options.add(option);
    }

    public abstract String getSubscriptionType();
    protected abstract double getLicenseMultiplier();

    public double calculateBillingPrice() {
        double planMultiplier = switch (planName) {
            case "BASIC" -> 0.8;
            case "STANDARD" -> 1.0;
            case "PREMIUM" -> 1.8;
            case "FAN" -> 1.35;
            case "VIP" -> 1.8;
            default -> throw new InvalidSubscriptionException(
                    "Неизвестная категория билета: " + planName);
        };
        double optionsTotal = options.stream().mapToDouble(Option::getPrice).sum();
        double total = (basePrice * planMultiplier * getLicenseMultiplier()) + optionsTotal;
        if (appliedPromo != null) total = appliedPromo.apply(total);
        return Math.round(total * 100.0) / 100.0;
    }
}
