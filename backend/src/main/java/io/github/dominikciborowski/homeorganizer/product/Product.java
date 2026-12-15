package io.github.dominikciborowski.homeorganizer.product;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("products")
public record Product(
        @Id String id,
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
        Instant updatedAt) {}
