package io.github.dominikciborowski.homeorganizer.barcode;

import io.github.dominikciborowski.homeorganizer.config.BarcodeLookupProperties;
import io.github.dominikciborowski.homeorganizer.error.BarcodeLookupUnavailableException;
import io.github.dominikciborowski.homeorganizer.error.BarcodeNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class BarcodeLookupService {
    private final OpenFoodFactsClient openFoodFactsClient;
    private final BarcodeLookupProperties properties;

    public BarcodeLookupService(OpenFoodFactsClient openFoodFactsClient, BarcodeLookupProperties properties) {
        this.openFoodFactsClient = openFoodFactsClient;
        this.properties = properties;
    }

    public BarcodeLookupResponse lookupBarcode(String barcode) {
        if (!properties.enabled()) throw new BarcodeLookupUnavailableException();
        return openFoodFactsClient.lookup(barcode).orElseThrow(BarcodeNotFoundException::new);
    }
}
