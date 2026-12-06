package billing;

import exception.DuplicateSubscriptionException;
import exception.InvalidEmailException;
import exception.PaymentAlreadyProcessedException;
import exception.SubscriptionNotFoundException;
import model.Subscription;
import model.UserSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repository.SubscriptionRepository;
import service.NotificationService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BillingTest {
    private Billing billing;
    private List<String> notifications;

    @BeforeEach void setUp() {
        notifications = new ArrayList<>();
        NotificationService notifier = (message, email, phone) -> { notifications.add(email + ":" + message); notifications.add(phone + ":" + message); };
        SubscriptionRepository repository = new SubscriptionRepository("jdbc:h2:mem:billing_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        repository.initDatabase();
        billing = new Billing(notifier, repository);
    }

    @Test void registerAndPaySendsNotificationsToEmailAndPhone() throws Exception {
        billing.registerSubscription("ivan@example.com", new UserSubscription("Иван", "+79990000001", 2000, "STANDARD"));
        billing.processPaymentByEmail("ivan@example.com");
        assertEquals(2, notifications.size());
        assertTrue(notifications.get(0).contains("ivan@example.com"));
        assertTrue(notifications.get(1).contains("+79990000001"));
    }
    @Test void unknownEmailThrowsNotFound() {
        assertThrows(SubscriptionNotFoundException.class, () -> billing.processPaymentByEmail("missing@example.com"));
    }
    @Test void invalidEmailIsRejected() {
        assertThrows(InvalidEmailException.class, () -> billing.registerSubscription("bad", new UserSubscription("Иван", "+79990000001", 1000, "VIP")));
    }
    @Test void duplicateEmailIsRejected() {
        billing.registerSubscription("same@example.com", new UserSubscription("Иван", "+79990000001", 1000, "VIP"));
        assertThrows(DuplicateSubscriptionException.class, () -> billing.registerSubscription("same@example.com", new UserSubscription("Пётр", "+79990000002", 1200, "FAN")));
    }
    @Test void streamAnalyticsReadFromRepository() {
        billing.registerSubscription("a@example.com", new UserSubscription("А", "+79990000001", 1000, "STANDARD"));
        billing.registerSubscription("b@example.com", new UserSubscription("Б", "+79990000002", 3000, "VIP"));
        assertEquals(1, billing.findVipClients(2000).size());
        assertEquals(6400.0, billing.calculateTotalRevenue(), 0.001);
        assertEquals(1, billing.countByPlan("VIP"));
    }
}
