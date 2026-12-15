package io.github.dominikciborowski.homeorganizer.product;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AdjustQuantityRequest(@NotNull @Min(-2147483647) Integer delta) {
    public AdjustQuantityRequest {
        if (delta != null && delta == 0) throw new IllegalArgumentException("Delta must be nonzero");
    }
}
