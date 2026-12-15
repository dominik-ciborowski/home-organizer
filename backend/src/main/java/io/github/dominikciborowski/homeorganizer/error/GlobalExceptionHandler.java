package io.github.dominikciborowski.homeorganizer.error;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler {
    private ProblemDetail problem(int status, String code, String message) {
        var detail = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), message);
        detail.setType(URI.create("urn:home-organizer:error:" + code.toLowerCase(Locale.ROOT).replace('_', '-')));
        detail.setProperty("code", code);
        return detail;
    }

    @ExceptionHandler
    public ProblemDetail handleProductNotFound(ProductNotFoundException ex) {
        return problem(404, "PRODUCT_NOT_FOUND", "Product not found.");
    }

    @ExceptionHandler
    public ProblemDetail handleDuplicateBarcode(DuplicateBarcodeException ex) {
        return problem(409, "DUPLICATE_BARCODE", "This barcode belongs to another product.");
    }

    @ExceptionHandler
    public ProblemDetail handleQuantityConflict(QuantityConflictException ex) {
        return problem(409, "QUANTITY_CONFLICT", "The adjustment would put the quantity outside the allowed range.");
    }

    @ExceptionHandler
    public ProblemDetail handleBarcodeNotFound(BarcodeNotFoundException ex) {
        return problem(404, "BARCODE_NOT_FOUND", "The provider does not recognize this barcode.");
    }

    @ExceptionHandler
    public ProblemDetail handleBarcodeLookupUnavailable(BarcodeLookupUnavailableException ex) {
        return problem(503, "BARCODE_LOOKUP_UNAVAILABLE", "Lookup unavailable. Enter the product manually.");
    }

    @ExceptionHandler
    public ProblemDetail handleDataAccessResourceFailure(DataAccessResourceFailureException ex) {
        return problem(503, "DATABASE_UNAVAILABLE", "Inventory storage is unavailable.");
    }

    @ExceptionHandler
    public ProblemDetail handleHandlerMethodValidation(HandlerMethodValidationException ex) {
        return problem(400, "INVALID_PARAMETER", "Check the identifier or barcode.");
    }

    @ExceptionHandler
    public ProblemDetail handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        return problem(400, "INVALID_REQUEST", "Check the JSON fields and their types.");
    }

    @ExceptionHandler
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        var errors = new LinkedHashMap<String, String>();
        ex.getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        var detail = problem(400, "VALIDATION_ERROR", "Check the highlighted fields.");
        detail.setProperty("errors", errors);
        return detail;
    }
}
