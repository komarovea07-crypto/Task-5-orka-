package billing;

import exception.DuplicateSubscriptionException;
import exception.InvalidEmailException;
import exception.PaymentAlreadyProcessedException;
import exception.SubscriptionNotFoundException;
import lombok.RequiredArgsConstructor;
import model.Subscription;
import repository.SubscriptionRepository;
import service.NotificationService;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public class Billing {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private final NotificationService notificationService;
    private final SubscriptionRepository repository;

    public void registerSubscription(String email, Subscription subscription) {
        validateEmail(email);
        if (subscription == null) throw new IllegalArgumentException("Билет не может быть null");
        if (repository.findByEmail(email).isPresent()) throw new DuplicateSubscriptionException("Покупатель с email " + email + " уже зарегистрирован");
        repository.save(email, subscription);
    }

    public double processPaymentByEmail(String email) throws SubscriptionNotFoundException {
        validateEmail(email);
        Subscription subscription = repository.findByEmail(email)
                .orElseThrow(() -> new SubscriptionNotFoundException("Покупатель с email " + email + " не найден в базе данных"));
        double amount = subscription.calculateBillingPrice();
        if (!repository.markAsPaid(email)) {
            throw new PaymentAlreadyProcessedException("Заказ для " + email + " уже оплачен. Повторная оплата запрещена.");
        }
        String message = String.format("Билет на концерт %s категории %s оплачен. Сумма: %.2f руб.",
                subscription.getConcertName(), subscription.getPlanName(), amount);
        notificationService.sendNotification(message, email, subscription.getPhone());
        return amount;
    }

    private void validateEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) throw new InvalidEmailException("Некорректный формат email: " + email);
    }

    public List<Subscription> findVipClients(double minAmount) {
        return repository.findAll().stream().filter(s -> s.getPlanName().equalsIgnoreCase("VIP"))
                .filter(s -> s.calculateBillingPrice() > minAmount).toList();
    }
    public double calculateTotalRevenue() {
        return Math.round(repository.findAll().stream().mapToDouble(Subscription::calculateBillingPrice).sum() * 100.0) / 100.0;
    }
    public long countByPlan(String planName) {
        return repository.findAll().stream().filter(s -> s.getPlanName().equalsIgnoreCase(planName)).count();
    }
    public Map<String, List<Subscription>> groupSubscriptionsByPlan() {
        return repository.findAll().stream().collect(Collectors.groupingBy(Subscription::getPlanName));
    }
    public long getTotalSubscriptionsCount() { return repository.count(); }
    public List<Subscription> findAll() { return repository.findAll(); }
    public List<Subscription> getAllSubscriptions() { return repository.findAll(); }
    public boolean isPaid(String email) { return repository.isPaid(email); }
    public List<String> findAllEmails() { return repository.findAllEmails(); }
}
