package io.github.dominikciborowski.homeorganizer.product;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProductRepository extends MongoRepository<Product, String> {
    Optional<Product> findByBarcodesContaining(String barcode);
}
