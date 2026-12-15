package io.github.dominikciborowski.homeorganizer.product;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ProductResponse(
        String id,
        String name,
        String description,
        List<String> barcodes,
        String category,
        int quantity,
        String unit,
        String location,
        String imageUrl,
        String notes,
        Map<String, String> attributes,
        Instant createdAt,
        Instant updatedAt) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.id(), p.name(), p.description(), p.barcodes(), p.category(),
                p.quantity(), p.unit(), p.location(), p.imageUrl(), p.notes(), p.attributes(),
                p.createdAt(), p.updatedAt());
    }
}
