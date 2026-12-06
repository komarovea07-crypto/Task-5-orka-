package ui;

import billing.Billing;
import exception.DataAccessException;
import exception.DuplicateSubscriptionException;
import exception.InvalidEmailException;
import exception.InvalidSubscriptionException;
import exception.PaymentAlreadyProcessedException;
import exception.SubscriptionNotFoundException;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import model.CorporateSubscription;
import model.Option;
import model.Subscription;
import model.UserSubscription;

import java.util.ArrayList;
import java.util.List;

/** Controller слоя MVC. Не содержит SQL и самостоятельно не рассчитывает стоимость. */
public class MainController {
    @FXML private TableView<SubscriptionRow> subscriptionsTable;
    @FXML private TableColumn<SubscriptionRow, Number> indexColumn;
    @FXML private TableColumn<SubscriptionRow, String> paymentStatusColumn;
    @FXML private TableColumn<SubscriptionRow, String> emailColumn;
    @FXML private TableColumn<SubscriptionRow, String> phoneColumn;
    @FXML private TableColumn<SubscriptionRow, String> ownerColumn;
    @FXML private TableColumn<SubscriptionRow, String> typeColumn;
    @FXML private TableColumn<SubscriptionRow, String> planColumn;
    @FXML private TableColumn<SubscriptionRow, String> priceColumn;
    @FXML private TableColumn<SubscriptionRow, String> optionsColumn;

    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextField ownerField;
    @FXML private TextField priceField;
    @FXML private TextField licensesField;
    @FXML private ComboBox<String> typeCombo;
    @FXML private ComboBox<String> planCombo;
    @FXML private CheckBox ultraHdCheck;
    @FXML private CheckBox noAdsCheck;
    @FXML private CheckBox cloudCheck;
    @FXML private Button registerButton;
    @FXML private Button paymentButton;
    @FXML private Label totalCountLabel;
    @FXML private Label revenueLabel;
    @FXML private Label statusLabel;

    private final ObservableList<SubscriptionRow> rows = FXCollections.observableArrayList();
    private Billing billing;

    @FXML
    private void initialize() {
        indexColumn.setCellValueFactory(new PropertyValueFactory<>("index"));
        paymentStatusColumn.setCellValueFactory(new PropertyValueFactory<>("paymentStatus"));
        emailColumn.setCellValueFactory(new PropertyValueFactory<>("email"));
        phoneColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getSubscription().getPhone()));
        ownerColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getSubscription().getOwnerName()));
        typeColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getSubscription().getSubscriptionType().equals("USER") ? "Личная" : "Корпоративная"));
        planColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getSubscription().getPlanName()));
        priceColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                String.format("%.2f ₽", cell.getValue().getSubscription().calculateBillingPrice())));
        optionsColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(
                cell.getValue().getSubscription().getOptions().isEmpty() ? "—" :
                        cell.getValue().getSubscription().getOptions().stream().map(Option::getName)
                                .reduce((a, b) -> a + ", " + b).orElse("—")));
        subscriptionsTable.setItems(rows);

        typeCombo.setItems(FXCollections.observableArrayList("USER", "CORPORATE"));
        typeCombo.getSelectionModel().selectFirst();
        planCombo.setItems(FXCollections.observableArrayList("BASIC", "STANDARD", "PREMIUM"));
        planCombo.getSelectionModel().select("STANDARD");
        licensesField.setDisable(true);
        typeCombo.valueProperty().addListener((obs, oldValue, newValue) ->
                licensesField.setDisable(!"CORPORATE".equals(newValue)));
    }

    public void setBilling(Billing billing) {
        this.billing = billing;
        refreshData();
    }

    @FXML
    private void handleRegister() {
        try {
            String email = required(emailField.getText(), "Email");
            String phone = required(phoneField.getText(), "Телефон");
            String owner = required(ownerField.getText(), "Имя владельца / название компании");
            double price = Double.parseDouble(priceField.getText().trim().replace(',', '.'));
            String plan = planCombo.getValue();
            if (plan == null || typeCombo.getValue() == null) throw new InvalidSubscriptionException("Выберите тип подписки и тариф");

            Subscription subscription;
            if ("CORPORATE".equals(typeCombo.getValue())) {
                int licenses = Integer.parseInt(licensesField.getText().trim());
                subscription = new CorporateSubscription(owner, phone, price, plan,
                        Subscription.CONCERT_NAME, licenses, null);
            } else {
                subscription = new UserSubscription(owner, phone, price, plan,
                        Subscription.CONCERT_NAME, null);
            }
            if (ultraHdCheck.isSelected())
                subscription.addOption(
                        Option.builder()
                                .name("Meet & Geet")
                                .price(200)
                                .build()
                );

            if (noAdsCheck.isSelected())
                subscription.addOption(
                        Option.builder()
                                .name("Парковка")
                                .price(100)
                                .build()
                );

            if (cloudCheck.isSelected())
                subscription.addOption(
                        Option.builder()
                                .name("Набор мерча")
                                .price(150)
                                .build()
                );
            billing.registerSubscription(email, subscription);
            clearForm();
            refreshData();
            showAlert(Alert.AlertType.INFORMATION, "Регистрация завершена",
                    "Билет на концерт 5ORKA успешно зарегистрирован.");
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка ввода", "Проверьте числовые поля: стоимость и количество лицензий.");
        } catch (InvalidSubscriptionException | InvalidEmailException | DuplicateSubscriptionException e) {
            showAlert(Alert.AlertType.WARNING, "Не удалось зарегистрировать билет", e.getMessage());
        } catch (DataAccessException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка базы данных", e.getMessage());
        } catch (RuntimeException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка", e.getMessage() == null ? "Не удалось выполнить операцию." : e.getMessage());
        }
    }

    @FXML
    private void handlePayment() {
        SubscriptionRow selected = subscriptionsTable.getSelectionModel().getSelectedItem();
        String email = selected != null ? selected.getEmail() : emailField.getText().trim();
        if (email.isBlank()) {
            showAlert(Alert.AlertType.WARNING, "Не выбран покупатель", "Выберите строку таблицы или введите Email.");
            return;
        }
        try {
            double amount = 0.0;
            if (selected != null) {
                amount = selected.getSubscription().calculateBillingPrice();
            } else {
                List<String> emails = billing.findAllEmails();
                List<Subscription> all = billing.findAll();
                for (int i = 0; i < Math.min(emails.size(), all.size()); i++) {
                    if (emails.get(i).equalsIgnoreCase(email)) {
                        amount = all.get(i).calculateBillingPrice();
                        break;
                    }
                }
            }
            billing.processPaymentByEmail(email);
            showAlert(Alert.AlertType.INFORMATION, "Оплата проведена",
                    String.format("Оплата билета на концерт 5ORKA прошла успешно. Сумма списания: %.2f ₽\nУведомления Email и SMS отправлены.", amount));
            refreshData();
        } catch (PaymentAlreadyProcessedException e) {
            showAlert(Alert.AlertType.INFORMATION, "Оплата уже проведена", e.getMessage());
        } catch (SubscriptionNotFoundException | InvalidEmailException e) {
            showAlert(Alert.AlertType.WARNING, "Оплата не выполнена", e.getMessage());
        } catch (DataAccessException | InvalidSubscriptionException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка", e.getMessage());
        } catch (RuntimeException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка", e.getMessage() == null ? "Не удалось провести оплату." : e.getMessage());
        }
    }

    @FXML
    private void handleRefresh() { refreshData(); }

    private void refreshData() {
        if (billing == null) return;
        try {
            List<String> emails = billing.findAllEmails();
            List<Subscription> subscriptions = billing.findAll();
            rows.clear();
            for (int i = 0; i < Math.min(emails.size(), subscriptions.size()); i++) {
                String email = emails.get(i);
                rows.add(new SubscriptionRow(i + 1, email, subscriptions.get(i), billing.isPaid(email)));
            }
            totalCountLabel.setText("Активных клиентов: " + billing.getTotalSubscriptionsCount());
            revenueLabel.setText(String.format("Прогнозируемая выручка: %.2f ₽", billing.calculateTotalRevenue()));
            statusLabel.setText("База данных обновлена • Концерт 5ORKA");
        } catch (DataAccessException | InvalidSubscriptionException e) {
            showAlert(Alert.AlertType.ERROR, "Не удалось обновить данные", e.getMessage());
        } catch (RuntimeException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка обновления", e.getMessage());
        }
    }

    private String required(String value, String field) {
        if (value == null || value.isBlank()) throw new InvalidSubscriptionException("Заполните поле: " + field);
        return value.trim();
    }

    private void clearForm() {
        emailField.clear(); phoneField.clear(); ownerField.clear(); priceField.clear(); licensesField.clear();
        ultraHdCheck.setSelected(false); noAdsCheck.setSelected(false); cloudCheck.setSelected(false);
        typeCombo.getSelectionModel().select("USER");
        planCombo.getSelectionModel().select("STANDARD");
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message == null ? "Неизвестная ошибка" : message);
        alert.showAndWait();
    }
}
