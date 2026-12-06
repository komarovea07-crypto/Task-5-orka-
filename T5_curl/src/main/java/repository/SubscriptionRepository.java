package repository;

import exception.DataAccessException;
import model.CorporateSubscription;
import model.Option;
import model.PromoCode;
import model.Subscription;
import model.UserSubscription;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SubscriptionRepository {
    private final String jdbcUrl;
    private final String username;
    private final String password;

    public SubscriptionRepository() { this("jdbc:h2:./data/5orka_concert_db", "sa", ""); }
    public SubscriptionRepository(String jdbcUrl, String username, String password) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    public void initDatabase() {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (input == null) throw new DataAccessException("Файл schema.sql не найден в resources");
            String schema = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection connection = getConnection()) {
                for (String sql : schema.split(";")) {
                    if (!sql.isBlank()) {
                        try (PreparedStatement statement = connection.prepareStatement(sql.trim())) {
                            statement.execute();
                        }
                    }
                }
            }
        } catch (IOException | SQLException e) {
            throw new DataAccessException("Не удалось инициализировать базу данных", e);
        }
    }

    public void save(String email, Subscription subscription) {
        String insertSubscription = "INSERT INTO subscriptions(email, phone, owner_name, sub_type, plan_name, concert_name, base_price, licenses_count, promo_code, promo_discount, paid) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE)";
        String insertOption = "INSERT INTO subscription_options(subscription_email, option_name, option_price) VALUES (?, ?, ?)";
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(insertSubscription)) {
                    statement.setString(1, email);
                    statement.setString(2, subscription.getPhone());
                    statement.setString(3, subscription.getOwnerName());
                    statement.setString(4, subscription.getSubscriptionType());
                    statement.setString(5, subscription.getPlanName());
                    statement.setString(6, subscription.getConcertName());
                    statement.setDouble(7, subscription.getBasePrice());
                    statement.setInt(8, subscription instanceof CorporateSubscription c ? c.getLicensesCount() : 1);
                    PromoCode promo = subscription.getAppliedPromo();
                    statement.setString(9, promo == null ? null : promo.getCode());
                    statement.setDouble(10, promo == null ? 0.0 : promo.getDiscountPercent());
                    statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement(insertOption)) {
                    for (Option option : subscription.getOptions()) {
                        statement.setString(1, email);
                        statement.setString(2, option.getName());
                        statement.setDouble(3, option.getPrice());
                        statement.addBatch();
                    }
                    statement.executeBatch();
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка сохранения подписки для " + email, e);
        }
    }

    public Optional<Subscription> findByEmail(String email) {
        String sql = "SELECT email, phone, owner_name, sub_type, plan_name, concert_name, base_price, licenses_count, promo_code, promo_discount FROM subscriptions WHERE email = ?";
        try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            Subscription subscription = null;
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) subscription = mapRow(rs);
            }
            if (subscription == null) return Optional.empty();
            loadOptions(connection, email, subscription);
            return Optional.of(subscription);
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка поиска подписки: " + email, e);
        }
    }

    public List<Subscription> findAll() {
        String sql = "SELECT email, phone, owner_name, sub_type, plan_name, concert_name, base_price, licenses_count, promo_code, promo_discount FROM subscriptions ORDER BY email";
        List<Subscription> subscriptions = new ArrayList<>();
        List<String> emails = new ArrayList<>();
        try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    emails.add(rs.getString("email"));
                    subscriptions.add(mapRow(rs));
                }
            }
            for (int i = 0; i < subscriptions.size(); i++) {
                loadOptions(connection, emails.get(i), subscriptions.get(i));
            }
            return subscriptions;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка чтения списка подписок", e);
        }
    }

    public List<String> findAllEmails() {
        String sql = "SELECT email FROM subscriptions ORDER BY email";
        List<String> emails = new ArrayList<>();
        try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) emails.add(rs.getString(1));
            return emails;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка чтения email покупателей", e);
        }
    }

    public long count() {
        String sql = "SELECT COUNT(*) FROM subscriptions";
        try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка подсчета подписок", e);
        }
    }

    /** Возвращает true, если покупатель уже оплатил заказ. */
    public boolean isPaid(String email) {
        String sql = "SELECT paid FROM subscriptions WHERE email = ?";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) throw new DataAccessException("Покупатель не найден: " + email);
                return rs.getBoolean("paid");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось получить статус оплаты: " + email, e);
        }
    }

    /**
     * Атомарно меняет статус на PAID. Условие paid = FALSE не позволяет
     * провести повторную оплату даже при одновременных HTTP-запросах.
     */
    public boolean markAsPaid(String email) {
        String sql = "UPDATE subscriptions SET paid = TRUE WHERE email = ? AND paid = FALSE";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось сохранить оплату: " + email, e);
        }
    }

    private Subscription mapRow(ResultSet rs) throws SQLException {
        String type = rs.getString("sub_type");
        String promoCode = rs.getString("promo_code");
        PromoCode promo = promoCode == null ? null : new PromoCode(promoCode, rs.getDouble("promo_discount"));
        if ("CORPORATE".equalsIgnoreCase(type)) {
            return new CorporateSubscription(rs.getString("owner_name"), rs.getString("phone"),
                    rs.getDouble("base_price"), rs.getString("plan_name"), rs.getString("concert_name"),
                    rs.getInt("licenses_count"), promo);
        }
        return new UserSubscription(rs.getString("owner_name"), rs.getString("phone"),
                rs.getDouble("base_price"), rs.getString("plan_name"), rs.getString("concert_name"), promo);
    }

    private void loadOptions(Connection connection, String email, Subscription subscription) throws SQLException {
        String sql = "SELECT option_name, option_price FROM subscription_options WHERE subscription_email = ? ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) subscription.addOption(new Option(rs.getString("option_name"), rs.getDouble("option_price")));
            }
        }
    }
}
