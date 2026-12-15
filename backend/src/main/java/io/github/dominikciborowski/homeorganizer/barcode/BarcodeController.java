package io.github.dominikciborowski.homeorganizer.barcode;

import io.github.dominikciborowski.homeorganizer.product.ProductInputs;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/barcodes")
public class BarcodeController {
    private final BarcodeLookupService barcodeLookupService;

    public BarcodeController(BarcodeLookupService barcodeLookupService) {
        this.barcodeLookupService = barcodeLookupService;
    }

    @GetMapping("/{barcode}/lookup")
    public BarcodeLookupResponse lookupBarcode(@PathVariable @Pattern(regexp = ProductInputs.BARCODE) String barcode) {
        return barcodeLookupService.lookupBarcode(barcode.strip());
    }
}
