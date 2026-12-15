package io.github.dominikciborowski.homeorganizer.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<ProductResponse> getProducts() {
        return productService.getProducts();
    }

    @GetMapping("/{id}")
    public ProductResponse getProduct(@PathVariable @Pattern(regexp = ProductInputs.ID) String id) {
        return productService.getProduct(id);
    }

    @GetMapping("/barcode/{barcode}")
    public ProductResponse getProductByBarcode(
            @PathVariable @Pattern(regexp = ProductInputs.BARCODE) String barcode) {
        return productService.getProductByBarcode(barcode.strip());
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        var product = productService.createProduct(request);
        return ResponseEntity.created(URI.create("/api/products/" + product.id())).body(product);
    }

    @PutMapping("/{id}")
    public ProductResponse updateProduct(@PathVariable @Pattern(regexp = ProductInputs.ID) String id,
                                         @Valid @RequestBody UpdateProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @PatchMapping("/{id}/quantity")
    public ProductResponse adjustQuantity(@PathVariable @Pattern(regexp = ProductInputs.ID) String id,
                                           @Valid @RequestBody AdjustQuantityRequest request) {
        return productService.adjustQuantity(id, request.delta());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable @Pattern(regexp = ProductInputs.ID) String id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
