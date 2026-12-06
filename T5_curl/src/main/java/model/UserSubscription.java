package model;

import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class UserSubscription extends Subscription {
    public UserSubscription(String ownerName, String phone, double basePrice, String planName,
                            String concertName, PromoCode promoCode) {
        super(ownerName, phone, basePrice, planName, concertName, promoCode);
    }
    public UserSubscription(String ownerName, String phone, double basePrice, String planName) {
        this(ownerName, phone, basePrice, planName, CONCERT_NAME, null);
    }
    @Override public String getSubscriptionType() { return "USER"; }
    @Override protected double getLicenseMultiplier() { return 1.0; }
}
