package io.github.dominikciborowski.homeorganizer;

import io.github.dominikciborowski.homeorganizer.barcode.*;
import io.github.dominikciborowski.homeorganizer.config.BarcodeLookupProperties;
import io.github.dominikciborowski.homeorganizer.error.*;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class BarcodeLookupTest {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://example.org");
    private final MockRestServiceServer provider = MockRestServiceServer.bindTo(builder).build();
    private final BarcodeLookupService service = new BarcodeLookupService(new OpenFoodFactsClient(builder.build()),
            new BarcodeLookupProperties(true, Duration.ofSeconds(2), Duration.ofSeconds(4),
                    new BarcodeLookupProperties.OpenFoodFacts(URI.create("https://example.org"), "test")));

    @AfterEach
    void verifyRequests() {
        provider.verify();
    }

    @Test
    void mapsPartialSuggestion() {
        provider.expect(requestTo("https://example.org/api/v2/product/001.json?fields=product_name,generic_name,brands,categories_tags,image_front_url"))
                .andRespond(withSuccess("""
                        {"status":1,"product":{"product_name":"Milk","categories_tags":["en:dairy-products"]}}
                        """, MediaType.APPLICATION_JSON));
        assertThat(service.lookupBarcode("001")).isEqualTo(
                new BarcodeLookupResponse("001", "Milk", null, null, "dairy products", null, "OPEN_FOOD_FACTS"));
    }

    @Test
    void unknownCode() {
        provider.expect(anything()).andRespond(withSuccess("{\"status\":0}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> service.lookupBarcode("001")).isInstanceOf(BarcodeNotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 500, 503})
    void unavailable(int status) {
        provider.expect(anything()).andRespond(withStatus(HttpStatus.valueOf(status)));
        assertUnavailable();
    }

    @Test
    void malformed() {
        provider.expect(anything()).andRespond(withSuccess("bad json", MediaType.APPLICATION_JSON));
        assertUnavailable();
    }

    @Test
    void timeout() {
        provider.expect(anything()).andRespond(withException(new SocketTimeoutException()));
        assertUnavailable();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> service.lookupBarcode("001")).isInstanceOf(BarcodeLookupUnavailableException.class);
    }
}
