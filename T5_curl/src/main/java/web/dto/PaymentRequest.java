package web.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** DTO запроса на оплату по Email. */
@Getter
@Setter
@NoArgsConstructor
public class PaymentRequest {
    private String email;
}
