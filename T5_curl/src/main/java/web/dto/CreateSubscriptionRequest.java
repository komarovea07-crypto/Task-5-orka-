package web.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import model.Option;

import java.util.ArrayList;
import java.util.List;

/** DTO входящего JSON для регистрации билета/подписки. */
@Getter
@Setter
@NoArgsConstructor
public class CreateSubscriptionRequest {
    private String email;
    private String phone;
    private String ownerName;
    private String type;
    private String planName;
    private double basePrice;
    private int licensesCount = 1;
    private List<Option> options = new ArrayList<>();
}
