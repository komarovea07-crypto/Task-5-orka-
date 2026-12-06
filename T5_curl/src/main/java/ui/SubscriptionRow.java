package ui;

import model.Subscription;

/** Представление записи клиента в таблице JavaFX. */
public class SubscriptionRow {
    private final int index;
    private final String email;
    private final Subscription subscription;
    private final boolean paid;

    public SubscriptionRow(int index, String email, Subscription subscription, boolean paid) {
        this.index = index;
        this.email = email;
        this.subscription = subscription;
        this.paid = paid;
    }
    public int getIndex() { return index; }
    public String getEmail() { return email; }
    public Subscription getSubscription() { return subscription; }
    public String getPaymentStatus() { return paid ? "Оплачено" : "Не оплачено"; }
    public boolean isPaid() { return paid; }
}
