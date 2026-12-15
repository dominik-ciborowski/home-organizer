package io.github.dominikciborowski.homeorganizer.config;

import io.github.dominikciborowski.homeorganizer.product.Product;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;

@Configuration
public class MongoIndexConfig {
    public static final String BARCODE_INDEX = "uk_products_barcodes";

    @Bean
    public ApplicationRunner productIndexes(MongoTemplate template) {
        return args -> template.indexOps(Product.class).createIndex(
                new Index().on("barcodes", Sort.Direction.ASC).named(BARCODE_INDEX).unique()
                        .partial(PartialIndexFilter.of(Criteria.where("barcodes.0").exists(true))));
    }
}
