package web;

import billing.Billing;
import exception.DataAccessException;
import exception.InvalidSubscriptionException;
import exception.InvalidEmailException;
import exception.DuplicateSubscriptionException;
import exception.PaymentAlreadyProcessedException;
import exception.SubscriptionNotFoundException;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import repository.SubscriptionRepository;
import service.NotificationService;
import service.impl.CompositeNotification;
import service.impl.EmailNotification;
import service.impl.SmsNotification;

import java.util.List;
import java.util.Map;

/** Точка входа REST-сервера лабораторной работы №5. */
public class SkyServiceWebApp {
    private static final Logger log = LoggerFactory.getLogger(SkyServiceWebApp.class);
    private static final int PORT = 8080;

    public static void main(String[] args) {
        SubscriptionRepository repository = new SubscriptionRepository();
        repository.initDatabase();

        NotificationService notifications = new CompositeNotification(
                List.of(new EmailNotification(), new SmsNotification()));
        Billing billing = new Billing(notifications, repository);

        Javalin app = Javalin.create(config -> config.jsonMapper(new JavalinJackson()));
        configureExceptionMapping(app);

        SubscriptionController controller = new SubscriptionController(billing);
        controller.registerRoutes(app);
        app.start(PORT);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            controller.shutdown();
            app.stop();
            log.info("REST-сервер остановлен.");
        }));

        log.info("REST-сервер 5ORKA запущен: http://localhost:{}/", PORT);
        log.info("Доступные маршруты: GET/POST /api/subscriptions, GET /api/subscriptions/vip, POST /api/billing/pay");
    }

    private static void configureExceptionMapping(Javalin app) {
        app.exception(InvalidSubscriptionException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", safeMessage(e))));
        app.exception(IllegalArgumentException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", safeMessage(e))));
        app.exception(InvalidEmailException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", safeMessage(e))));
        app.exception(DuplicateSubscriptionException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", safeMessage(e))));
        app.exception(PaymentAlreadyProcessedException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", safeMessage(e))));
        app.exception(SubscriptionNotFoundException.class, (e, ctx) ->
                ctx.status(404).json(Map.of("error", safeMessage(e))));
        app.exception(DataAccessException.class, (e, ctx) -> {
            log.error("Ошибка доступа к базе данных", e);
            ctx.status(500).json(Map.of("error", "Внутренняя ошибка базы данных."));
        });
        app.exception(Exception.class, (e, ctx) -> {
            log.error("Необработанная ошибка HTTP-запроса", e);
            ctx.status(500).json(Map.of("error", "Внутренняя ошибка сервера."));
        });
    }

    private static String safeMessage(Exception exception) {
        return exception.getMessage() == null ? "Некорректный запрос." : exception.getMessage();
    }
}
