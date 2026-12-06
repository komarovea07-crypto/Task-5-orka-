import billing.Billing;
import exception.DuplicateSubscriptionException;
import exception.InvalidEmailException;
import exception.InvalidPromoCodeException;
import exception.InvalidSubscriptionException;
import exception.SubscriptionNotFoundException;
import model.CorporateSubscription;
import model.Option;
import model.PromoCode;
import model.Subscription;
import model.UserSubscription;
import net.datafaker.Faker;
import repository.SubscriptionRepository;
import service.NotificationService;
import service.impl.CompositeNotification;
import service.impl.EmailNotification;
import service.impl.SmsNotification;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Main {
    private static final int GENERATED_USERS = 30;
    private static final double VIP_THRESHOLD = 2500.0;

    public static void main(String[] args) {
        SubscriptionRepository repository = new SubscriptionRepository();
        repository.initDatabase();
        NotificationService notifications = new CompositeNotification(
                List.of(new EmailNotification(), new SmsNotification()));
        Billing billing = new Billing(notifications, repository);

        System.out.println("================================================");
        System.out.println("       ПРОДАЖА БИЛЕТОВ НА КОНЦЕРТ 5ORKA");
        System.out.println("================================================");
        System.out.println("Промокод: " + PromoCode.OFFICIAL_CODE);
        System.out.println("База данных: H2 (файл ./data/5orka_concert_db)");
        repository.findAll().forEach(System.out::println);

        if (billing.getTotalSubscriptionsCount() == 0) {
            System.out.println("\nПервый запуск: создаём тестовые заказы...");
            generateTestUsers(billing, GENERATED_USERS);
        } else {
            System.out.println("\n[Persistence] Данные загружены из существующей базы H2. Генерация пропущена.");
        }

        if (repository.findByEmail("slayking.demo@example.com").isEmpty()) {
            Subscription demo = new UserSubscription("Тестовый покупатель", "+7-900-000-00-01",
                    3000.0, "VIP", Subscription.CONCERT_NAME,
                    new PromoCode(PromoCode.OFFICIAL_CODE, 15.0));
            demo.addOption(new Option("Набор мерча 5ORKA", 500.0));
            demo.addOption(new Option("Ранний вход", 300.0));
            billing.registerSubscription("slayking.demo@example.com", demo);
        }

        demonstrateChecks(billing);
        printAnalytics(billing);
        demonstrateNotifications(billing);
        System.out.println("\nПрограмма завершена. Данные останутся в файле БД после закрытия приложения.");
    }

    private static void generateTestUsers(Billing billing, int count) {
        Faker faker = new Faker(new Locale("ru"));
        Faker emailFaker = new Faker(Locale.ENGLISH);
        String[] categories = {"STANDARD", "FAN", "VIP"};
        String[] optionNames = {"Парковка", "Постер 5ORKA", "Ранний вход", "Набор мерча", "Meet & Greet"};
        for (int i = 0; i < count; i++) {
            String email = "fan" + i + "_" + emailFaker.internet().emailAddress();
            //String email = "yandex-lox"; //для проверки
            String phone = "+7" + faker.number().digits(10);
            String name = faker.name().fullName();
            String category = categories[faker.random().nextInt(categories.length)];
            double price = faker.number().randomDouble(2, 1500, 5000);
            Subscription ticket;
            if (i % 7 == 0) {
                ticket = new CorporateSubscription(name + " (корпоративный заказ)", phone, price,
                        category, Subscription.CONCERT_NAME, faker.number().numberBetween(2, 6), null);
            } else {
                PromoCode promo = i % 5 == 0 ? new PromoCode(PromoCode.OFFICIAL_CODE, 15.0) : null;
                ticket = new UserSubscription(name, phone, price, category, Subscription.CONCERT_NAME, promo);
            }
            int optionsCount = faker.number().numberBetween(0, 4);
            for (int j = 0; j < optionsCount; j++) {
                ticket.addOption(new Option(optionNames[faker.random().nextInt(optionNames.length)],
                        faker.number().randomDouble(2, 100, 1200)));
            }
            billing.registerSubscription(email, ticket);
        }
        System.out.println("Создано и сохранено пользователей: " + count);
    }

    private static void demonstrateChecks(Billing billing) {
        System.out.println("\n=== ДЕМОНСТРАЦИЯ ПРОВЕРОК ИСКЛЮЧЕНИЙ ===");
        try {
            billing.processPaymentByEmail("wrong_email");
        } catch (InvalidEmailException e) {
            System.out.println("Проверка email: " + e.getMessage());
        } catch (SubscriptionNotFoundException impossible) {
            throw new IllegalStateException(impossible);
        }
        try {
            billing.processPaymentByEmail("missing@example.com");
        } catch (SubscriptionNotFoundException e) {
            System.out.println("Проверка существования покупателя: " + e.getMessage());
        }
        try {
            new UserSubscription("Ошибочный покупатель", "+79000000000", -100, "VIP");
        } catch (InvalidSubscriptionException e) {
            System.out.println("Проверка цены: " + e.getMessage());
        }
        try {
            new PromoCode("WRONG-CODE", 10).apply(1000);
        } catch (InvalidPromoCodeException e) {
            System.out.println("Проверка промокода: " + e.getMessage());
        }
        try {
            billing.registerSubscription("slayking.demo@example.com",
                    new UserSubscription("Дубликат", "+79000000000", 1000, "STANDARD"));
        } catch (DuplicateSubscriptionException e) {
            System.out.println("Проверка повторной регистрации: " + e.getMessage());
        }
    }

    private static void printAnalytics(Billing billing) {
        System.out.println("\n=== АНАЛИТИКА ЗАКАЗОВ ИЗ H2 ЧЕРЕЗ STREAM API ===");
        System.out.println("Всего заказов: " + billing.getTotalSubscriptionsCount());
        System.out.printf("Общая сумма заказов: %.2f руб.%n", billing.calculateTotalRevenue());
        System.out.println("VIP-билетов: " + billing.countByPlan("VIP"));
        System.out.println("VIP-заказов дороже " + VIP_THRESHOLD + " руб.: "
                + billing.findVipClients(VIP_THRESHOLD).size());
        System.out.println("Распределение по категориям:");
        Map<String, List<Subscription>> grouped = billing.groupSubscriptionsByPlan();
        grouped.forEach((category, subscriptions) ->
                System.out.println("- " + category + ": " + subscriptions.size()));
        System.out.println("Первые пять VIP-заказов:");
        billing.findVipClients(VIP_THRESHOLD).stream().limit(5).forEach(s ->
                System.out.printf("- %s | %s | %.2f руб. | опций: %d%n", s.getOwnerName(),
                        s.getPlanName(), s.calculateBillingPrice(), s.getOptions().size()));
    }

    private static void demonstrateNotifications(Billing billing) {
        System.out.println("\n=== ДЕМОНСТРАЦИЯ EMAIL И SMS (ПЕРВЫЕ 3 ПОКУПАТЕЛЯ) ===");
        billing.findAllEmails().stream()
                .filter(email -> !billing.isPaid(email))
                .limit(3)
                .forEach(email -> {
                    try {
                        billing.processPaymentByEmail(email);
                    } catch (SubscriptionNotFoundException e) {
                        System.out.println("Не удалось отправить уведомления: " + e.getMessage());
                    }
                });
    }
}
