package io.github.dominikciborowski.homeorganizer.config;

import java.net.URI;
import java.time.Duration;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.barcode-lookup")
public record BarcodeLookupProperties(boolean enabled, @NotNull Duration connectTimeout,
                                      @NotNull Duration readTimeout, @Valid @NotNull OpenFoodFacts openFoodFacts) {
    @AssertTrue(message = "Timeouts must be at least one millisecond")
    public boolean isTimeoutValid() {
        return connectTimeout != null && readTimeout != null
                && connectTimeout.toMillis() > 0 && readTimeout.toMillis() > 0;
    }

    public record OpenFoodFacts(@NotNull URI baseUrl, @NotBlank String userAgent) {
        @AssertTrue
        public boolean isAddressValid() {
            return baseUrl != null && baseUrl.getHost() != null
                    && ("http".equals(baseUrl.getScheme()) || "https".equals(baseUrl.getScheme()));
        }
    }
}
