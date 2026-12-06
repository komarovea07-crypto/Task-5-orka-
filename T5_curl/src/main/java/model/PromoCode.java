package model;

import exception.InvalidPromoCodeException;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@ToString
@EqualsAndHashCode
public class PromoCode {
    public static final String OFFICIAL_CODE = "SLAYKING2026";
    private final String code;
    private final double discountPercent;
    public PromoCode(String code, double discountPercent) {
        this.code = code;
        this.discountPercent = discountPercent;
    }
    public void validate() {
        if (!OFFICIAL_CODE.equals(code)) throw new InvalidPromoCodeException("Недействительный промокод: " + code);
        if (discountPercent <= 0 || discountPercent > 100) throw new InvalidPromoCodeException("Скидка должна быть больше 0 и не превышать 100%");
    }
    public double apply(double price) {
        validate();
        return Math.round(price * (1.0 - discountPercent / 100.0) * 100.0) / 100.0;
    }
}
