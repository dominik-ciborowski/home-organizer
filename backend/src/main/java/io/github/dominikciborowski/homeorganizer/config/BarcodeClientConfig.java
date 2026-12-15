package io.github.dominikciborowski.homeorganizer.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class BarcodeClientConfig {
    @Bean
    public RestClient openFoodFactsRestClient(RestClient.Builder builder, BarcodeLookupProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.readTimeout());
        var provider = properties.openFoodFacts();
        return builder.baseUrl(provider.baseUrl().toString()).requestFactory(factory)
                .defaultHeader("User-Agent", provider.userAgent()).build();
    }
}
