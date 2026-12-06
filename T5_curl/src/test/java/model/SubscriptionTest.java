package model;

import exception.InvalidPromoCodeException;
import exception.InvalidSubscriptionException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubscriptionTest {
    @Test void calculatesPriceWithPlanOptionsAndPromo() {
        UserSubscription ticket = new UserSubscription("Анна", "+79990000001", 2000, "VIP", Subscription.CONCERT_NAME, new PromoCode(PromoCode.OFFICIAL_CODE, 10));
        ticket.addOption(new Option("Мерч", 500)); ticket.addOption(new Option("Ранний вход", 300));
        assertEquals(3960.0, ticket.calculateBillingPrice(), 0.001);
    }
    @Test void negativeTicketPriceThrowsException() {
        assertThrows(InvalidSubscriptionException.class, () -> new UserSubscription("Анна", "+79990000001", -100, "STANDARD"));
    }
    @Test void wrongPromoCodeThrowsException() {
        assertThrows(InvalidPromoCodeException.class, () -> new PromoCode("WRONG", 10).apply(1000));
    }
}
