package com.vetclinic.order.exception;

import com.vetclinic.order.payment.GatewayUnavailableException;
import com.vetclinic.order.payment.InvalidGatewaySignatureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({InvalidOrderStateException.class, EmptyCartException.class,
            ProductUnavailableException.class})
    public ResponseEntity<ErrorResponse> handleConflict(RuntimeException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    // Dịch vụ phụ thuộc không trả lời thì trả 503 để thử lại sau
    @ExceptionHandler({StockServiceUnavailableException.class, PaymentServiceUnavailableException.class,
            GatewayUnavailableException.class})
    public ResponseEntity<ErrorResponse> handleStockServiceDown(RuntimeException ex) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    // Sai chữ ký thanh toán thì không tiết lộ chi tiết
    @ExceptionHandler(InvalidGatewaySignatureException.class)
    public ResponseEntity<ErrorResponse> handleBadSignature(InvalidGatewaySignatureException ex) {
        return build(HttpStatus.BAD_REQUEST, "Dữ liệu thanh toán không hợp lệ");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(Instant.now(), HttpStatus.BAD_REQUEST.value(), "Validation failed", fieldErrors));
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(Instant.now(), status.value(), message, null));
    }

    public record ErrorResponse(Instant timestamp, int status, String message, Map<String, String> fieldErrors) {
    }
}
