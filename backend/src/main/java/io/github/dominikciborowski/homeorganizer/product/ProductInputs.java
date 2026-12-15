package io.github.dominikciborowski.homeorganizer.product;

import java.net.URI;
import java.util.List;

public final class ProductInputs {
    private ProductInputs() {}

    public static final String BARCODE = "(?=.*\\S)(?!\\.{1,2}$)[^/\\\\\\p{Cntrl};]{1,128}";
    public static final String ID = "[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}";

    static String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }

    static List<String> codes(List<String> codes) {
        return codes == null ? List.of() : codes.stream().map(s -> text(s, "")).toList();
    }

    static boolean validImage(String url) {
        if (url == null) return true;
        try {
            URI uri = URI.create(url);
            return uri.getHost() != null && ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
