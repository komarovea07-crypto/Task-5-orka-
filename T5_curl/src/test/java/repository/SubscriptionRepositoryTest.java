package repository;

import model.Option;
import model.PromoCode;
import model.Subscription;
import model.UserSubscription;
import model.CorporateSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SubscriptionRepositoryTest {
    private SubscriptionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new SubscriptionRepository("jdbc:h2:mem:concert_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        repository.initDatabase();
    }

    @Test
    void saveAndLoadRestoresUserSubscriptionOptionsPromoAndPrice() {
        UserSubscription original = new UserSubscription("Анна", "+79990000001", 2000, "VIP",
                Subscription.CONCERT_NAME, new PromoCode(PromoCode.OFFICIAL_CODE, 15));
        original.addOption(new Option("Мерч", 500));
        original.addOption(new Option("Ранний вход", 300));
        double expectedPrice = original.calculateBillingPrice();

        repository.save("anna@example.com", original);
        Subscription loaded = repository.findByEmail("anna@example.com").orElseThrow();

        assertInstanceOf(UserSubscription.class, loaded);
        assertEquals("+79990000001", loaded.getPhone());
        assertEquals(2, loaded.getOptions().size());
        assertEquals(expectedPrice, loaded.calculateBillingPrice(), 0.001);
    }

    @Test
    void saveAndLoadRestoresCorporateSubscriptionAndLicenseCount() {
        CorporateSubscription original = new CorporateSubscription("Компания", "+79990000002", 1000,
                "STANDARD", Subscription.CONCERT_NAME, 4, null);
        repository.save("company@example.com", original);
        Subscription loaded = repository.findByEmail("company@example.com").orElseThrow();
        assertInstanceOf(CorporateSubscription.class, loaded);
        assertEquals(4, ((CorporateSubscription) loaded).getLicensesCount());
        assertEquals(original.calculateBillingPrice(), loaded.calculateBillingPrice(), 0.001);
    }

    @Test
    void paymentStatusIsFalseUntilPaidAndCanBeChangedOnlyOnce() {
        repository.save("paid@example.com",
                new UserSubscription("Покупатель", "+79990000005", 1500, "STANDARD"));
        assertFalse(repository.isPaid("paid@example.com"));
        assertTrue(repository.markAsPaid("paid@example.com"));
        assertTrue(repository.isPaid("paid@example.com"));
        assertFalse(repository.markAsPaid("paid@example.com"));
    }

    @Test
    void missingEmailReturnsEmptyOptional() {
        assertTrue(repository.findByEmail("absent@example.com").isEmpty());
    }

    @Test
    void findAllReturnsSavedRecords() {
        repository.save("one@example.com", new UserSubscription("Один", "+79990000003", 1000, "FAN"));
        repository.save("two@example.com", new UserSubscription("Два", "+79990000004", 1200, "VIP"));
        assertEquals(2, repository.findAll().size());
        assertEquals(2, repository.count());
    }
}
