package io.github.dominikciborowski.homeorganizer.barcode;

import io.github.dominikciborowski.homeorganizer.error.BarcodeLookupUnavailableException;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

@Component
public class OpenFoodFactsClient {
    private final RestClient restClient;

    public OpenFoodFactsClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public Optional<BarcodeLookupResponse> lookup(String barcode) {
        try {
            JsonNode root = restClient.get()
                    .uri("/api/v2/product/{code}.json?fields=product_name,generic_name,brands,categories_tags,image_front_url", barcode)
                    .retrieve().body(JsonNode.class);
            if (root == null) throw new BarcodeLookupUnavailableException();
            if (root.path("status").asInt(-1) == 0) return Optional.empty();
            JsonNode product = root.path("product");
            if (!product.isObject()) throw new BarcodeLookupUnavailableException();
            String category = product.path("categories_tags").path(0).asString(null);
            if (category != null) category = category.replaceFirst("^[a-z]{2}:", "").replace('-', ' ');
            return Optional.of(new BarcodeLookupResponse(barcode, product.path("product_name").asString(null),
                    product.path("generic_name").asString(null), product.path("brands").asString(null),
                    category, product.path("image_front_url").asString(null), "OPEN_FOOD_FACTS"));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            throw new BarcodeLookupUnavailableException();
        }
    }
}
