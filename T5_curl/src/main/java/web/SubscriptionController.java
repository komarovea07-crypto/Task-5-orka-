package web;

import billing.Billing;
import exception.InvalidSubscriptionException;
import model.CorporateSubscription;
import model.Option;
import model.Subscription;
import model.UserSubscription;
import web.dto.CreateSubscriptionRequest;
import web.dto.PaymentRequest;

import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** REST-контроллер. Работает только через сервис Billing, не обращаясь к JDBC напрямую. */
public class SubscriptionController {
    private final Billing billing;
    private final ExecutorService executor = Executors.newFixedThreadPool(
            Math.max(2, Runtime.getRuntime().availableProcessors() / 2));

    public SubscriptionController(Billing billing) {
        this.billing = billing;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/subscriptions", ctx ->
                async(ctx, () -> billing.getAllSubscriptions(), 200));

        app.get("/api/subscriptions/vip", ctx -> async(ctx, () -> {
            String minParam = ctx.queryParam("min");
            double min = minParam == null || minParam.isBlank() ? 1000.0 : Double.parseDouble(minParam);
            if (!Double.isFinite(min) || min < 0) {
                throw new IllegalArgumentException("Параметр min должен быть неотрицательным числом.");
            }
            return billing.findVipClients(min);
        }, 200));

        app.post("/api/subscriptions", ctx -> {
            CreateSubscriptionRequest request;
            try {
                request = ctx.bodyAsClass(CreateSubscriptionRequest.class);
            } catch (Exception e) {
                ctx.status(400).json(Map.of("error", "Некорректный JSON запроса на регистрацию."));
                return;
            }
            async(ctx, () -> {
                Subscription subscription = createSubscription(request);
                billing.registerSubscription(request.getEmail(), subscription);
                return Map.of(
                        "message", "Подписка успешно зарегистрирована.",
                        "email", request.getEmail(),
                        "type", subscription.getSubscriptionType()
                );
            }, 201);
        });

        app.post("/api/billing/pay", ctx -> {
            PaymentRequest request;
            try {
                request = ctx.bodyAsClass(PaymentRequest.class);
            } catch (Exception e) {
                ctx.status(400).json(Map.of("error", "Некорректный JSON запроса на оплату."));
                return;
            }
            async(ctx, () -> {
                String email = request.getEmail();
                if (email == null || email.isBlank()) {
                    throw new IllegalArgumentException("Поле email обязательно.");
                }
                // Сумма вычисляется по Email; саму оплату выполняет Billing.
                double amount = billing.processPaymentByEmail(email);
                return Map.of(
                        "message", "Оплата успешно проведена. Уведомления отправлены.",
                        "email", email,
                        "amount", amount,
                        "currency", "RUB"
                );
            }, 200);
        });
    }

    private Subscription createSubscription(CreateSubscriptionRequest request) {
        if (request == null) throw new IllegalArgumentException("Тело запроса обязательно.");
        String type = request.getType();
        if (type == null) throw new InvalidSubscriptionException("Поле type обязательно: USER или CORPORATE.");
        Subscription subscription = switch (type.trim().toUpperCase()) {
            case "USER" -> new UserSubscription(request.getOwnerName(), request.getPhone(),
                    request.getBasePrice(), request.getPlanName());
            case "CORPORATE" -> new CorporateSubscription(request.getOwnerName(), request.getPhone(),
                    request.getBasePrice(), request.getPlanName(), request.getLicensesCount());
            default -> throw new InvalidSubscriptionException("Неизвестный тип подписки: " + type);
        };
        if (request.getOptions() != null) {
            for (Option option : request.getOptions()) {
                if (option == null) throw new InvalidSubscriptionException("Опция не может быть пустой.");
                // Повторная проверка важна: Jackson создает Option через пустой конструктор и сеттеры.
                subscription.addOption(new Option(option.getName(), option.getPrice()));
            }
        }
        return subscription;
    }

    private <T> void async(Context ctx, CheckedSupplier<T> action, int successStatus) {
        ctx.future(() -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return action.get();
                    } catch (Exception e) {
                        // Передаем checked-исключения в общий обработчик HTTP-ошибок ниже.
                        throw new CompletionException(e);
                    }
                }, executor)
                .thenAccept(result -> ctx.status(successStatus).json(result))
                .exceptionally(error -> {
                    Throwable cause = error;
                    while (cause.getCause() != null) cause = cause.getCause();
                    int status = cause instanceof exception.SubscriptionNotFoundException ? 404
                            : (cause instanceof IllegalArgumentException
                            || cause instanceof exception.InvalidSubscriptionException
                            || cause instanceof exception.InvalidEmailException
                            || cause instanceof exception.DuplicateSubscriptionException
                            || cause instanceof exception.PaymentAlreadyProcessedException) ? 400 : 500;
                    String message = status == 500 || cause.getMessage() == null
                            ? "Внутренняя ошибка сервера." : cause.getMessage();
                    ctx.status(status).json(Map.of("error", message));
                    return null;
                }));
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }

    public void shutdown() {
        executor.shutdown();
    }
}
