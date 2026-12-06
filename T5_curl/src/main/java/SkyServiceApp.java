import billing.Billing;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.SubscriptionRepository;
import service.NotificationService;
import service.impl.CompositeNotification;
import service.impl.EmailNotification;
import service.impl.SmsNotification;
import ui.MainController;

import java.util.List;

//течка входа JavaFX-приложения для администрирования продаж билетов 5ORKA.
public class SkyServiceApp extends Application {
    private SubscriptionRepository repository;

    @Override
    public void start(Stage stage) throws Exception {
        repository = new SubscriptionRepository();
        repository.initDatabase();

        NotificationService notifications = new CompositeNotification(
                List.of(new EmailNotification(), new SmsNotification()));
        Billing billing = new Billing(notifications, repository);

        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/main_view.fxml"));
        Scene scene = new Scene(loader.load(), 1180, 780);
        MainController controller = loader.getController();
        controller.setBilling(billing);

        stage.setTitle("5ORKA — панель администратора концерта");
        stage.setMinWidth(980);
        stage.setMinHeight(680);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
