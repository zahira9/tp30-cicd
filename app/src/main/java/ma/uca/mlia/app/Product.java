package ma.uca.mlia.app;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record Product(
        Long id,
        @NotBlank String name,
        @PositiveOrZero double price) {
}
