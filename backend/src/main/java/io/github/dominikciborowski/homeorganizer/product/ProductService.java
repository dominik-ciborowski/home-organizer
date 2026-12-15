package io.github.dominikciborowski.homeorganizer.product;

import io.github.dominikciborowski.homeorganizer.config.MongoIndexConfig;
import io.github.dominikciborowski.homeorganizer.error.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import static org.springframework.data.mongodb.core.FindAndModifyOptions.options;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final MongoTemplate mongoTemplate;

    public ProductService(ProductRepository productRepository, MongoTemplate mongoTemplate) {
        this.productRepository = productRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public List<ProductResponse> getProducts() {
        return productRepository.findAll().stream().map(ProductResponse::from).toList();
    }

    public ProductResponse getProduct(String id) {
        return productRepository.findById(id).map(ProductResponse::from)
                .orElseThrow(ProductNotFoundException::new);
    }

    public ProductResponse getProductByBarcode(String barcode) {
        return productRepository.findByBarcodesContaining(barcode).map(ProductResponse::from)
                .orElseThrow(ProductNotFoundException::new);
    }

    public ProductResponse createProduct(CreateProductRequest r) {
        Instant now = Instant.ofEpochMilli(System.currentTimeMillis());
        Product product = new Product(UUID.randomUUID().toString(), r.name(), r.description(),
                r.barcodes().stream().distinct().toList(), r.category(), r.quantity(), r.unit(),
                "default", r.imageUrl(), r.notes(), r.attributes(), now, now);
        return writeDetails(() -> productRepository.insert(product));
    }

    public ProductResponse updateProduct(String id, UpdateProductRequest r) {
        Update details = new Update().set("name", r.name()).set("description", r.description())
                .set("barcodes", r.barcodes().stream().distinct().toList())
                .set("category", r.category()).set("unit", r.unit()).set("imageUrl", r.imageUrl())
                .set("notes", r.notes()).set("attributes", r.attributes()).currentDate("updatedAt");
        return writeDetails(() -> mongoTemplate.findAndModify(query(where("_id").is(id)),
                details, options().returnNew(true), Product.class));
    }

    private ProductResponse writeDetails(Supplier<Product> write) {
        try {
            Product result = write.get();
            if (result == null) throw new ProductNotFoundException();
            return ProductResponse.from(result);
        } catch (DuplicateKeyException ex) {
            if (ex.getMessage().contains(MongoIndexConfig.BARCODE_INDEX)) throw new DuplicateBarcodeException();
            throw ex;
        }
    }

    public ProductResponse adjustQuantity(String id, int delta) {
        Query match = query(where("_id").is(id));
        match.addCriteria(delta < 0 ? where("quantity").gte(-delta)
                : where("quantity").lte(Integer.MAX_VALUE - delta));
        Update change = new Update().inc("quantity", delta).currentDate("updatedAt");
        Product result = mongoTemplate.findAndModify(match, change, options().returnNew(true), Product.class);
        if (result != null) return ProductResponse.from(result);
        if (!productRepository.existsById(id)) throw new ProductNotFoundException();
        throw new QuantityConflictException();
    }

    public void deleteProduct(String id) {
        if (mongoTemplate.findAndRemove(query(where("_id").is(id)), Product.class) == null) {
            throw new ProductNotFoundException();
        }
    }
}
