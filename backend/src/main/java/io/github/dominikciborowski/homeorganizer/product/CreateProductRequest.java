package io.github.dominikciborowski.homeorganizer.product;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

public record CreateProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @Size(max = 50) List<@Pattern(regexp = ProductInputs.BARCODE) String> barcodes,
        @Size(max = 100) String category,
        @PositiveOrZero Integer quantity,
        @Size(max = 30) String unit,
        @Size(max = 2048) String imageUrl,
        @Size(max = 5000) String notes,
        @Size(max = 50) Map<@NotBlank @Pattern(regexp = "(?!\\$)[^.\\x00]{1,100}") String,
                @NotNull @Size(max = 500) String> attributes) {

    public CreateProductRequest {
        name = ProductInputs.text(name, "");
        category = ProductInputs.text(category, "Uncategorized");
        unit = ProductInputs.text(unit, "pcs");
        barcodes = ProductInputs.codes(barcodes);
        attributes = attributes == null ? Map.of() : attributes;
        quantity = quantity == null ? 1 : quantity;
    }

    @JsonIgnore
    @AssertTrue(message = "Use an absolute HTTP or HTTPS image URL")
    public boolean isImageUrlValid() {
        return ProductInputs.validImage(imageUrl);
    }
}
