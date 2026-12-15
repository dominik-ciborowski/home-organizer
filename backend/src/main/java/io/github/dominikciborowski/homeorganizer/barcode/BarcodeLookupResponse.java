package io.github.dominikciborowski.homeorganizer.barcode;

public record BarcodeLookupResponse(String barcode, String name, String description, String brand,
                                    String category, String imageUrl, String source) {}
