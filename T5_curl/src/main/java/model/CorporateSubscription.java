package model;

import exception.InvalidSubscriptionException;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class CorporateSubscription extends Subscription {
    private final int licensesCount;

    public CorporateSubscription(String ownerName, String phone, double basePrice, String planName,
                                 String concertName, int licensesCount, PromoCode promoCode) {
        super(ownerName, phone, basePrice, planName, concertName, promoCode);
        if (licensesCount < 1) throw new InvalidSubscriptionException("Количество корпоративных мест должно быть не меньше 1");
        this.licensesCount = licensesCount;
    }
    public CorporateSubscription(String ownerName, String phone, double basePrice, String planName, int licensesCount) {
        this(ownerName, phone, basePrice, planName, CONCERT_NAME, licensesCount, null);
    }
    @Override public String getSubscriptionType() { return "CORPORATE"; }
    @Override protected double getLicenseMultiplier() { return licensesCount; }
}
