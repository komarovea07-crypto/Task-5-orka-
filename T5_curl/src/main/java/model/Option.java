package model;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
public class Option {
    private String name;
    private double price;

    @Builder
    public Option(String name, double price) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Название опции не может быть пустым");
        }
        if (!Double.isFinite(price) || price < 0) {
            throw new IllegalArgumentException("Цена опции не может быть отрицательной");
        }
        this.name = name;
        this.price = price;
    }
}
