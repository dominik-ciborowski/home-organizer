package io.github.dominikciborowski.homeorganizer;

import io.github.dominikciborowski.homeorganizer.product.*;
import io.github.dominikciborowski.homeorganizer.config.BarcodeLookupProperties;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest(properties = {"app.barcode-lookup.enabled=false", "app.barcode-lookup.read-timeout=750ms"})
@AutoConfigureMockMvc
class InventoryIT {
    @Container
    @ServiceConnection
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:8.0.40");

    @Autowired MockMvc mvc;
    @Autowired ProductRepository repository;
    @Autowired BarcodeLookupProperties settings;
    @Autowired JsonMapper json;

    private static final String ROOT = "/api/products";

    @BeforeEach
    void clearProducts() {
        repository.deleteAll();
    }

    private String create(String body) throws Exception {
        var result = mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String id = json.readTree(result.getContentAsString()).get("id").asString();
        assertThat(result.getHeader("Location")).isEqualTo(ROOT + "/" + id);
        return id;
    }

    private int adjust(String id, int delta) throws Exception {
        return mvc.perform(patch(ROOT + "/" + id + "/quantity").contentType(MediaType.APPLICATION_JSON)
                .content("{\"delta\":" + delta + "}")).andReturn().getResponse().getStatus();
    }

    @Test
    void optionalCodesAndZeroQuantitySurviveReload() throws Exception {
        mvc.perform(get(ROOT)).andExpect(content().json("[]"));
        String id = create("{\"name\":\"  Coat  \"}");
        create("{\"name\":\"Bag\",\"barcodes\":[],\"quantity\":0}");
        var saved = repository.findById(id).orElseThrow();
        assertThat(saved.name()).isEqualTo("Coat");
        assertThat(saved.quantity()).isOne();
        assertThat(saved.location()).isEqualTo("default");
        assertThat(saved.category()).isEqualTo("Uncategorized");
        assertThat(saved.unit()).isEqualTo("pcs");
        assertThat(saved.barcodes()).isEmpty();
        assertThat(adjust(id, -1)).isEqualTo(200);
        assertThat(adjust(id, -1)).isEqualTo(409);
        mvc.perform(get(ROOT)).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(ROOT + "/" + id)).andExpect(jsonPath("$.quantity").value(0));
        mvc.perform(delete(ROOT + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(delete(ROOT + "/" + id)).andExpect(status().isNotFound());
        assertThat(adjust(id, 1)).isEqualTo(404);
    }

    @Test
    void uniqueAcrossProductsAndReusableAfterDelete() throws Exception {
        String body = """
                {"name":"Shirt","barcodes":[" 001 ","ABC","001"],"attributes":{"size":"L"}}
                """;
        String id = create(body);
        var original = repository.findById(id).orElseThrow();
        assertThat(original.barcodes()).containsExactly("001", "ABC");
        assertThat(original.attributes()).containsEntry("size", "L");
        for (String code : original.barcodes()) {
            mvc.perform(get(ROOT + "/barcode/" + code)).andExpect(jsonPath("$.id").value(id));
        }
        mvc.perform(get(ROOT + "/barcode/01")).andExpect(status().isNotFound());
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_BARCODE"));
        String other = create("{\"name\":\"Other\"}");
        mvc.perform(put(ROOT + "/" + other).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        assertThat(adjust(id, 3)).isEqualTo(200);
        mvc.perform(put(ROOT + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(4));
        assertThat(repository.findById(id).orElseThrow().createdAt()).isEqualTo(original.createdAt());
        mvc.perform(delete(ROOT + "/" + id)).andExpect(status().isNoContent());
        create(body);
    }

    private java.util.List<Integer> race(int count, Callable<Integer> operation) throws Exception {
        var start = new CyclicBarrier(count);
        var statuses = new ArrayList<Integer>();
        try (var pool = Executors.newFixedThreadPool(count)) {
            var results = new ArrayList<Future<Integer>>();
            for (int i = 0; i < count; i++) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return operation.call();
                }));
            }
            for (var result : results) statuses.add(result.get(30, TimeUnit.SECONDS));
        }
        return statuses;
    }

    @Test
    void concurrentClaimsAndBounds() throws Exception {
        assertThat(race(2, () -> mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Coat\",\"barcodes\":[\"007\"]}")).andReturn().getResponse().getStatus()))
                .containsExactlyInAnyOrder(201, 409);
        String id = repository.findAll().getFirst().id();
        assertThat(race(2, () -> adjust(id, -1))).containsExactlyInAnyOrder(200, 409);
        assertThat(race(12, () -> adjust(id, 1))).containsOnly(200);
        assertThat(repository.findById(id).orElseThrow().quantity()).isEqualTo(12);
        assertThat(adjust(id, Integer.MAX_VALUE)).isEqualTo(409);
        var edit = new java.util.concurrent.atomic.AtomicBoolean();
        assertThat(race(10, () -> edit.getAndSet(true) ? adjust(id, 1) :
                mvc.perform(put(ROOT + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Jacket\"}")).andReturn().getResponse().getStatus())).containsOnly(200);
        Product product = repository.findById(id).orElseThrow();
        assertThat(product.quantity()).isEqualTo(21);
        assertThat(product.name()).isEqualTo("Jacket");
    }

    @Test
    void rejectsInvalidInputs() throws Exception {
        for (String body : new String[]{"{\"name\":\"X\",\"barcodes\":[123]}",
                "{}", "{\"name\":\" \"}", "{\"name\":\"X\",\"quantity\":-1}",
                "{\"name\":\"X\",\"quantity\":1.5}", "{\"name\":\"X\",\"quantity\":\"2\"}",
                "{\"name\":\"X\",\"barcodes\":[\"\"]}", "{\"name\":\"X\",\"imageUrl\":\"file:///x\"}"}) {
            mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").exists());
        }
        mvc.perform(get(ROOT + "/invalid")).andExpect(status().isBadRequest());
        String id = create("{\"name\":\"X\"}");
        mvc.perform(put(ROOT + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"quantity\":3}")).andExpect(status().isBadRequest());
        assertThat(adjust(id, 0)).isEqualTo(400);
        assertThat(adjust(id, Integer.MIN_VALUE)).isEqualTo(400);
    }

    @Test
    void configurationAndDocumentation() throws Exception {
        assertThat(settings.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
        assertThat(settings.readTimeout()).isEqualTo(Duration.ofMillis(750));
        mvc.perform(get("/api/barcodes/001/lookup")).andExpect(status().isServiceUnavailable());
        assertThat(repository.count()).isZero();
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/products'].get").exists());
    }
}
